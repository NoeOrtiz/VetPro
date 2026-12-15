package veterinaria.servicio;

import java.math.BigDecimal;
import java.util.Date;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.CajaSesion;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Usuario;

public class CajaSesionService {

    private final TxRunner tx = new TxRunner();
    private final AuditoriaService auditoria = new AuditoriaService();

    public CajaSesion obtenerSesionAbierta() {
        return tx.runInTx(em -> em.createQuery(
                "SELECT s FROM CajaSesion s WHERE s.estado = :estado ORDER BY s.fechaApertura DESC",
                CajaSesion.class)
                .setParameter("estado", CajaSesion.Estado.ABIERTA)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null));
    }

    public CajaSesion abrir(BigDecimal montoInicial, Usuario usuario) {
        if (montoInicial == null || montoInicial.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El efectivo inicial no puede ser negativo.");
        }
        if (usuario == null || usuario.getIdUsuario() == null) {
            throw new IllegalArgumentException("Debe indicar el usuario que abre la caja.");
        }

        CajaSesion sesionAbierta = tx.runInTx(em -> {
            // El rol administrativo preexistente actúa como punto común de bloqueo
            // para aperturas, incluso cuando aún no hay sesiones de caja.
            var coordinacion = em.createQuery("SELECT r FROM Rol r WHERE LOWER(r.nombreRol) = :rol ORDER BY r.idRol",
                    veterinaria.entidad.Rol.class).setParameter("rol","administrador")
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE).setMaxResults(1).getResultList();
            if(coordinacion.isEmpty()) throw new IllegalStateException("No se encontró el rol Administrador para coordinar la apertura.");
            var abiertas = em.createQuery(
                    "SELECT s FROM CajaSesion s WHERE s.estado = :estado", CajaSesion.class)
                    .setParameter("estado", CajaSesion.Estado.ABIERTA)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE).setMaxResults(1).getResultList();
            if (!abiertas.isEmpty()) {
                throw new IllegalStateException("Ya existe una sesión de caja abierta.");
            }

            Usuario managed = em.find(Usuario.class, usuario.getIdUsuario());
            if (managed == null || !managed.isActivo()) {
                throw new IllegalStateException("El usuario de apertura no existe o esta inactivo.");
            }
            exigirAdministrador(managed);

            CajaSesion sesion = new CajaSesion();
            sesion.setFechaApertura(new Date());
            sesion.setMontoInicial(montoInicial);
            sesion.setEstado(CajaSesion.Estado.ABIERTA);
            sesion.setUsuarioApertura(managed);
            em.persist(sesion);
            em.flush();
            AuditoriaService.registrarOperacion(em,managed,"APERTURA_CAJA","CajaSesion",
                    sesion.getIdCajaSesion(),"CAJA","Apertura de caja. Efectivo inicial: "+montoInicial,null,null);
            return sesion;
        });
        return sesionAbierta;
    }

    /** Apertura y cierre reservados al rol Administrador, también fuera de la interfaz. */
    private static void exigirAdministrador(Usuario usuario) {
        if (usuario.getRol() == null || usuario.getRol().getNombreRol() == null
                || !"Administrador".equalsIgnoreCase(usuario.getRol().getNombreRol().trim())) {
            throw new SecurityException("Solo el administrador puede abrir o cerrar la caja.");
        }
    }

    /** Lectura actual bajo bloqueo hasta finalizar la operación. Compatible con MariaDB. */
    public static CajaSesion bloquearAbierta(EntityManager em, String mensaje) {
        var sesiones=em.createQuery("SELECT s FROM CajaSesion s WHERE s.estado = :estado ORDER BY s.fechaApertura DESC",CajaSesion.class)
                .setParameter("estado",CajaSesion.Estado.ABIERTA)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE).setMaxResults(1).getResultList();
        if(sesiones.isEmpty())throw new IllegalStateException(mensaje);
        CajaSesion sesion=sesiones.get(0);
        em.refresh(sesion,LockModeType.PESSIMISTIC_WRITE);
        if(sesion.getEstado()!=CajaSesion.Estado.ABIERTA)throw new IllegalStateException("La caja se cerró antes de confirmar la operación.");
        return sesion;
    }

    public BigDecimal calcularEfectivoEsperado(Long idSesion) {
        return tx.runInTx(em -> calcularEfectivoEsperado(em, idSesion));
    }

    public CajaSesion cerrar(Long idSesion, BigDecimal efectivoContado, String motivoDiferencia, Usuario usuario) {
        if (efectivoContado == null || efectivoContado.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El efectivo contado no puede ser negativo.");
        }
        if (usuario == null || usuario.getIdUsuario() == null) {
            throw new IllegalArgumentException("Debe indicar el usuario que cierra la caja.");
        }

        CajaSesion sesionCerrada = tx.runInTx(em -> {
            CajaSesion sesion = em.find(CajaSesion.class, idSesion, LockModeType.PESSIMISTIC_WRITE);
            if (sesion == null || sesion.getEstado() != CajaSesion.Estado.ABIERTA) {
                throw new IllegalStateException("La sesión de caja no está abierta.");
            }

            BigDecimal esperado = EgresoCajaService.efectivo(em, sesion, true);
            BigDecimal diferencia = efectivoContado.subtract(esperado);
            String motivo = motivoDiferencia == null ? "" : motivoDiferencia.trim();
            if (diferencia.compareTo(BigDecimal.ZERO) != 0 && motivo.isEmpty()) {
                throw new IllegalStateException("Debe indicar el motivo del sobrante o faltante de caja.");
            }

            Usuario managed = em.find(Usuario.class, usuario.getIdUsuario());
            if (managed == null || !managed.isActivo()) {
                throw new IllegalStateException("El usuario de cierre no existe o esta inactivo.");
            }
            exigirAdministrador(managed);

            sesion.setEfectivoEsperado(esperado);
            sesion.setEfectivoContado(efectivoContado);
            sesion.setDiferencia(diferencia);
            sesion.setMotivoDiferencia(diferencia.signum() == 0 ? null : motivo);
            sesion.setFechaCierre(new Date());
            sesion.setUsuarioCierre(managed);
            sesion.setEstado(CajaSesion.Estado.CERRADA);
            em.merge(sesion);
            AuditoriaService.registrarOperacion(em,managed,"CIERRE_CAJA","CajaSesion",sesion.getIdCajaSesion(),
                    "CAJA","Cierre de caja. Esperado: "+esperado+", contado: "+efectivoContado+", diferencia: "+diferencia,
                    null,motivo);
            return sesion;
        });
        return sesionCerrada;
    }

    /**
     * Devuelve las sesiones cuya apertura o cierre cae dentro del rango indicado.
     * Se usa para el informe de Caja: apertura/cierre son eventos de sesión y no
     * movimientos contables artificiales.
     */
    public java.util.List<CajaSesion> listarSesiones(Date desde, Date hasta) {
        return tx.runInTx(em -> {
            Date inicio = inicioDia(desde);
            Date fin = finDia(hasta);
            String jpql = "SELECT DISTINCT s FROM CajaSesion s "
                    + "LEFT JOIN FETCH s.usuarioApertura ua "
                    + "LEFT JOIN FETCH ua.persona "
                    + "LEFT JOIN FETCH s.usuarioCierre uc "
                    + "LEFT JOIN FETCH uc.persona "
                    + "WHERE 1=1 ";
            if (inicio != null) {
                jpql += "AND (s.fechaApertura >= :inicio OR s.fechaCierre >= :inicio) ";
            }
            if (fin != null) {
                jpql += "AND (s.fechaApertura <= :fin OR s.fechaCierre <= :fin) ";
            }
            jpql += "ORDER BY s.fechaApertura DESC";
            javax.persistence.TypedQuery<CajaSesion> q = em.createQuery(jpql, CajaSesion.class);
            if (inicio != null) q.setParameter("inicio", inicio);
            if (fin != null) q.setParameter("fin", fin);
            return q.getResultList();
        });
    }

    private Date inicioDia(Date d) {
        if (d == null) return null;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTime(d);
        c.set(java.util.Calendar.HOUR_OF_DAY, 0);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTime();
    }

    private Date finDia(Date d) {
        if (d == null) return null;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTime(d);
        c.set(java.util.Calendar.HOUR_OF_DAY, 23);
        c.set(java.util.Calendar.MINUTE, 59);
        c.set(java.util.Calendar.SECOND, 59);
        c.set(java.util.Calendar.MILLISECOND, 999);
        return c.getTime();
    }

    private BigDecimal calcularEfectivoEsperado(EntityManager em, Long idSesion) {
        CajaSesion sesion = em.find(CajaSesion.class, idSesion);
        if (sesion == null) {
            throw new IllegalStateException("La sesión de caja no existe.");
        }

        BigDecimal inicial = sesion.getMontoInicial() == null ? BigDecimal.ZERO : sesion.getMontoInicial();
        BigDecimal ingresos = sumarEfectivo(em, idSesion, CajaMovimiento.TipoMovimiento.CREDITO);
        BigDecimal egresos = sumarEfectivo(em, idSesion, CajaMovimiento.TipoMovimiento.DEBITO);
        return inicial.add(ingresos).subtract(egresos);
    }

    private BigDecimal sumarEfectivo(EntityManager em, Long idSesion, CajaMovimiento.TipoMovimiento tipo) {
        BigDecimal total = em.createQuery(
                "SELECT COALESCE(SUM(m.monto), 0) FROM CajaMovimiento m "
                + "WHERE m.cajaSesion.idCajaSesion = :idSesion "
                + "AND m.tipoMovimiento = :tipo "
                + "AND m.eliminado = false "
                + "AND m.afectaEfectivo = true",
                BigDecimal.class)
                .setParameter("idSesion", idSesion)
                .setParameter("tipo", tipo)
                .getSingleResult();
        return total == null ? BigDecimal.ZERO : total;
    }
}
