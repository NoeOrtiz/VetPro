package veterinaria.servicio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;
import javax.persistence.LockModeType;
import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.CompraProveedor;
import veterinaria.entidad.CompraProveedorEstado;
import veterinaria.entidad.CompraProveedorPago;
import veterinaria.entidad.Proveedor;
import veterinaria.entidad.CajaSesion;
import veterinaria.entidad.CuentaCorrienteProveedor;
import veterinaria.entidad.CuentaCorrienteProveedorMovimiento;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Usuario;
import veterinaria.util.AuditoriaLogger;

/** Pago real de deuda a proveedor: reduce la deuda y registra el egreso de Caja en una sola transacción. */
public class PagoProveedorService {
    private final TxRunner tx = new TxRunner();

    public Integer registrarPago(Integer idCuenta, Integer idMetodoPago, BigDecimal monto,
            Usuario usuario, String claveOperacion) {
        return registrarPagoFactura(idCuenta,null,idMetodoPago,monto,usuario,claveOperacion);
    }

    public Integer registrarPagoFactura(Integer idCuenta,Long idFactura,Integer idMetodoPago,BigDecimal monto,
            Usuario usuario,String claveOperacion){
        if (idCuenta == null || idMetodoPago == null || monto == null || monto.signum() <= 0 || monto.stripTrailingZeros().scale()>2)
            throw new IllegalArgumentException("Datos de pago inválidos.");
        if (usuario == null || usuario.getIdUsuario() == null)
            throw new IllegalArgumentException("Usuario inválido.");
        String clave = normalizarClave(claveOperacion);

        Integer idMov = tx.runInTx(em -> {
            var cuentaInicial=em.find(CuentaCorrienteProveedor.class,idCuenta);
            if(cuentaInicial==null||cuentaInicial.getProveedor()==null)throw new IllegalStateException("Cuenta de proveedor inválida.");
            Integer idProveedor=cuentaInicial.getProveedor().getIdProveedor();
            em.find(Proveedor.class,idProveedor,LockModeType.PESSIMISTIC_WRITE);
            // Actualizar el saldo bajo el mismo orden de bloqueo que el alta de factura.
            em.refresh(cuentaInicial,LockModeType.PESSIMISTIC_WRITE);
            CajaMovimiento existente = em.createQuery("SELECT m FROM CajaMovimiento m WHERE m.claveOperacion = :c", CajaMovimiento.class)
                    .setParameter("c", clave).setLockMode(LockModeType.PESSIMISTIC_WRITE).setMaxResults(1).getResultStream().findFirst().orElse(null);
            if (existente != null) {
                // Reintento seguro: la operación ya fue aplicada, no vuelve a reducir la deuda.
                return 0;
            }

            CuentaCorrienteProveedor cc = em.find(CuentaCorrienteProveedor.class, idCuenta, LockModeType.PESSIMISTIC_WRITE);
            if (cc == null || !"ACTIVA".equalsIgnoreCase(cc.getEstado())) throw new IllegalStateException("La cuenta del proveedor no está activa.");
            BigDecimal deuda = cc.getSaldoActual() == null ? BigDecimal.ZERO : cc.getSaldoActual();
            if (deuda.signum() <= 0) throw new IllegalStateException("El proveedor no registra deuda pendiente.");
            if (monto.compareTo(deuda) > 0) throw new IllegalStateException("El pago supera la deuda pendiente.");
            var facturas=em.createQuery("SELECT f FROM CompraProveedor f WHERE f.proveedor.idProveedor=:p "
                    +"AND f.estado<>:anulada AND f.saldoPendiente>0 ORDER BY f.fecha,f.idCompraProveedor",CompraProveedor.class)
                    .setParameter("p",idProveedor).setParameter("anulada",CompraProveedorEstado.ANULADA)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
            BigDecimal suma=facturas.stream().map(CompraProveedor::getSaldoPendiente).reduce(BigDecimal.ZERO,BigDecimal::add);
            if(suma.compareTo(deuda)!=0)throw new IllegalStateException("El saldo histórico de la cuenta no coincide con las facturas. Debe revisarse antes de imputar pagos.");
            CompraProveedor factura=facturas.stream().filter(f->idFactura==null||idFactura.equals(f.getIdCompraProveedor()))
                    .findFirst().orElseThrow(()->new IllegalStateException("La factura no tiene saldo pendiente o no pertenece al proveedor."));
            if(monto.compareTo(factura.getSaldoPendiente())>0)
                throw new IllegalArgumentException("El pago supera el saldo de la factura seleccionada.");

            MetodoPago mp = em.find(MetodoPago.class, idMetodoPago);
            if (mp == null || !mp.isActivo()) throw new IllegalStateException("El medio de pago no está activo.");
            if (esCuentaCorriente(mp.getNombre()))
                throw new IllegalArgumentException("Cuenta Corriente no es un medio de pago.");
            Usuario u = em.find(Usuario.class, usuario.getIdUsuario());
            if (u == null || !u.isActivo()) throw new IllegalStateException("El usuario no está activo.");
            CajaSesion sesion = em.createQuery("SELECT s FROM CajaSesion s WHERE s.estado = :e ORDER BY s.fechaApertura DESC", CajaSesion.class)
                    .setParameter("e", CajaSesion.Estado.ABIERTA).setMaxResults(1).getResultStream().findFirst()
                    .orElseThrow(() -> new IllegalStateException("Debe abrir la caja antes de pagar una deuda a proveedor."));

            // Bloquea la sesión durante el pago: un cierre concurrente no puede
            // confirmar mientras se registra el egreso.
            em.lock(sesion, LockModeType.PESSIMISTIC_WRITE);
            if (sesion.getEstado() != CajaSesion.Estado.ABIERTA)
                throw new IllegalStateException("La caja se cerró antes de confirmar el pago.");

            if(mp.isAfectaEfectivo()){
                BigDecimal disponible=EgresoCajaService.efectivo(em,sesion,true);
                if(monto.compareTo(disponible)>0)throw new IllegalStateException("Efectivo insuficiente en Caja. Disponible: "
                        +veterinaria.util.MoneyUtil.formatPesos(disponible));
            }
            BigDecimal nuevoSaldo = deuda.subtract(monto);
            CuentaCorrienteProveedorMovimiento movCC = new CuentaCorrienteProveedorMovimiento();
            movCC.setCuentaCorrienteProveedor(cc); movCC.setFechaMovimiento(LocalDate.now());
            movCC.setDescripcion("Pago de deuda a proveedor - Factura "+factura.getNumeroFactura()); movCC.setCompraProveedor(factura); movCC.setTipoMovimiento(CuentaCorrienteProveedorMovimiento.TipoMovimiento.CREDITO);
            movCC.setMonto(monto); movCC.setSaldoResultante(nuevoSaldo); em.persist(movCC);
            cc.setSaldoActual(nuevoSaldo); cc.setUltimaEdicion(LocalDate.now()); em.merge(cc);

            CajaMovimiento caja = new CajaMovimiento(); Date ahora = new Date();
            caja.setCajaSesion(sesion); caja.setTipoMovimiento(CajaMovimiento.TipoMovimiento.DEBITO); caja.setMonto(monto);
            caja.setFecha(ahora); caja.setFechaHora(ahora); caja.setUsuario(u); caja.setMetodoPago(mp);
            caja.setAfectaEfectivo(mp.isAfectaEfectivo()); caja.setDescripcion("Pago de deuda a proveedor - Factura " + factura.getNumeroFactura()); caja.setClaveOperacion(clave);
            em.persist(caja);
            factura.setSaldoPendiente(factura.getSaldoPendiente().subtract(monto));
            CompraProveedorPago aplicacion=new CompraProveedorPago();
            aplicacion.setCompra(factura);aplicacion.setMetodoPago(mp);aplicacion.setMonto(monto);aplicacion.setCajaMovimiento(caja);
            em.persist(aplicacion);
            em.flush();
            return movCC.getIdMovimiento();
        });
        if (idMov != null && idMov > 0) {
            AuditoriaLogger.evento("PAGO_DEUDA_PROVEEDOR",
                    "cuentaId=" + idCuenta + " monto=" + monto + " movimientoId=" + idMov, usuario);
        }
        return idMov;
    }

    private boolean esCuentaCorriente(String nombre) {
        if (nombre == null) return false;
        String n = java.text.Normalizer.normalize(nombre.trim().toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.contains("cuenta corriente") || n.contains("cta cte");
    }

    private String normalizarClave(String clave) {
        String c = clave == null ? "" : clave.trim();
        if (c.isEmpty() || c.length() > 48 || !c.matches("[A-Za-z0-9-]+"))
            throw new IllegalArgumentException("Clave de operación inválida.");
        return c;
    }
}
