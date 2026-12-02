package veterinaria.servicio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.Date;
import javax.persistence.EntityManager;
import javax.persistence.NoResultException;
import javax.persistence.TypedQuery;
import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.CajaSesion;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.CuentaCorriente;
import veterinaria.entidad.CuentaCorrienteMovimiento;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Usuario;

public class CobroCuentaCorrienteTxService {

    private final TxRunner tx = new TxRunner();

    public static class ResultadoCobro {
        private final boolean ok;
        private final Integer idMovimientoCuentaCorriente;
        private final String error;

        public ResultadoCobro(boolean ok, Integer idMovimientoCuentaCorriente, String error) {
            this.ok = ok;
            this.idMovimientoCuentaCorriente = idMovimientoCuentaCorriente;
            this.error = error;
        }

        public boolean isOk() {
            return ok;
        }

        public Integer getIdMovimientoCuentaCorriente() {
            return idMovimientoCuentaCorriente;
        }

        public String getError() {
            return error;
        }
    }

    public ResultadoCobro registrarCobro(Integer idCliente,
                                         BigDecimal monto,
                                         MetodoPago metodoPago,
                                         Usuario usuario,
                                         String descripcion) {
        try {
            Integer idMov = tx.runInTx(em -> registrarCobroInternal(em, idCliente, monto, metodoPago, usuario, descripcion));
            return new ResultadoCobro(true, idMov, null);
        } catch (Exception e) {
            return new ResultadoCobro(false, null, e.getMessage());
        }
    }

    private Integer registrarCobroInternal(EntityManager em,
                                          Integer idCliente,
                                          BigDecimal monto,
                                          MetodoPago metodoPago,
                                          Usuario usuario,
                                          String descripcion) {

        if (idCliente == null || idCliente <= 0) {
            throw new IllegalArgumentException("Cliente inválido para cobro de Cuenta Corriente.");
        }
        if (usuario == null) {
            throw new IllegalArgumentException("Usuario nulo.");
        }
        if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El monto del cobro debe ser mayor a 0.");
        }

        CuentaCorriente cc = obtenerCuentaParaCobro(em, idCliente);
        if (cc == null) {
            throw new IllegalStateException("El cliente no tiene una Cuenta Corriente habilitada para cobros.");
        }

        Cliente cliente = em.find(Cliente.class, idCliente);
        if (cliente == null) {
            throw new IllegalStateException("No se encontró el cliente seleccionado.");
        }

        MoraCuentaCorrienteService.revisar(em, cc, LocalDate.now());
        BigDecimal saldoActual = MoraCuentaCorrienteService.saldo(cc);
        if (monto.compareTo(saldoActual.negate()) > 0) {
            throw new IllegalStateException("El pago supera el saldo adeudado actual.");
        }

        BigDecimal saldoResultante = saldoActual.add(monto);

        CuentaCorrienteMovimiento movCC = new CuentaCorrienteMovimiento();
        movCC.setCuentaCorriente(cc);
        movCC.setFechaMovimiento(LocalDate.now());
        movCC.setTipoMovimiento(CuentaCorrienteMovimiento.TipoMovimiento.CREDITO);
        movCC.setMonto(monto);
        movCC.setSaldoResultante(saldoResultante);
        movCC.setDescripcion((descripcion != null && !descripcion.trim().isEmpty()) ? descripcion.trim() : "Pago Cuenta Corriente");
        em.persist(movCC);
        em.flush();
        MoraCuentaCorrienteService.imputar(em, cc, movCC);

        cc.setSaldoActual(saldoResultante);
        cc.setUltimaEdicion(LocalDate.now());
        em.merge(cc);

        MetodoPago mpManaged = resolveMetodoPagoManaged(em, metodoPago);
        if (mpManaged == null || mpManaged.getIdMetodoPago() == null || !mpManaged.isActivo()) {
            throw new IllegalStateException("Debe seleccionar un método de pago activo.");
        }
        String nombreMetodo = mpManaged.getNombre() == null ? "" : mpManaged.getNombre().toLowerCase();
        if (nombreMetodo.contains("cuenta corriente") || nombreMetodo.contains("cta cte")) {
            throw new IllegalArgumentException("La Cuenta Corriente no es un medio de cobro.");
        }
        CajaSesion sesion = em.createQuery(
                "SELECT s FROM CajaSesion s WHERE s.estado = :estado ORDER BY s.fechaApertura DESC",
                CajaSesion.class)
                .setParameter("estado", CajaSesion.Estado.ABIERTA)
                .setMaxResults(1)
                .getResultStream().findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Debe abrir la caja antes de registrar el cobro."));
        CajaMovimiento movCaja = new CajaMovimiento();
        movCaja.setFecha(onlyDate(new Date()));
        movCaja.setFechaHora(new Date());
        movCaja.setCajaSesion(sesion);
        movCaja.setAfectaEfectivo(mpManaged.isAfectaEfectivo());
        movCaja.setUsuario(usuario);
        movCaja.setRecibo(null);
        movCaja.setMetodoPago(mpManaged);
        movCaja.setMonto(monto);
        movCaja.setTipoMovimiento(CajaMovimiento.TipoMovimiento.CREDITO);
        String descCaja = "Cobro CC - " + safeCliente(cliente);
        if (movCC.getIdMovimiento() != null) {
            descCaja += " (MovCC #" + movCC.getIdMovimiento() + ")";
        }
        if (mpManaged != null && mpManaged.getNombre() != null && !mpManaged.getNombre().trim().isEmpty()) {
            descCaja += " - " + mpManaged.getNombre().trim();
        }
        movCaja.setDescripcion(descCaja);
        movCaja.setEliminado(false);
        em.persist(movCaja);

        return movCC.getIdMovimiento();
    }

    private String safeCliente(Cliente c) {
        if (c == null) return "Cliente";
        if (c.getRazonSocial() != null && !c.getRazonSocial().trim().isEmpty()) return c.getRazonSocial().trim();
        return "Cliente #" + c.getIdCliente();
    }

    private Date onlyDate(Date d) {
        if (d == null) return null;
        Calendar cal = Calendar.getInstance();
        cal.setTime(d);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }

    private MetodoPago resolveMetodoPagoManaged(EntityManager em, MetodoPago mp) {
        if (mp == null) return null;
        if (mp.getIdMetodoPago() != null) {
            MetodoPago managed = em.find(MetodoPago.class, mp.getIdMetodoPago());
            return (managed != null) ? managed : mp;
        }
        return mp;
    }

    private CuentaCorriente obtenerCuentaParaCobro(EntityManager em, Integer idCliente) {
        try {
            TypedQuery<CuentaCorriente> query = em.createQuery(
                    "SELECT c FROM CuentaCorriente c WHERE c.cliente.idCliente = :idCliente AND UPPER(c.estado) IN ('ACTIVO','ACTIVA','SUSPENDIDA POR MORA')",
                    CuentaCorriente.class
            );
            query.setParameter("idCliente", idCliente);
            return query.setLockMode(javax.persistence.LockModeType.PESSIMISTIC_WRITE).getSingleResult();
        } catch (NoResultException e) {
            return null;
        }
    }
}
