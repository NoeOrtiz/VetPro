package veterinaria.persistencia;

import java.time.LocalDate;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import javax.persistence.TypedQuery;
import veterinaria.entidad.Laboratorio;
import veterinaria.util.AppLog;

public class LaboratorioDAO {
    public EntityManager getEntityManager() {
        return JPAUtil.getEntityManager();
    }

    public Laboratorio buscarPorSlotId(EntityManager em, Long idSlot) {
        if (em == null || idSlot == null) return null;
        try {
            return em.createQuery(
                    "SELECT l FROM Laboratorio l WHERE l.slot IS NOT NULL AND l.slot.idSlot = :id",
                    Laboratorio.class
            ).setParameter("id", idSlot)
             .setMaxResults(1)
             .getResultStream()
             .findFirst()
             .orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    public Laboratorio buscarPorSlotId(Long idSlot) {
        EntityManager em = getEntityManager();
        try {
            return buscarPorSlotId(em, idSlot);
        } finally {
            em.close();
        }
    }

    public boolean guardar(Laboratorio laboratorio) {
        EntityManager em = getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('LABORATORIO_MUTEX','1','Control transaccional interno de agenda') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
            var estado=veterinaria.util.enums.EstadoLaboratorio.fromEtiqueta(laboratorio.getEstado());
            if(estado!=veterinaria.util.enums.EstadoLaboratorio.COMPLETADO && estado!=veterinaria.util.enums.EstadoLaboratorio.CANCELADO)
                veterinaria.servicio.LaboratorioService.validarEstudioActivo(em,laboratorio.getMascota().getIdMascota(),laboratorio.getTipoAnalisis(),null);
            em.persist(laboratorio);
            transaction.commit();
            return true;
        } catch (Exception e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            AppLog.error(LaboratorioDAO.class, "Error al guardar laboratorio", e);
            return false;
        } finally {
            em.close();
        }
    }

    public boolean actualizar(Laboratorio laboratorio) {
        EntityManager em = getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('LABORATORIO_MUTEX','1','Control transaccional interno de agenda') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
            var estado=veterinaria.util.enums.EstadoLaboratorio.fromEtiqueta(laboratorio.getEstado());
            if(estado!=veterinaria.util.enums.EstadoLaboratorio.COMPLETADO && estado!=veterinaria.util.enums.EstadoLaboratorio.CANCELADO)
                veterinaria.servicio.LaboratorioService.validarEstudioActivo(em,laboratorio.getMascota().getIdMascota(),laboratorio.getTipoAnalisis(),laboratorio.getIdLaboratorio());
            em.merge(laboratorio);
            transaction.commit();
            return true;
        } catch (Exception e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            AppLog.error(LaboratorioDAO.class, "Error al actualizar laboratorio id=" + (laboratorio != null ? laboratorio.getIdLaboratorio() : null), e);
            return false;
        } finally {
            em.close();
        }
    }

    /**
     * Los registros clínicos de laboratorio forman parte de la historia del
     * paciente y no se eliminan físicamente. La anulación/corrección se
     * modelará explícitamente en la migración de estados del módulo.
     */
    @Deprecated
    public boolean eliminar(Laboratorio laboratorio) {
        return false;
    }

    public Laboratorio buscarPorId(Integer idLaboratorio) {
        EntityManager em = getEntityManager();
        try {
            if (idLaboratorio == null) return null;

            List<Laboratorio> res = em.createQuery(
                    "SELECT l FROM Laboratorio l "
                    + " JOIN FETCH l.cliente c "
                    + " JOIN FETCH c.persona cp "
                    + " JOIN FETCH l.mascota m "
                    + " LEFT JOIN FETCH m.cliente mc "
                    + " LEFT JOIN FETCH mc.persona mcp "
                    + " LEFT JOIN FETCH l.slot s "
                    + " LEFT JOIN FETCH s.veterinario sv "
                    + " LEFT JOIN FETCH sv.persona svp "
                    + " LEFT JOIN FETCH l.veterinario v "
                    + " LEFT JOIN FETCH v.persona vp "
                    + " WHERE l.idLaboratorio = :id",
                    Laboratorio.class
            ).setParameter("id", idLaboratorio).getResultList();

            return res.isEmpty() ? null : res.get(0);
        } catch (Exception e) {
            try {
                return em.find(Laboratorio.class, idLaboratorio);
            } catch (Exception ignore) {
                return null;
            }
        } finally {
            em.close();
        }
    }

    public List<Laboratorio> obtenerTodos() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery("SELECT l FROM Laboratorio l", Laboratorio.class).getResultList();
        } finally {
            em.close();
        }
    }

    public List<Laboratorio> obtenerPorUsuarioGestion(String usuarioGestion) {
        EntityManager em = getEntityManager();
        try {
            if (usuarioGestion == null || usuarioGestion.trim().isEmpty()) {
                return java.util.Collections.emptyList();
            }
            return em.createQuery(
                    "SELECT l FROM Laboratorio l WHERE l.usuarioGestion = :ug ORDER BY l.idLaboratorio DESC",
                    Laboratorio.class
            ).setParameter("ug", usuarioGestion).getResultList();
        } finally {
            em.close();
        }
    }

    public List<Laboratorio> obtenerVisibles(String nombre, Integer idUsuario) {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery("SELECT l FROM Laboratorio l LEFT JOIN l.veterinario v "
                    + "WHERE LOWER(l.usuarioGestion) = LOWER(:nombre) OR v.idUsuario = :id ORDER BY l.idLaboratorio DESC", Laboratorio.class)
                    .setParameter("nombre", nombre).setParameter("id", idUsuario).getResultList();
        } finally { em.close(); }
    }

    public long contarPorFechaExtraccion(LocalDate fecha) {
        EntityManager em = getEntityManager();
        try {
            if (fecha == null) return 0L;
            Long c = em.createQuery(
                    "SELECT COUNT(l) FROM Laboratorio l WHERE l.fechaExtraccion = :fecha",
                    Long.class
            ).setParameter("fecha", fecha).getSingleResult();
            return c != null ? c : 0L;
        } catch (Exception e) {
            return 0L;
        } finally {
            em.close();
        }
    }
}
