package veterinaria.servicio;

import java.math.BigDecimal;
import java.util.Date;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.CajaSesion;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.CuentaCorriente;
import veterinaria.entidad.CuentaCorrienteMovimiento;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Producto;
import veterinaria.entidad.Recibo;
import veterinaria.entidad.ReciboMetodoPago;
import veterinaria.entidad.ReciboProductos;
import veterinaria.entidad.StockMovimiento;
import veterinaria.entidad.StockMovimientoTipo;
import veterinaria.entidad.Usuario;

/**
 * Confirma una venta completa en una sola transaccion:
 * recibo + detalle + medios de pago + stock + caja.
 */
public class VentaService {

    private final TxRunner tx = new TxRunner();

    public Recibo confirmarVenta(Recibo recibo, List<ReciboProductos> items,
            List<ReciboMetodoPago> pagos) {

        return confirmarVenta(recibo, items, pagos, BigDecimal.ZERO);
    }

    /**
     * Permite pago total, pago mixto y saldo a cuenta corriente.
     * montoACuenta es la parte NO cobrada ahora y que pasa a deuda del cliente.
     */
    public Recibo confirmarVenta(Recibo recibo, List<ReciboProductos> items,
            List<ReciboMetodoPago> pagos, BigDecimal montoACuenta) {
        return confirmarVenta(recibo, items, pagos, montoACuenta, null);
    }

    public Recibo confirmarVenta(Recibo recibo, List<ReciboProductos> items,
            List<ReciboMetodoPago> pagos, BigDecimal montoACuenta, String claveOperacion) {

        final List<ReciboMetodoPago> pagosTx = pagos == null ? Collections.emptyList() : pagos;
        final BigDecimal montoACuentaTx = montoACuenta == null ? BigDecimal.ZERO : montoACuenta;
        validarEntrada(recibo, items, pagosTx, montoACuentaTx);
        final String claveBase = normalizarClaveOperacion(claveOperacion);
        if (montoACuentaTx.signum() > 0 && recibo.getCliente() != null
                && recibo.getCliente().getIdCliente() != null) {
            new MoraCuentaCorrienteService().revisarPorCliente(recibo.getCliente().getIdCliente(), LocalDate.now());
        }

        return tx.runInTx(em -> {
            if (claveBase != null) {
                List<Recibo> existentes = em.createQuery(
                        "SELECT r FROM Recibo r WHERE r.claveOperacion = :clave", Recibo.class)
                        .setParameter("clave", claveBase).setMaxResults(1).getResultList();
                if (!existentes.isEmpty()) {
                    return existentes.get(0);
                }
            }
            Usuario usuario = em.find(Usuario.class, recibo.getUsuario().getIdUsuario());
            if (usuario == null || !usuario.isActivo()) {
                throw new IllegalStateException("El usuario no esta activo.");
            }

            Cliente cliente = null;
            if (recibo.getCliente() != null && recibo.getCliente().getIdCliente() != null) {
                cliente = em.find(Cliente.class, recibo.getCliente().getIdCliente());
                if (cliente == null || !cliente.isActivo()) {
                    throw new IllegalStateException("El cliente no esta activo.");
                }
            }
            if (cliente == null && montoACuenta.signum() > 0) {
                throw new IllegalStateException("Consumidor Final no puede financiar compras en Cuenta Corriente.");
            }
            recibo.setCliente(cliente);

            BigDecimal totalPagos = BigDecimal.ZERO;
            for (ReciboMetodoPago pago : pagos) {
                if (pago == null || pago.getMonto() == null || pago.getMonto().compareTo(BigDecimal.ZERO) <= 0
                        || pago.getMetodoPago() == null || pago.getMetodoPago().getIdMetodoPago() == null) {
                    throw new IllegalArgumentException("Existe un medio de pago invalido.");
                }
                MetodoPago metodo = em.find(MetodoPago.class, pago.getMetodoPago().getIdMetodoPago());
                if (metodo == null || !metodo.isActivo()) {
                    throw new IllegalStateException("El medio de pago no esta activo.");
                }
                if (esCuentaCorriente(metodo.getNombre())) {
                    throw new IllegalArgumentException("Cuenta Corriente no es un medio de pago.");
                }
                totalPagos = totalPagos.add(pago.getMonto());
            }
            if (totalPagos.add(montoACuenta).compareTo(recibo.getTotalRecibo()) != 0) {
                throw new IllegalStateException("Pagos + cuenta corriente deben coincidir con el total de la venta.");
            }

            CajaSesion sesion = totalPagos.signum() > 0 ? buscarCajaAbierta(em) : null;

            recibo.setUsuario(usuario);
            recibo.setClaveOperacion(claveBase);
            if (recibo.getFecha() == null) recibo.setFecha(new Date());
            em.persist(recibo);
            em.flush();

            for (ReciboProductos item : items) {
                if (item == null || item.getProducto() == null || item.getProducto().getIdProducto() == null
                        || item.getCantidad() == null || item.getCantidad() <= 0) {
                    throw new IllegalArgumentException("Existe un producto o cantidad invalida.");
                }

                Producto producto = em.find(Producto.class, item.getProducto().getIdProducto(),
                        LockModeType.PESSIMISTIC_WRITE);
                if (producto == null || "Inactivo".equalsIgnoreCase(producto.getEstado())) {
                    throw new IllegalStateException("Uno de los productos no esta disponible.");
                }

                int stockAntes = producto.getStock() == null ? 0 : producto.getStock();
                if (stockAntes < item.getCantidad()) {
                    throw new IllegalStateException("Stock insuficiente para " + producto.getNombre()
                            + ". Disponible: " + stockAntes + ".");
                }

                int stockDespues = stockAntes - item.getCantidad();
                producto.setStock(stockDespues);

                item.setRecibo(recibo);
                item.setProducto(producto);
                em.persist(item);

                StockMovimiento sm = new StockMovimiento();
                sm.setFecha(new Date());
                sm.setTipo(StockMovimientoTipo.SALIDA_VENTA);
                sm.setCantidad(item.getCantidad());
                sm.setStockAntes(stockAntes);
                sm.setStockDespues(stockDespues);
                sm.setProducto(producto);
                sm.setUsuario(usuario);
                sm.setRecibo(recibo);
                sm.setObservacion("Salida por venta - recibo N. " + recibo.getIdRecibo());
                em.persist(sm);
            }

            int indicePago = 0;
            for (ReciboMetodoPago pago : pagos) {
                MetodoPago metodo = em.find(MetodoPago.class, pago.getMetodoPago().getIdMetodoPago());
                pago.setRecibo(recibo);
                pago.setMetodoPago(metodo);
                em.persist(pago);

                CajaMovimiento cm = new CajaMovimiento();
                cm.setCajaSesion(sesion);
                cm.setMonto(pago.getMonto());
                cm.setTipoMovimiento(CajaMovimiento.TipoMovimiento.CREDITO);
                cm.setFecha(new Date());
                cm.setFechaHora(new Date());
                cm.setUsuario(usuario);
                cm.setRecibo(recibo);
                cm.setMetodoPago(metodo);
                cm.setAfectaEfectivo(metodo.isAfectaEfectivo());
                cm.setDescripcion("Venta - recibo N. " + recibo.getIdRecibo());
                cm.setClaveOperacion(claveBase == null ? null
                        : claveBase + "-P" + (++indicePago));
                em.persist(cm);
            }

            if (montoACuenta.signum() > 0) {
                CuentaCorriente cuenta = em.createQuery(
                        "SELECT c FROM CuentaCorriente c WHERE c.cliente.idCliente = :idCliente",
                        CuentaCorriente.class)
                        .setParameter("idCliente", cliente.getIdCliente())
                        .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                        .getResultStream().findFirst()
                        .orElseThrow(() -> new IllegalStateException(
                                "El cliente no posee una cuenta corriente habilitada."));

                if (MoraCuentaCorrienteService.suspendida(cuenta)) {
                    throw new IllegalStateException("La cuenta está suspendida por mora. Puede registrar cobros, pero no financiar una venta.");
                }
                if (!esCuentaCorrienteActiva(cuenta.getEstado())) {
                    throw new IllegalStateException("La cuenta corriente del cliente no esta activa.");
                }

                BigDecimal saldoAnterior = MoraCuentaCorrienteService.saldo(cuenta);
                BigDecimal saldoNuevo = saldoAnterior.subtract(montoACuenta);
                BigDecimal limite = cuenta.getLimiteCredito() == null
                        ? BigDecimal.ZERO : cuenta.getLimiteCredito();
                if (limite.signum() < 0) {
                    throw new IllegalStateException("El limite de credito configurado no puede ser negativo.");
                }
                BigDecimal deudaResultante = saldoNuevo.signum() < 0
                        ? saldoNuevo.abs() : BigDecimal.ZERO;
                if (deudaResultante.compareTo(limite) > 0) {
                    BigDecimal disponible = limite.subtract(
                            saldoAnterior.signum() < 0 ? saldoAnterior.abs() : BigDecimal.ZERO);
                    if (disponible.signum() < 0) disponible = BigDecimal.ZERO;
                    throw new IllegalStateException(
                            "La venta supera el limite de cuenta corriente. Disponible: " + disponible + ".");
                }

                CuentaCorrienteMovimiento mov = new CuentaCorrienteMovimiento();
                mov.setCuentaCorriente(cuenta);
                mov.setFechaMovimiento(LocalDate.now());
                mov.setDescripcion("Venta a cuenta corriente - recibo N. " + recibo.getIdRecibo());
                mov.setTipoMovimiento(CuentaCorrienteMovimiento.TipoMovimiento.DEBITO);
                mov.setRecibo(recibo);
                mov.setMonto(montoACuenta);
                mov.setSaldoResultante(saldoNuevo);
                MoraCuentaCorrienteService.fijarVencimiento(mov, saldoAnterior);
                em.persist(mov);

                cuenta.setSaldoActual(saldoNuevo);
                cuenta.setUltimaEdicion(LocalDate.now());
            }

            return recibo;
        });
    }

    private String normalizarClaveOperacion(String claveOperacion) {
        if (claveOperacion == null || claveOperacion.trim().isEmpty()) {
            return null;
        }
        String clave = claveOperacion.trim();
        if (clave.length() > 48) {
            throw new IllegalArgumentException("La clave de operacion es demasiado larga.");
        }
        if (!clave.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("La clave de operacion contiene caracteres no permitidos.");
        }
        return clave;
    }

    private boolean esCuentaCorrienteActiva(String estado) {
        if (estado == null) return false;
        String e = estado.trim().toUpperCase(java.util.Locale.ROOT);
        return e.equals("ACTIVO") || e.equals("ACTIVA");
    }

    private boolean esCuentaCorriente(String nombre) {
        if (nombre == null) return false;
        String n = java.text.Normalizer.normalize(nombre.trim().toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.contains("cuenta corriente") || n.contains("cta cte");
    }

    private CajaSesion buscarCajaAbierta(EntityManager em) {
        return em.createQuery(
                "SELECT s FROM CajaSesion s WHERE s.estado = :estado ORDER BY s.fechaApertura DESC",
                CajaSesion.class)
                .setParameter("estado", CajaSesion.Estado.ABIERTA)
                .setMaxResults(1)
                .getResultStream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Debe abrir la caja antes de confirmar la venta."));
    }

    private void validarEntrada(Recibo recibo, List<ReciboProductos> items,
            List<ReciboMetodoPago> pagos, BigDecimal montoACuenta) {
        if (recibo == null || recibo.getTotalRecibo() == null
                || recibo.getTotalRecibo().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El recibo y su total son obligatorios.");
        }
        if (recibo.getUsuario() == null || recibo.getUsuario().getIdUsuario() == null) {
            throw new IllegalArgumentException("El usuario es obligatorio.");
        }
        if ((recibo.getCliente() == null || recibo.getCliente().getIdCliente() == null)
                && montoACuenta.signum() > 0) {
            throw new IllegalArgumentException("Para financiar una venta debe seleccionar un cliente registrado.");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("La venta debe contener al menos un producto.");
        }
        if (montoACuenta == null || montoACuenta.signum() < 0) {
            throw new IllegalArgumentException("El importe a cuenta corriente no puede ser negativo.");
        }
        if ((pagos == null || pagos.isEmpty()) && montoACuenta.signum() == 0) {
            throw new IllegalArgumentException("Debe indicar un medio de pago o un importe a cuenta corriente.");
        }
    }
}
