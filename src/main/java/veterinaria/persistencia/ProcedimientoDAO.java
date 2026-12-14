
package veterinaria.persistencia;

import java.util.List;
import javax.persistence.EntityManager;
import veterinaria.entidad.Procedimiento;
import veterinaria.entidad.HistoriaEvento;
import veterinaria.util.enums.EstadoProcedimiento;
import veterinaria.util.SesionUsuario;
import java.time.LocalDateTime;
import java.util.Objects;

public class ProcedimientoDAO {
    public EntityManager getEntityManager() {
        return JPAUtil.getEntityManager();
    }

    public void crear(Procedimiento procedimiento) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            bloquearAgenda(em);
            validar(em,procedimiento,null);
            em.persist(procedimiento);em.flush();
            sincronizarHistoria(em,procedimiento);
            veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,"CREATE","Procedimiento",procedimiento.getIdProcedimiento(),"ProcedimientoDAO","Registro de procedimiento",null,resumenAuditoria(procedimiento));
            em.getTransaction().commit();
        } finally {if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }

    private static String resumenAuditoria(Procedimiento p) {
        return "Estado: "+p.getEstado()+" | Fecha: "+p.getFechaIngreso()+" "+p.getHora()+" | Profesional: "+p.getUsuarioAtiende()+" | Procedimiento: "+p.getProcedimiento()+" | Motivo: "+p.getMotivo()+" | Observaciones: "+p.getObservaciones()+" | Hospitalización: "+(p.getHospitalizacion()==null?"Ambulatorio":p.getHospitalizacion().getIdHospitalizacion());
    }

    public Procedimiento buscarPorId(Integer iProcedimiento) {
        EntityManager em = getEntityManager();
        Procedimiento procedimiento = em.createQuery("SELECT p FROM Procedimiento p LEFT JOIN FETCH p.hospitalizacion WHERE p.idProcedimiento=:id",Procedimiento.class).setParameter("id",iProcedimiento).getResultStream().findFirst().orElse(null);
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
            bloquearAgenda(em);
            Procedimiento anterior=em.find(Procedimiento.class,procedimiento.getIdProcedimiento(),javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(anterior==null)throw new IllegalArgumentException("No se encontró el procedimiento.");
            validar(em,procedimiento,anterior);
            String antes=resumenAuditoria(anterior);
            Procedimiento guardado=em.merge(procedimiento);
            sincronizarHistoria(em,guardado);
            veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,EstadoProcedimiento.CANCELADO==EstadoProcedimiento.fromEtiqueta(guardado.getEstado())?"CANCELAR":"UPDATE","Procedimiento",guardado.getIdProcedimiento(),"ProcedimientoDAO","Actualización de procedimiento",antes,resumenAuditoria(guardado));
            em.getTransaction().commit();
        } finally {if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }

    private void bloquearAgenda(EntityManager em) {
        em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('HOSPITALIZACION_MUTEX','1','Control transaccional de ingresos') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
    }

    private void validar(EntityManager em,Procedimiento p,Procedimiento anterior) {
        var sesion=SesionUsuario.getInstancia();
        String accion=anterior==null?"GUARDAR":"EDITAR";
        if(!sesion.puede("FormProcedimientos") || !sesion.puede("FormProcedimientos."+accion))
            throw new SecurityException("No tiene permiso para guardar procedimientos.");
        EstadoProcedimiento estado=EstadoProcedimiento.fromEtiqueta(p.getEstado());
        EstadoProcedimiento previo=anterior==null?null:EstadoProcedimiento.fromEtiqueta(anterior.getEstado());
        if(estado==null || estado==EstadoProcedimiento.SELECCIONAR_ESTADO || p.getMascota()==null || p.getFechaIngreso()==null || p.getHora()==null)
            throw new IllegalArgumentException("Complete los datos del procedimiento.");
        if(previo==EstadoProcedimiento.DADO_DE_ALTA || previo==EstadoProcedimiento.CANCELADO)
            throw new IllegalArgumentException("No se puede modificar un procedimiento finalizado.");
        if(estado!=EstadoProcedimiento.PENDIENTE && !sesion.puedeOperacionClinica("FormProcedimientos."+accion))
            throw new SecurityException("Esta operación requiere autorización clínica.");
        if(estado==EstadoProcedimiento.CANCELADO && (p.getObservaciones()==null || p.getObservaciones().isBlank()
                || p.getObservaciones().toLowerCase(java.util.Locale.ROOT).startsWith("seleccionar") || p.getObservaciones().length()>250))
            throw new IllegalArgumentException("Ingrese un motivo de cancelación válido (hasta 250 caracteres).");
        if(anterior!=null && anterior.getHospitalizacion()!=null && (p.getHospitalizacion()==null
                || !Objects.equals(anterior.getHospitalizacion().getIdHospitalizacion(),p.getHospitalizacion().getIdHospitalizacion())))
            throw new IllegalArgumentException("No se puede reemplazar el vínculo histórico con Hospitalización.");
        if(p.getHospitalizacion()!=null) {
            var h=em.find(veterinaria.entidad.Hospitalizacion.class,p.getHospitalizacion().getIdHospitalizacion());
            if(h==null || !Objects.equals(h.getMascota().getIdMascota(),p.getMascota().getIdMascota()))
                throw new IllegalArgumentException("La hospitalización no corresponde al paciente.");
            if((anterior==null || anterior.getHospitalizacion()==null) && !"Internado".equalsIgnoreCase(h.getEstado()))
                throw new IllegalArgumentException("La hospitalización debe estar activa para vincularla.");
        }
        if(!"Castración".equalsIgnoreCase(p.getProcedimiento())) return;
        if(anterior==null && estado!=EstadoProcedimiento.PENDIENTE && estado!=EstadoProcedimiento.EN_PREPARACION)
            throw new IllegalArgumentException("Una nueva cirugía debe comenzar como Pendiente o En preparación.");
        if(anterior!=null && estado!=previo) {
            boolean paso=estado==EstadoProcedimiento.CANCELADO ||
                    (previo==EstadoProcedimiento.PENDIENTE && estado==EstadoProcedimiento.EN_PREPARACION) ||
                    (previo==EstadoProcedimiento.EN_PREPARACION && estado==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO) ||
                    (previo==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO && estado==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA) ||
                    (previo==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA && estado==EstadoProcedimiento.DADO_DE_ALTA);
            if(!paso) throw new IllegalArgumentException("Avance las etapas en orden: Pendiente, En preparación, En cirugía, En recuperación y Alta.");
        }
        if(estado==EstadoProcedimiento.PENDIENTE && LocalDateTime.of(p.getFechaIngreso(),p.getHora()).isBefore(LocalDateTime.now().withSecond(0).withNano(0)))
            throw new IllegalArgumentException("No se puede programar una cirugía para una fecha u hora pasada.");
        if(estado!=EstadoProcedimiento.PENDIENTE && estado!=EstadoProcedimiento.CANCELADO && LocalDateTime.of(p.getFechaIngreso(),p.getHora()).isAfter(LocalDateTime.now()))
            throw new IllegalArgumentException("Todavía no se alcanzó el horario programado.");
        if(estado==EstadoProcedimiento.CANCELADO || estado==EstadoProcedimiento.DADO_DE_ALTA) return;
        var otros=em.createQuery("SELECT p FROM Procedimiento p WHERE LOWER(p.procedimiento)='castración' AND LOWER(TRIM(p.estado)) NOT IN ('dado de alta','cancelado','procedimiento cancelado')",Procedimiento.class).getResultList();
        for(Procedimiento otro:otros) {
            if(Objects.equals(otro.getIdProcedimiento(),p.getIdProcedimiento())) continue;
            if(Objects.equals(otro.getMascota().getIdMascota(),p.getMascota().getIdMascota()))
                throw new IllegalArgumentException("El paciente ya tiene una castración pendiente o en curso (N.º "+otro.getIdProcedimiento()+").");
            boolean mismoHorario=Objects.equals(otro.getFechaIngreso(),p.getFechaIngreso()) && otro.getHora()!=null && otro.getHora().withSecond(0).withNano(0).equals(p.getHora().withSecond(0).withNano(0));
            boolean mismoProfesional=Objects.equals(otro.getUsuarioAtiende(),p.getUsuarioAtiende()) || (p.getAnestesiologo()!=null && Objects.equals(otro.getAnestesiologo(),p.getAnestesiologo()));
            if(mismoHorario && mismoProfesional) throw new IllegalArgumentException("El cirujano o anestesiólogo ya tiene una cirugía en ese horario.");
            if(estado==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO && EstadoProcedimiento.fromEtiqueta(otro.getEstado())==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO && mismoProfesional)
                throw new IllegalArgumentException("El profesional ya está interviniendo en otra cirugía.");
        }
    }

    private void sincronizarHistoria(EntityManager em,Procedimiento p) {
        EstadoProcedimiento estado=EstadoProcedimiento.fromEtiqueta(p.getEstado());
        var eventos=em.createQuery("SELECT h FROM HistoriaEvento h WHERE h.refTabla='procedimiento' AND h.refId=:id",HistoriaEvento.class)
                .setParameter("id",p.getIdProcedimiento()).setMaxResults(1).getResultList();
        if(eventos.isEmpty() && (estado==EstadoProcedimiento.PENDIENTE || estado==EstadoProcedimiento.CANCELADO)) return;
        String resumen=p.getProcedimiento()+(p.getMotivo()==null?"":" - "+p.getMotivo());
        String obs="Estado: "+p.getEstado()+(p.getAnestesiologo()==null?"":" | Anestesiólogo: "+p.getAnestesiologo())+(p.getObservaciones()==null?"":" | Observaciones: "+p.getObservaciones());
        if(eventos.isEmpty()) em.persist(new HistoriaEvento(p.getMascota(),LocalDateTime.of(p.getFechaIngreso(),p.getHora()),"PROCEDIMIENTO",p.getUsuarioAtiende(),resumen,obs,"procedimiento",p.getIdProcedimiento()));
        else { HistoriaEvento h=eventos.get(0); h.setProfesional(p.getUsuarioAtiende()); h.setResumen(resumen); h.setObservaciones(obs); }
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