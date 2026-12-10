package veterinaria.servicio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.entidad.*;
import veterinaria.entidad.util.ProveedorItem;
import veterinaria.util.MoneyUtil;

/** Gasto directo en efectivo: no crea facturas ni deuda con proveedores. */
public final class EgresoCajaService {
    private final TxRunner tx = new TxRunner();

    public record Datos(BigDecimal monto, String concepto, Integer proveedorId,
            String comprobante, LocalDate fecha, String observacion) {
        public Datos {
            if (monto == null || monto.signum() <= 0) throw new IllegalArgumentException("Ingresá un importe mayor a cero.");
            monto = monto.setScale(2, RoundingMode.UNNECESSARY);
            concepto = Objects.toString(concepto, "").strip();
            comprobante = Objects.toString(comprobante, "").strip();
            observacion = Objects.toString(observacion, "").strip();
            if (concepto.isBlank()) throw new IllegalArgumentException("Ingresá el concepto del gasto.");
            if (proveedorId == null || proveedorId <= 0) throw new IllegalArgumentException("Seleccioná un proveedor.");
        }

        public String descripcion(String proveedor) {
            StringBuilder texto = new StringBuilder("Gasto / egreso: ").append(concepto)
                    .append(" | Proveedor: ").append(proveedor).append(" (ID ").append(proveedorId).append(")");
            if (!comprobante.isBlank()) texto.append(" | Comprobante: ").append(comprobante);
            if (fecha != null) texto.append(" | Fecha: ").append(fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            if (!observacion.isBlank()) texto.append(" | Observación: ").append(observacion);
            if (texto.length() > 255) throw new IllegalArgumentException("El detalle completo admite hasta 255 caracteres. Acotá el concepto o la observación.");
            return texto.toString();
        }
    }

    public record EstadoCaja(Long idSesion, BigDecimal disponible) {}

    public EstadoCaja consultarDisponible() {
        return tx.runInTx(em -> {
            CajaSesion sesion = sesionAbierta(em, false);
            return new EstadoCaja(sesion.getIdCajaSesion(), efectivo(em, sesion, false));
        });
    }

    public List<ProveedorItem> consultarProveedores() {
        return tx.runInTx(em -> em.createQuery("SELECT p FROM Proveedor p LEFT JOIN FETCH p.persona WHERE LOWER(TRIM(p.estado)) = 'activo' ORDER BY p.razonSocial", Proveedor.class)
                .getResultList().stream().map(p -> new ProveedorItem(p.getIdProveedor(), nombre(p))).toList());
    }

    public Long registrar(Datos datos, Usuario usuario, String clave, Long idSesion) {
        Objects.requireNonNull(datos);
        if (usuario == null || usuario.getIdUsuario() == null) throw new IllegalArgumentException("Usuario requerido.");
        if (clave == null || !clave.matches("EGRESO-[a-f0-9-]{36}")) throw new IllegalArgumentException("Clave de operación inválida.");
        boolean[] nuevo = {false};
        Long id = tx.runInTx(em -> {
            CajaSesion sesion = em.find(CajaSesion.class, idSesion, LockModeType.PESSIMISTIC_WRITE);
            if (sesion == null) throw new IllegalStateException("La sesión de Caja no existe.");
            Proveedor proveedor = em.find(Proveedor.class, datos.proveedorId());
            if (proveedor == null) throw new IllegalStateException("El proveedor no existe.");
            String descripcion = datos.descripcion(nombre(proveedor));
            CajaMovimiento previo = em.createQuery("SELECT m FROM CajaMovimiento m WHERE m.claveOperacion = :clave", CajaMovimiento.class)
                    .setParameter("clave", clave).setLockMode(LockModeType.PESSIMISTIC_READ).getResultStream().findFirst().orElse(null);
            if (previo != null) {
                if (previo.getMonto().compareTo(datos.monto()) != 0 || !descripcion.equals(previo.getDescripcion())
                        || !Objects.equals(previo.getUsuario().getIdUsuario(), usuario.getIdUsuario()))
                    throw new IllegalStateException("La operación ya fue utilizada para otro egreso.");
                return previo.getIdMovimiento();
            }
            if (sesion.getEstado() != CajaSesion.Estado.ABIERTA) throw new IllegalStateException("La caja se cerró. Volvé al menú y abrí una nueva operación.");
            if (!"activo".equalsIgnoreCase(Objects.toString(proveedor.getEstado(), "").strip()))
                throw new IllegalStateException("El proveedor está inactivo.");
            Usuario registrado = em.find(Usuario.class, usuario.getIdUsuario());
            if (registrado == null || !registrado.isActivo()) throw new IllegalStateException("El usuario está inactivo.");
            MetodoPago medio = em.createQuery("SELECT m FROM MetodoPago m WHERE m.activo = true AND m.afectaEfectivo = true AND LOWER(TRIM(m.nombre)) IN ('efectivo', 'pago efectivo') ORDER BY m.idMetodoPago", MetodoPago.class)
                    .setLockMode(LockModeType.PESSIMISTIC_READ).getResultList().stream()
                    .sorted(java.util.Comparator.comparingInt(m -> "efectivo".equalsIgnoreCase(m.getNombre().trim()) ? 0 : 1))
                    .findFirst().orElseThrow(() -> new IllegalStateException("No hay un medio de pago Efectivo habilitado."));
            BigDecimal disponible = efectivo(em, sesion, true);
            if (datos.monto().compareTo(disponible) > 0) throw new IllegalStateException("Efectivo insuficiente. Disponible: " + MoneyUtil.formatPesos(disponible));
            CajaMovimiento movimiento = new CajaMovimiento();
            Date ahora = new Date();
            movimiento.setCajaSesion(sesion);
            movimiento.setTipoMovimiento(CajaMovimiento.TipoMovimiento.DEBITO);
            movimiento.setMonto(datos.monto());
            movimiento.setFecha(ahora);
            movimiento.setFechaHora(ahora);
            movimiento.setUsuario(registrado);
            movimiento.setMetodoPago(medio);
            movimiento.setAfectaEfectivo(true);
            movimiento.setDescripcion(descripcion);
            movimiento.setClaveOperacion(clave);
            movimiento.setAnulado(false);
            movimiento.setEliminado(false);
            em.persist(movimiento);
            em.flush();
            nuevo[0] = true;
            return movimiento.getIdMovimiento();
        });
        if (nuevo[0]) veterinaria.util.AuditoriaLogger.evento("EGRESO_CAJA", "movimientoId=" + id + " monto=" + datos.monto(), usuario);
        return id;
    }

    private static CajaSesion sesionAbierta(EntityManager em, boolean bloquear) {
        var q = em.createQuery("SELECT s FROM CajaSesion s WHERE s.estado = :estado ORDER BY s.fechaApertura DESC", CajaSesion.class)
                .setParameter("estado", CajaSesion.Estado.ABIERTA).setMaxResults(1);
        if (bloquear) q.setLockMode(LockModeType.PESSIMISTIC_WRITE);
        return q.getResultStream().findFirst().orElseThrow(() -> new IllegalStateException("Abrí la caja antes de registrar un egreso."));
    }

    private static BigDecimal efectivo(EntityManager em, CajaSesion sesion, boolean bloquear) {
        var q = em.createQuery("SELECT m FROM CajaMovimiento m WHERE m.cajaSesion.idCajaSesion = :id AND m.eliminado = false AND m.afectaEfectivo = true", CajaMovimiento.class)
                .setParameter("id", sesion.getIdCajaSesion());
        if (bloquear) q.setLockMode(LockModeType.PESSIMISTIC_READ);
        BigDecimal saldo = sesion.getMontoInicial() == null ? BigDecimal.ZERO : sesion.getMontoInicial();
        for (CajaMovimiento m : q.getResultList()) {
            if (m.getTipoMovimiento() == CajaMovimiento.TipoMovimiento.CREDITO) saldo = saldo.add(m.getMonto());
            else if (m.getTipoMovimiento() == CajaMovimiento.TipoMovimiento.DEBITO) saldo = saldo.subtract(m.getMonto());
        }
        return saldo;
    }

    private static String nombre(Proveedor p) {
        String razon = Objects.toString(p.getRazonSocial(), "").strip();
        if (!razon.isBlank()) return razon;
        if (p.getPersona() != null) return (p.getPersona().getNombre() + " " + p.getPersona().getApellido()).strip();
        return "Proveedor " + p.getIdProveedor();
    }
}
