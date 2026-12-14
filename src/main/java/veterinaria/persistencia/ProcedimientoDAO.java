
package veterinaria.persistencia;

import java.util.List;
import javax.persistence.EntityManager;
import veterinaria.entidad.Procedimiento;

public class ProcedimientoDAO {
    public EntityManager getEntityManager() {
        return JPAUtil.getEntityManager();
    }

    public void crear(Procedimiento procedimiento) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            em.persist(procedimiento);em.flush();
            veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,"CREATE","Procedimiento",procedimiento.getIdProcedimiento(),"ProcedimientoDAO","Registro de procedimiento",null,resumenAuditoria(procedimiento));
            em.getTransaction().commit();
        } finally {if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }

    private static String resumenAuditoria(Procedimiento p) {
        return "Estado: "+p.getEstado()+" | Fecha: "+p.getFechaIngreso()+" "+p.getHora()+" | Profesional: "+p.getUsuarioAtiende()+" | Procedimiento: "+p.getProcedimiento()+" | Motivo: "+p.getMotivo();
    }

    public Procedimiento buscarPorId(Integer iProcedimiento) {
        EntityManager em = getEntityManager();
        Procedimiento procedimiento = em.find(Procedimiento.class, iProcedimiento);
        em.close();
        return procedimiento;
    }

    public List<Procedimiento> obtenerTodas() {
        EntityManager em = getEntityManager();
        List<Procedimiento> procedimiento = em.createQuery("SELECT p FROM Procedimiento p", Procedimiento.class).getResultList();
        em.close();
        return procedimiento;
    }

    public void actualizar(Procedimiento procedimiento) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Procedimiento anterior=em.find(Procedimiento.class,procedimiento.getIdProcedimiento(),javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(anterior==null)throw new IllegalArgumentException("No se encontró el procedimiento.");
            String antes=resumenAuditoria(anterior);
            Procedimiento guardado=em.merge(procedimiento);
            veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,"UPDATE","Procedimiento",guardado.getIdProcedimiento(),"ProcedimientoDAO","Actualización de procedimiento",antes,resumenAuditoria(guardado));
            em.getTransaction().commit();
        } finally {if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }

    /**
     * Compatibilidad temporal. Un procedimiento clínico no se elimina
     * físicamente porque debe conservar su trazabilidad histórica.
     */
    @Deprecated
    public void eliminar(Integer idProcedimiento) {
        // Intencionalmente sin borrado físico.
    }

    @Deprecated
    public boolean eliminar(Procedimiento procedimiento) {
        return false;
    }

    

    public List<Procedimiento> obtenerPorHospitalizacion(Integer idHospitalizacion) {
        EntityManager em = getEntityManager();
        List<Procedimiento> lista = em.createQuery(
                "SELECT p FROM Procedimiento p WHERE p.hospitalizacion.idHospitalizacion = :idHosp",
                Procedimiento.class)
                .setParameter("idHosp", idHospitalizacion)
                .getResultList();
        em.close();
        return lista;
    }

}