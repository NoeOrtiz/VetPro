package veterinaria.servicio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.CajaSesion;
import veterinaria.entidad.CuentaCorriente;
import veterinaria.entidad.CuentaCorrienteMovimiento;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Producto;
import veterinaria.entidad.Recibo;
import veterinaria.entidad.ReciboProductos;
import veterinaria.entidad.StockMovimiento;
import veterinaria.entidad.StockMovimientoTipo;
import veterinaria.entidad.Usuario;
import veterinaria.util.SesionUsuario;

public final class DevolucionVentaService {

    public record Renglon(long id, String producto, int disponible) {}
    public record Seleccion(int cantidad, int reposicion) {}
    public record Importes(BigDecimal total, BigDecimal cuentaCorriente, BigDecimal reintegro) {}
    private record Plan(Recibo recibo, List<ReciboProductos> items, CuentaCorrienteMovimiento deuda,
            CuentaCorriente cuenta, BigDecimal capitalAcreditado, Importes importes) {}

    private static final BigDecimal CERO = BigDecimal.ZERO.setScale(2);
    private final TxRunner tx = new TxRunner();

    public List<Renglon> consultar(long reciboId) {
        return tx.runInTx(em -> {
            administrador(em);
            var devueltos = cantidadesDevueltas(em, reciboId);
            return items(em, reciboId).stream().map(item -> new Renglon(item.getIdReciboProductos(),
                    item.getProducto().getNombre(), item.getCantidad()
                    - devueltos.getOrDefault(item.getIdReciboProductos(), 0)))
                    .filter(item -> item.disponible() > 0).toList();
        });
    }

    public List<MetodoPago> medios() {
        return tx.runInTx(em -> {
            administrador(em);
            return em.createQuery("SELECT m FROM MetodoPago m ORDER BY m.nombre", MetodoPago.class)
                    .getResultList().stream().filter(DevolucionVentaService::medioValido).toList();
        });
    }

    public Importes calcular(long reciboId, Map<Long, Seleccion> seleccion) {
        return tx.runInTx(em -> {
            administrador(em);
            return plan(em, reciboId, Map.copyOf(seleccion)).importes();
        });
    }

    public void registrar(String clave, long reciboId, Map<Long, Seleccion> seleccion,
            String motivo, Integer medioId, String referencia, Importes aprobado) {
        String causa = motivo.strip();
        String comprobante = referencia.strip();
        if (causa.isEmpty() || causa.length() > 255 || comprobante.length() > 255) {
            throw new IllegalArgumentException("Ingresá un motivo y limitá ambos textos a 255 caracteres.");
        }
        Map<Long, Seleccion> cantidades = Map.copyOf(seleccion);
        tx.runInTx(em -> {
            em.find(Recibo.class, reciboId, LockModeType.PESSIMISTIC_WRITE);
            Usuario usuario = administrador(em);
            if (!em.createNativeQuery("SELECT idDevolucion FROM devolucion_venta "
                    + "WHERE idDevolucion = :clave AND idRecibo = :recibo FOR UPDATE")
                    .setParameter("clave", clave).setParameter("recibo", reciboId)
                    .getResultList().isEmpty()) return null;
            Plan plan = plan(em, reciboId, cantidades);
            Importes importe = plan.importes();
            if (!importe.equals(aprobado)) {
                throw new IllegalStateException("Los importes cambiaron. Volvé a revisar la devolución.");
            }

            Date ahora = new Date();
            String descripcion = "Devolución " + clave + " - recibo N. " + reciboId;
            CajaMovimiento caja = importe.reintegro().signum() > 0
                    ? reintegrar(em, plan.recibo(), usuario, medioId, comprobante, importe.reintegro(), ahora, descripcion)
                    : null;
            CuentaCorrienteMovimiento credito = importe.cuentaCorriente().signum() > 0
                    ? acreditar(em, plan, descripcion) : null;
            em.flush();
            em.createNativeQuery("INSERT INTO devolucion_venta "
                    + "(idDevolucion, idRecibo, idUsuario, motivo, importeTotal, importeCuentaCorriente, "
                    + "importeReintegro, idMovimientoCaja, idMovimientoCuentaCorriente, referencia) "
                    + "VALUES (:clave, :recibo, :usuario, :motivo, :total, :cuenta, :reintegro, :caja, :credito, :referencia)")
                    .setParameter("clave", clave).setParameter("recibo", reciboId)
                    .setParameter("usuario", usuario.getIdUsuario()).setParameter("motivo", causa)
                    .setParameter("total", importe.total()).setParameter("cuenta", importe.cuentaCorriente())
                    .setParameter("reintegro", importe.reintegro())
                    .setParameter("caja", caja == null ? null : caja.getIdMovimiento())
                    .setParameter("credito", credito == null ? null : credito.getIdMovimiento())
                    .setParameter("referencia", comprobante.isEmpty() ? null : comprobante).executeUpdate();

            var productosBloqueados = new java.util.HashSet<Integer>();
            for (ReciboProductos item : plan.items()) {
                Seleccion linea = cantidades.get(item.getIdReciboProductos());
                if (linea == null) continue;
                em.createNativeQuery("INSERT INTO devolucion_venta_detalle "
                        + "(idDevolucion, idReciboProductos, cantidad, cantidadRepuesta) "
                        + "VALUES (:clave, :item, :cantidad, :reposicion)")
                        .setParameter("clave", clave).setParameter("item", item.getIdReciboProductos())
                        .setParameter("cantidad", linea.cantidad())
                        .setParameter("reposicion", linea.reposicion()).executeUpdate();
                if (linea.reposicion() > 0) {
                    Producto producto = item.getProducto();
                    if (productosBloqueados.add(producto.getIdProducto())) {
                        em.refresh(producto, LockModeType.PESSIMISTIC_WRITE);
                    }
                    reponer(em, item, usuario, linea.reposicion(), ahora, descripcion);
                }
            }
            return null;
        });
    }

    private static Usuario administrador(EntityManager em) {
        Usuario sesion = SesionUsuario.getInstancia().getUsuario();
        Usuario usuario = sesion == null ? null : em.find(Usuario.class, sesion.getIdUsuario());
        if (usuario == null || !usuario.isActivo() || usuario.getRol() == null
                || !"Administrador".equalsIgnoreCase(usuario.getRol().getNombreRol())) {
            throw new IllegalStateException("Solo un administrador activo puede registrar devoluciones.");
        }
        return usuario;
    }

    private static List<ReciboProductos> items(EntityManager em, long id) {
        return em.createQuery("SELECT i FROM ReciboProductos i JOIN FETCH i.producto "
                        + "WHERE i.recibo.idRecibo = :id ORDER BY i.producto.idProducto, i.idReciboProductos",
                        ReciboProductos.class).setParameter("id", id).getResultList();
    }

    private static Map<Long, Integer> cantidadesDevueltas(EntityManager em, long id) {
        Map<Long, Integer> resultado = new TreeMap<>();
        for (Object r : em.createNativeQuery("SELECT d.idReciboProductos, SUM(d.cantidad) "
                + "FROM devolucion_venta_detalle d JOIN devolucion_venta v ON v.idDevolucion = d.idDevolucion "
                + "WHERE v.idRecibo = :id GROUP BY d.idReciboProductos FOR UPDATE").setParameter("id", id).getResultList()) {
            Object[] fila = (Object[]) r;
            resultado.put(((Number) fila[0]).longValue(), ((Number) fila[1]).intValue());
        }
        return resultado;
    }

    private static Plan plan(EntityManager em, long id, Map<Long, Seleccion> seleccion) {
        Recibo recibo = em.find(Recibo.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (recibo == null || recibo.getTotalRecibo() == null || recibo.getTotalRecibo().signum() <= 0) {
            throw new IllegalArgumentException("El recibo no tiene un total de venta válido.");
        }
        var lineas = items(em, id);
        var devueltos = cantidadesDevueltas(em, id);
        BigDecimal base = CERO;
        BigDecimal antes = CERO;
        BigDecimal despues = CERO;
        int encontradas = 0;
        for (ReciboProductos item : lineas) {
            int previo = devueltos.getOrDefault(item.getIdReciboProductos(), 0);
            Seleccion linea = seleccion.get(item.getIdReciboProductos());
            int cantidad = linea == null ? 0 : linea.cantidad();
            if (linea != null) {
                encontradas++;
                if (cantidad <= 0 || cantidad > item.getCantidad() - previo
                        || linea.reposicion() < 0 || linea.reposicion() > cantidad) {
                    throw new IllegalArgumentException("Revisá las cantidades pendientes y a reponer.");
                }
            }
            BigDecimal importeLinea = item.getTotalCantidad();
            if (importeLinea == null || importeLinea.signum() < 0 || item.getCantidad() <= 0) {
                throw new IllegalStateException("El recibo tiene un producto con importe o cantidad inválidos.");
            }
            base = base.add(importeLinea);
            antes = antes.add(proporcion(importeLinea, previo, item.getCantidad()));
            despues = despues.add(proporcion(importeLinea, previo + cantidad, item.getCantidad()));
        }
        if (encontradas == 0 || encontradas != seleccion.size() || base.signum() == 0) {
            throw new IllegalArgumentException("Seleccioná al menos un producto válido del recibo.");
        }
        BigDecimal total = recibo.getTotalRecibo().multiply(despues).divide(base, 2, RoundingMode.HALF_UP)
                .subtract(recibo.getTotalRecibo().multiply(antes).divide(base, 2, RoundingMode.HALF_UP));
        var cargos = em.createQuery("SELECT m FROM CuentaCorrienteMovimiento m WHERE m.recibo = :recibo "
                        + "AND m.tipoMovimiento = :debito ORDER BY m.idMovimiento", CuentaCorrienteMovimiento.class)
                .setParameter("recibo", recibo)
                .setParameter("debito", CuentaCorrienteMovimiento.TipoMovimiento.DEBITO).getResultList();
        if (cargos.size() > 1) throw new IllegalStateException("El recibo tiene más de un cargo de cuenta corriente.");
        CuentaCorrienteMovimiento deuda = cargos.isEmpty() ? null : cargos.get(0);
        CuentaCorriente cuenta = deuda == null ? null : em.find(CuentaCorriente.class,
                deuda.getCuentaCorriente().getIdCuentaCorriente(), LockModeType.PESSIMISTIC_WRITE);
        if (cuenta != null) em.refresh(cuenta, LockModeType.PESSIMISTIC_WRITE);
        BigDecimal creditoPrevio = CERO;
        BigDecimal capital = CERO;
        if (deuda != null) {
            if (!em.createNativeQuery("SELECT idMovimiento FROM cuentacorrientemovimiento "
                    + "WHERE idMovimientoRevertido = :id FOR UPDATE").setParameter("id", deuda.getIdMovimiento())
                    .getResultList().isEmpty()) {
                throw new IllegalStateException("El cargo de cuenta corriente de este recibo fue revertido.");
            }
            if (deuda.getCapitalFinanciado() == null) {
                throw new IllegalStateException("El cargo histórico no identifica el capital financiado. Revisá la cuenta antes de devolver.");
            }
            BigDecimal restaurado = (BigDecimal) em.createNativeQuery(
                    "SELECT COALESCE(SUM(v.importeCuentaCorriente - COALESCE(i.capitalAplicado, 0)), 0) "
                    + "FROM devolucion_venta v LEFT JOIN cuentacorriente_imputacion i "
                    + "ON i.idMovimientoPago = v.idMovimientoCuentaCorriente AND i.idMovimientoDeuda = :deuda "
                    + "WHERE v.idRecibo = :recibo FOR UPDATE")
                    .setParameter("deuda", deuda.getIdMovimiento()).setParameter("recibo", id).getSingleResult();
            creditoPrevio = deuda.getMonto().subtract(deuda.getCapitalFinanciado())
                    .subtract(restaurado).max(CERO).min(total);
            capital = capitalPendiente(em, deuda).min(total.subtract(creditoPrevio));
        }
        BigDecimal aCuenta = creditoPrevio.add(capital);
        return new Plan(recibo, lineas, deuda, cuenta, capital, new Importes(total, aCuenta, total.subtract(aCuenta)));
    }

    private static BigDecimal capitalPendiente(EntityManager em, CuentaCorrienteMovimiento deuda) {
        BigDecimal pagado = (BigDecimal) em.createNativeQuery(
                "SELECT COALESCE(SUM(i.capitalAplicado), 0) FROM cuentacorriente_imputacion i "
                + "WHERE i.idMovimientoDeuda = :deuda AND NOT EXISTS "
                + "(SELECT 1 FROM cuentacorrientemovimiento r WHERE r.idMovimientoRevertido = i.idMovimientoPago FOR UPDATE) "
                + "FOR UPDATE").setParameter("deuda", deuda.getIdMovimiento()).getSingleResult();
        return deuda.getCapitalFinanciado().subtract(pagado).max(CERO);
    }

    private static BigDecimal proporcion(BigDecimal importe, int cantidad, int total) {
        return importe.multiply(BigDecimal.valueOf(cantidad))
                .divide(BigDecimal.valueOf(total), 12, RoundingMode.HALF_UP);
    }

    private static boolean medioValido(MetodoPago medio) {
        return medio != null && medio.isActivo() && medio.getNombre() != null
                && !medio.getNombre().toLowerCase(java.util.Locale.ROOT).matches(".*(cuenta corriente|cta[.]? cte).*");
    }

    private static CajaMovimiento reintegrar(EntityManager em, Recibo recibo, Usuario usuario,
            Integer medioId, String referencia, BigDecimal importe, Date ahora, String descripcion) {
        MetodoPago medio = medioId == null ? null : em.find(MetodoPago.class, medioId);
        if (!medioValido(medio)) throw new IllegalArgumentException("Seleccioná un medio de reintegro activo.");
        if (!medio.isAfectaEfectivo() && referencia.isBlank()) {
            throw new IllegalArgumentException("Ingresá la referencia del reintegro realizado por ese medio.");
        }
        CajaSesion caja = em.createQuery("SELECT c FROM CajaSesion c WHERE c.estado = :abierta "
                        + "ORDER BY c.fechaApertura DESC", CajaSesion.class)
                .setParameter("abierta", CajaSesion.Estado.ABIERTA).setMaxResults(1)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList().stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Abrí la caja antes de registrar el reintegro."));
        if (medio.isAfectaEfectivo()) {
            BigDecimal movimientos = (BigDecimal) em.createNativeQuery(
                    "SELECT COALESCE(SUM(CASE WHEN tipoMovimiento = 'CREDITO' THEN monto "
                    + "WHEN tipoMovimiento = 'DEBITO' THEN -monto ELSE 0 END), 0) "
                    + "FROM cajamovimiento WHERE idCajaSesion = :caja AND afectaEfectivo = 1 "
                    + "AND COALESCE(eliminado, 0) = 0 FOR UPDATE").setParameter("caja", caja.getIdCajaSesion()).getSingleResult();
            if (caja.getMontoInicial().add(movimientos).compareTo(importe) < 0) {
                throw new IllegalStateException("El efectivo disponible en caja es insuficiente.");
            }
        }
        CajaMovimiento movimiento = new CajaMovimiento();
        movimiento.setCajaSesion(caja);
        movimiento.setMonto(importe);
        movimiento.setTipoMovimiento(CajaMovimiento.TipoMovimiento.DEBITO);
        movimiento.setFecha(ahora);
        movimiento.setFechaHora(ahora);
        movimiento.setUsuario(usuario);
        movimiento.setRecibo(recibo);
        movimiento.setMetodoPago(medio);
        movimiento.setAfectaEfectivo(medio.isAfectaEfectivo());
        movimiento.setDescripcion(descripcion);
        em.persist(movimiento);
        return movimiento;
    }

    private static CuentaCorrienteMovimiento acreditar(EntityManager em, Plan plan, String descripcion) {
        BigDecimal importe = plan.importes().cuentaCorriente();
        CuentaCorriente cuenta = plan.cuenta();
        BigDecimal saldo = MoraCuentaCorrienteService.saldo(cuenta).add(importe);
        LocalDate hoy = LocalDate.now();
        var credito = new CuentaCorrienteMovimiento(null, cuenta, hoy, descripcion,
                CuentaCorrienteMovimiento.TipoMovimiento.CREDITO, importe, saldo);
        credito.setRecibo(plan.recibo());
        em.persist(credito);
        em.flush();
        em.createNativeQuery("INSERT INTO cuentacorriente_imputacion "
                + "(idMovimientoPago, idMovimientoDeuda, capitalAplicado, interesAplicado) "
                + "VALUES (:credito, :deuda, :capital, 0)")
                .setParameter("credito", credito.getIdMovimiento())
                .setParameter("deuda", plan.deuda().getIdMovimiento())
                .setParameter("capital", plan.capitalAcreditado()).executeUpdate();
        cuenta.setSaldoActual(saldo);
        cuenta.setUltimaEdicion(hoy);
        return credito;
    }

    private static void reponer(EntityManager em, ReciboProductos item, Usuario usuario,
            int cantidad, Date ahora, String descripcion) {
        Producto producto = item.getProducto();
        int anterior = producto.getStock() == null ? 0 : producto.getStock();
        int nuevo = Math.addExact(anterior, cantidad);
        producto.setStock(nuevo);
        StockMovimiento movimiento = new StockMovimiento();
        movimiento.setFecha(ahora);
        movimiento.setTipo(StockMovimientoTipo.AJUSTE_POSITIVO);
        movimiento.setCantidad(cantidad);
        movimiento.setStockAntes(anterior);
        movimiento.setStockDespues(nuevo);
        movimiento.setProducto(producto);
        movimiento.setUsuario(usuario);
        movimiento.setRecibo(item.getRecibo());
        movimiento.setObservacion(descripcion);
        em.persist(movimiento);
    }
}
