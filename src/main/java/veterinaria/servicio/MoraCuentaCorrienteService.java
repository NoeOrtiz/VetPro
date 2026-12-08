package veterinaria.servicio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.entidad.CuentaCorriente;
import veterinaria.entidad.CuentaCorrienteMovimiento;

import static veterinaria.servicio.ConfiguracionService.*;

public final class MoraCuentaCorrienteService {
    public static final String SUSPENDIDA = "Suspendida por mora";
    private static final BigDecimal CERO = BigDecimal.ZERO;
    private final TxRunner tx = new TxRunner();

    public CuentaCorriente revisarCuenta(Integer id, LocalDate hoy) {
        return tx.runInTx(em -> {
            CuentaCorriente cuenta = em.find(CuentaCorriente.class, id, LockModeType.PESSIMISTIC_WRITE);
            if (cuenta != null) revisar(em, cuenta, hoy);
            return cuenta;
        });
    }

    void revisarPorCliente(Integer idCliente, LocalDate hoy) {
        tx.runInTxVoid(em -> {
            List<CuentaCorriente> cuentas = em.createQuery(
                    "SELECT c FROM CuentaCorriente c WHERE c.cliente.idCliente = :id", CuentaCorriente.class)
                    .setParameter("id", idCliente).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
            for (CuentaCorriente cuenta : cuentas) revisar(em, cuenta, hoy);
            return null;
        });
    }

    static boolean suspendida(CuentaCorriente cuenta) {
        return SUSPENDIDA.equalsIgnoreCase(cuenta.getEstado());
    }

    public static boolean admiteCobro(CuentaCorriente cuenta) {
        return cuenta != null && (suspendida(cuenta) || activa(cuenta));
    }

    private static boolean activa(CuentaCorriente cuenta) {
        return "Activa".equalsIgnoreCase(cuenta.getEstado()) || "Activo".equalsIgnoreCase(cuenta.getEstado());
    }

    static void fijarVencimiento(CuentaCorrienteMovimiento venta, BigDecimal saldoAnterior) {
        int plazo = Math.max(0, new ConfiguracionService().getInt("CC_PLAZO_PAGO_DIAS", 30));
        venta.setFechaVencimiento(venta.getFechaMovimiento().plusDays(plazo));
        venta.setCapitalFinanciado(venta.getMonto().subtract(saldoAnterior.max(CERO)).max(CERO));
    }

    // El llamador mantiene bloqueada la cuenta durante toda la transacción.
    static void revisar(EntityManager em, CuentaCorriente cuenta, LocalDate hoy) {
        if (!admiteCobro(cuenta) || saldo(cuenta).signum() >= 0) return;
        ConfiguracionService config = new ConfiguracionService();
        int primerDia = Math.max(1, config.getInt(KEY_CC_MORA_PRIMER_TRAMO_DIAS, DEFAULT_CC_MORA_PRIMER_TRAMO_DIAS));
        int segundoDia = Math.max(primerDia + 1,
                config.getInt(KEY_CC_MORA_SEGUNDO_TRAMO_DIAS, DEFAULT_CC_MORA_SEGUNDO_TRAMO_DIAS));
        int suspension = Math.max(segundoDia + 1,
                config.getInt(KEY_CC_MORA_SUSPENSION_DIAS, DEFAULT_CC_MORA_SUSPENSION_DIAS));
        BigDecimal primeraTasa = tasa(config, KEY_CC_MORA_PRIMER_TRAMO_PORC);
        BigDecimal segundaTasa = tasa(config, KEY_CC_MORA_SEGUNDO_TRAMO_PORC);
        if (segundaTasa.signum() > 0 && segundaTasa.compareTo(primeraTasa) < 0) {
            throw new IllegalStateException("La tasa total del segundo tramo debe ser igual o mayor a la primera.");
        }
        for (Deuda deuda : deudas(em, cuenta)) {
            long dias = ChronoUnit.DAYS.between(deuda.movimiento().getFechaVencimiento(), hoy);
            if (deuda.capital().signum() <= 0 && deuda.interes().signum() <= 0) continue;
            if (dias >= primerDia) {
                cargo(em, cuenta, deuda, hoy, 1, primeraTasa);
            }
            if (dias >= segundoDia) {
                cargo(em, cuenta, deuda, hoy, 2, segundaTasa.subtract(primeraTasa).max(CERO));
            }
            if (dias >= suspension && activa(cuenta)) {
                cuenta.setEstado(SUSPENDIDA);
                cuenta.setFechaSuspension(hoy);
                cuenta.setMotivoSuspension("Mora de " + dias + " días. Movimiento N.º "
                        + deuda.movimiento().getIdMovimiento());
                cuenta.setUltimaEdicion(hoy);
            }
        }
    }

    private static BigDecimal tasa(ConfiguracionService config, String clave) {
        try {
            BigDecimal valor = new BigDecimal(config.getString(clave, "0").replace(',', '.'));
            if (valor.signum() >= 0 && valor.compareTo(new BigDecimal("100")) <= 0) {
                return valor.setScale(4, RoundingMode.HALF_UP);
            }
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("Porcentaje de mora inválido: " + clave, ex);
        }
        throw new IllegalStateException("El porcentaje de mora debe estar entre 0 y 100: " + clave);
    }

    private static void cargo(EntityManager em, CuentaCorriente cuenta, Deuda deuda,
            LocalDate hoy, int tramo, BigDecimal tasa) {
        BigDecimal monto = deuda.capital().multiply(tasa).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
        if (monto.signum() == 0) return;
        Integer idDeuda = deuda.movimiento().getIdMovimiento();
        if (!em.createNativeQuery("SELECT 1 FROM cuentacorriente_cargo_mora "
                + "WHERE idMovimientoDeuda = :deuda AND tramo = :tramo")
                .setParameter("deuda", idDeuda).setParameter("tramo", tramo).getResultList().isEmpty()) return;

        CuentaCorrienteMovimiento cargo = new CuentaCorrienteMovimiento();
        cargo.setCuentaCorriente(cuenta);
        cargo.setFechaMovimiento(hoy);
        cargo.setTipoMovimiento(CuentaCorrienteMovimiento.TipoMovimiento.DEBITO);
        cargo.setDescripcion("Interés por mora, tramo " + tramo + " (Mov. #" + idDeuda + ")");
        cargo.setMonto(monto);
        cargo.setSaldoResultante(saldo(cuenta).subtract(monto));
        em.persist(cargo);
        em.flush();
        em.createNativeQuery("INSERT INTO cuentacorriente_cargo_mora "
                + "(idMovimientoDeuda, tramo, idMovimientoCargo, capitalBase, porcentajeAplicado) "
                + "VALUES (:deuda, :tramo, :cargo, :capital, :tasa)")
                .setParameter("deuda", idDeuda).setParameter("tramo", tramo)
                .setParameter("cargo", cargo.getIdMovimiento()).setParameter("capital", deuda.capital())
                .setParameter("tasa", tasa).executeUpdate();
        cuenta.setSaldoActual(cargo.getSaldoResultante());
        cuenta.setUltimaEdicion(hoy);
    }

    static void imputar(EntityManager em, CuentaCorriente cuenta, CuentaCorrienteMovimiento pago) {
        List<Deuda> deudas = deudas(em, cuenta);
        if (deudas.isEmpty()) return;
        BigDecimal total = CERO;
        for (Deuda deuda : deudas) total = total.add(deuda.capital()).add(deuda.interes());
        // El saldo anterior sin detalle de venta se cancela primero.
        BigDecimal anterior = saldo(cuenta).negate().subtract(total).max(CERO);
        BigDecimal restante = pago.getMonto().subtract(anterior).max(CERO);
        for (Deuda deuda : deudas) {
            if (restante.signum() <= 0) break;
            BigDecimal capital = restante.min(deuda.capital());
            BigDecimal interes = restante.subtract(capital).min(deuda.interes());
            if (capital.add(interes).signum() == 0) continue;
            em.createNativeQuery("INSERT INTO cuentacorriente_imputacion "
                    + "(idMovimientoPago, idMovimientoDeuda, capitalAplicado, interesAplicado) "
                    + "VALUES (:pago, :deuda, :capital, :interes)")
                    .setParameter("pago", pago.getIdMovimiento())
                    .setParameter("deuda", deuda.movimiento().getIdMovimiento())
                    .setParameter("capital", capital).setParameter("interes", interes).executeUpdate();
            restante = restante.subtract(capital).subtract(interes);
        }
    }

    static boolean tieneDependencias(EntityManager em, Integer id) {
        return !em.createNativeQuery("SELECT 1 FROM cuentacorriente_cargo_mora "
                + "WHERE idMovimientoCargo = :id OR idMovimientoDeuda = :id "
                + "UNION ALL SELECT 1 FROM cuentacorriente_imputacion WHERE idMovimientoDeuda = :id")
                .setParameter("id", id).setMaxResults(1).getResultList().isEmpty();
    }

    private static List<Deuda> deudas(EntityManager em, CuentaCorriente cuenta) {
        List<CuentaCorrienteMovimiento> ventas = em.createQuery(
                "SELECT m FROM CuentaCorrienteMovimiento m WHERE m.idCuentaCorriente = :cuenta "
                + "AND m.fechaVencimiento IS NOT NULL AND m.capitalFinanciado > 0 "
                + "AND NOT EXISTS (SELECT r FROM CuentaCorrienteMovimiento r WHERE r.movimientoRevertido = m) "
                + "ORDER BY m.fechaMovimiento, m.idMovimiento", CuentaCorrienteMovimiento.class)
                .setParameter("cuenta", cuenta).getResultList();
        List<Deuda> resultado = new ArrayList<>(ventas.size());
        for (CuentaCorrienteMovimiento venta : ventas) {
            resultado.add(calcularDeuda(em, venta));
        }
        return resultado;
    }

    private static Deuda calcularDeuda(EntityManager em, CuentaCorrienteMovimiento venta) {
        Object[] aplicado = (Object[]) em.createNativeQuery(
                "SELECT COALESCE(SUM(i.capitalAplicado), 0), COALESCE(SUM(i.interesAplicado), 0) "
                + "FROM cuentacorriente_imputacion i WHERE i.idMovimientoDeuda = :id "
                + "AND NOT EXISTS (SELECT 1 FROM cuentacorrientemovimiento r "
                + "WHERE r.idMovimientoRevertido = i.idMovimientoPago)")
                .setParameter("id", venta.getIdMovimiento()).getSingleResult();
        BigDecimal intereses = (BigDecimal) em.createNativeQuery(
                "SELECT COALESCE(SUM(m.monto), 0) FROM cuentacorriente_cargo_mora c "
                + "JOIN cuentacorrientemovimiento m ON m.idMovimiento = c.idMovimientoCargo "
                + "WHERE c.idMovimientoDeuda = :id")
                .setParameter("id", venta.getIdMovimiento()).getSingleResult();
        return new Deuda(venta,
                venta.getCapitalFinanciado().subtract((BigDecimal) aplicado[0]).max(CERO),
                intereses.subtract((BigDecimal) aplicado[1]).max(CERO));
    }

    /** Días vencidos por movimiento con capital o intereses pendientes. */
    public java.util.Map<Integer, Long> consultarAtrasos(Integer cuentaId, LocalDate hoy) {
        return tx.runInTx(em -> {
            var resultado = new java.util.HashMap<Integer, Long>();
            CuentaCorriente cuenta = em.getReference(CuentaCorriente.class, cuentaId);
            for (Deuda deuda : deudas(em, cuenta)) {
                long dias = diasAtraso(deuda, hoy);
                if (dias > 0) resultado.put(deuda.movimiento().getIdMovimiento(), dias);
            }
            return resultado;
        });
    }

    private static long diasAtraso(Deuda deuda, LocalDate hoy) {
        if (deuda == null || (deuda.capital().signum() <= 0 && deuda.interes().signum() <= 0)) return 0;
        return Math.max(0, ChronoUnit.DAYS.between(deuda.movimiento().getFechaVencimiento(), hoy));
    }

    public record DetalleMovimiento(Integer id, LocalDate fecha, String tipo, String descripcion,
            BigDecimal monto, LocalDate vencimiento, BigDecimal capitalPendiente,
            long diasAtraso, String medioPago, boolean comprobante) {}

    public DetalleMovimiento consultarMovimiento(Integer id, Integer cuentaId, LocalDate hoy) {
        return tx.runInTx(em -> {
            CuentaCorrienteMovimiento movimiento = em.find(CuentaCorrienteMovimiento.class, id);
            if (movimiento == null || !cuentaId.equals(movimiento.getCuentaCorriente().getIdCuentaCorriente())) {
                return null;
            }
            boolean revertido = !em.createQuery(
                    "SELECT r.idMovimiento FROM CuentaCorrienteMovimiento r WHERE r.movimientoRevertido = :movimiento",
                    Integer.class).setParameter("movimiento", movimiento).setMaxResults(1).getResultList().isEmpty();
            LocalDate vence = movimiento.getFechaVencimiento();
            BigDecimal capital = null;
            long atraso = 0;
            if (vence != null && movimiento.getCapitalFinanciado() != null
                    && movimiento.getCapitalFinanciado().signum() > 0) {
                Deuda deuda = revertido ? null : calcularDeuda(em, movimiento);
                capital = deuda == null ? CERO : deuda.capital();
                atraso = diasAtraso(deuda, hoy);
            }
            String descripcion = java.util.Objects.toString(movimiento.getDescripcion(), "");
            boolean esCredito = movimiento.getTipoMovimiento() == CuentaCorrienteMovimiento.TipoMovimiento.CREDITO;
            boolean esPago = esCredito && movimiento.getMovimientoRevertido() == null
                    && (movimiento.getRecibo() != null || descripcion.toLowerCase(java.util.Locale.ROOT).startsWith("pago")
                        || descripcion.toLowerCase(java.util.Locale.ROOT).startsWith("cobro"));
            String medio = esPago ? medioPago(em, movimiento) : "";
            return new DetalleMovimiento(id, movimiento.getFechaMovimiento(),
                    java.util.Objects.toString(movimiento.getTipoMovimiento(), ""), descripcion,
                    movimiento.getMonto(), vence, capital, atraso, medio, esPago && !revertido);
        });
    }

    private static String medioPago(EntityManager em, CuentaCorrienteMovimiento movimiento) {
        List<String> medios = em.createQuery(
                "SELECT m.metodoPago.nombre FROM CajaMovimiento m WHERE m.descripcion = :descripcion "
                + "AND m.anulado = false AND m.eliminado = false", String.class)
                .setParameter("descripcion", "Cobro cuenta corriente N.º " + movimiento.getIdMovimiento())
                .setMaxResults(1).getResultList();
        if (!medios.isEmpty()) return medios.get(0);
        if (movimiento.getRecibo() == null) return "";
        return String.join(", ", em.createQuery(
                "SELECT DISTINCT p.metodoPago.nombre FROM ReciboMetodoPago p WHERE p.recibo = :recibo "
                + "AND LOWER(p.metodoPago.nombre) NOT LIKE '%cuenta corriente%'", String.class)
                .setParameter("recibo", movimiento.getRecibo()).getResultList());
    }

    static BigDecimal saldo(CuentaCorriente cuenta) {
        if (cuenta.getSaldoActual() != null) return cuenta.getSaldoActual();
        return cuenta.getSaldoInicial() == null ? CERO : cuenta.getSaldoInicial();
    }

    private record Deuda(CuentaCorrienteMovimiento movimiento, BigDecimal capital, BigDecimal interes) {}
}
