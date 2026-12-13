package veterinaria.servicio;

import java.time.LocalDate;
import javax.persistence.EntityManager;
import veterinaria.persistencia.JPAUtil;

/**
 * Indicadores de solo lectura para el inicio. No modifica registros.
 */
public class ResumenInicioService {

    public static final class Indicadores {
        public final long consultasHoy;
        public final long pacientesEnEspera;
        public final long pacientesAtendiendo;
        public final long atencionesFinalizadasHoy;
        public final long extraccionesHoy;
        public final long turnosPeluqueriaHoy;
        public final long productosStockCritico;

        public Indicadores(long consultasHoy, long pacientesEnEspera, long pacientesAtendiendo,
                long atencionesFinalizadasHoy, long turnosPeluqueriaHoy, long productosStockCritico) {
            this(consultasHoy, pacientesEnEspera, pacientesAtendiendo, atencionesFinalizadasHoy, turnosPeluqueriaHoy, productosStockCritico, 0);
        }

        public Indicadores(long consultasHoy, long pacientesEnEspera, long pacientesAtendiendo,
                long atencionesFinalizadasHoy, long turnosPeluqueriaHoy, long productosStockCritico, long extraccionesHoy) {
            this.extraccionesHoy = extraccionesHoy;
            this.consultasHoy = consultasHoy;
            this.pacientesEnEspera = pacientesEnEspera;
            this.pacientesAtendiendo = pacientesAtendiendo;
            this.atencionesFinalizadasHoy = atencionesFinalizadasHoy;
            this.turnosPeluqueriaHoy = turnosPeluqueriaHoy;
            this.productosStockCritico = productosStockCritico;
        }
    }

    public Indicadores obtener(LocalDate fecha) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            Object[] atenciones = (Object[]) em.createNativeQuery(
                    "SELECT COUNT(CASE WHEN fecha = :fecha AND (estado IS NULL OR estado <> 'CANCELADO') THEN 1 END), "
                    + "COUNT(CASE WHEN estado IN ('EN_ESPERA', 'EN ESPERA') THEN 1 END), "
                    + "COUNT(CASE WHEN estado = 'ATENDIENDO' THEN 1 END), "
                    + "COUNT(CASE WHEN fecha = :fecha AND estado = 'FINALIZADO' THEN 1 END) "
                    + "FROM (SELECT fecha, UPPER(TRIM(estado)) AS estado FROM visita) atenciones")
                    .setParameter("fecha", java.sql.Date.valueOf(fecha))
                    .getSingleResult();

            long turnos = ((Number) em.createNativeQuery(
                    "SELECT COUNT(*) FROM peluqueria WHERE fecha = :fecha "
                    + "AND (estado IS NULL OR UPPER(TRIM(estado)) NOT IN ('CANCELADO', 'ELIMINADO'))")
                    .setParameter("fecha", java.sql.Date.valueOf(fecha))
                    .getSingleResult()).longValue();

            long stockCritico = ((Number) em.createNativeQuery(
                    "SELECT COUNT(*) FROM producto WHERE UPPER(TRIM(estado)) = 'ACTIVO' "
                    + "AND stock_minimo > 0 AND stock <= stock_minimo")
                    .getSingleResult()).longValue();

            long extracciones = -1;
            var sesion = veterinaria.util.SesionUsuario.getInstancia();
            if (sesion != null && sesion.getUsuario() != null && sesion.puede("FormLaboratorio")) {
                boolean admin = sesion.getRol() != null && sesion.getRol().getNombreRol().toLowerCase(java.util.Locale.ROOT).contains("admin");
                String jpql = "SELECT COUNT(l) FROM Laboratorio l LEFT JOIN l.veterinario v WHERE l.fechaExtraccion = :dia AND l.estado IN ('Pendiente', 'Confirmado')";
                if (!admin) jpql += " AND (LOWER(l.usuarioGestion) = LOWER(:nombre) OR v.idUsuario = :id)";
                var consulta = em.createQuery(jpql, Long.class).setParameter("dia", fecha);
                if (!admin) consulta.setParameter("nombre", sesion.getNombreApellido()).setParameter("id", sesion.getUsuario().getIdUsuario());
                extracciones = consulta.getSingleResult();
            }
            return new Indicadores(((Number) atenciones[0]).longValue(), ((Number) atenciones[1]).longValue(),
                    ((Number) atenciones[2]).longValue(), ((Number) atenciones[3]).longValue(),
                    turnos, stockCritico, extracciones);
        } finally {
            em.close();
        }
    }
}
