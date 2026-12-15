package veterinaria.servicio;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.entidad.Mascota;
import veterinaria.util.SesionUsuario;
import veterinaria.entidad.AgendaSlot;
import veterinaria.entidad.HistoriaEvento;
import veterinaria.entidad.Hospitalizacion;
import veterinaria.entidad.Procedimiento;
import veterinaria.entidad.Usuario;
import veterinaria.persistencia.AgendaSlotDAO;
import veterinaria.persistencia.HospitalizacionDAO;
import veterinaria.persistencia.JPAUtil;
import veterinaria.util.Constantes;
import veterinaria.util.enums.EstadoHospitalizacion;
import veterinaria.util.enums.EstadoProcedimiento;

public class HospitalizacionService {

    private final AgendaSlotDAO slotDAO = new AgendaSlotDAO();
    private final HospitalizacionDAO hospitalizacionDAO = new HospitalizacionDAO();

    private static String resumenAuditoria(Hospitalizacion h) {
        return "Estado: "+h.getEstado()+" | Ingreso: "+h.getFechaIngreso()+" "+h.getHora()
                +" | Alta: "+h.getFechaAlta()+" | Profesional ID: "+(h.getVeterinario()==null?"Sin asignar":h.getVeterinario().getIdUsuario())
                +" | Veterinario previsto ID: "+idUsuario(h.getVeterinarioPrevisto())
                +" | Veterinario ingreso ID: "+idUsuario(h.getVeterinarioIngreso())
                +" | Veterinario alta ID: "+idUsuario(h.getVeterinarioAlta())
                +" | Usuario ingreso ID: "+idUsuario(h.getUsuarioIngreso())
                +" | Usuario alta ID: "+idUsuario(h.getUsuarioAlta())
                +" | Modalidad: "+h.getModalidad()+" | Motivo: "+h.getMotivo()
                +(h.getFechaCancelacion()==null?"":" | Cancelación: "+h.getFechaCancelacion()
                +" | Usuario cancelación ID: "+(h.getUsuarioCancelacion()==null?"":h.getUsuarioCancelacion().getIdUsuario())
                +" | Motivo cancelación: "+h.getMotivoCancelacion());
    }
    private static String idUsuario(Usuario u) {
        return u==null?"Sin registrar":String.valueOf(u.getIdUsuario());
    }
    private static void auditar(EntityManager em,String accion,Hospitalizacion h,String antes) {
        em.flush();
        AuditoriaService.registrarEnTransaccion(em,accion,"Hospitalizacion",h.getIdHospitalizacion(),"HospitalizacionService",
                "Operación de hospitalización",antes,resumenAuditoria(h));
    }

    private boolean permiso(String accion) {
        var s=SesionUsuario.getInstancia();
        return s!=null && s.getUsuario()!=null && s.puede("FormHospitalizaciones") && s.puede("FormHospitalizaciones."+accion);
    }
    public boolean esVeterinario() {
        var s=SesionUsuario.getInstancia();
        return s!=null && s.esProfesionalVeterinario();
    }
    public boolean puedeRegistrarIngreso() {
        var s=SesionUsuario.getInstancia();
        return permiso("GUARDAR") && s!=null && s.puedeOperacionClinica("FormHospitalizaciones.GUARDAR");
    }
    public boolean puedeRegistrarAlta() {
        return puedeRegistrarIngreso();
    }
    private Usuario profesionalIngreso(EntityManager em, Usuario previsto) {
        Integer id=esVeterinario()?SesionUsuario.getInstancia().getUsuario().getIdUsuario():previsto==null?null:previsto.getIdUsuario();
        Usuario u=id==null?null:em.find(Usuario.class,id);
        return u!=null && u.isActivo() && u.isProfesionalVeterinario()?u:null;
    }
    private void bloquear(EntityManager em) {
        em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('HOSPITALIZACION_MUTEX','1','Control transaccional de ingresos') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
    }
    private String config(EntityManager em,String clave,String defecto) {
        var l=em.createQuery("SELECT c.valor FROM Configuracion c WHERE c.clave=:clave",String.class).setParameter("clave",clave).getResultList();
        return l.isEmpty()?defecto:l.get(0);
    }
    private boolean modalidadPermitida(EntityManager em,Hospitalizacion h) {
        return h.esObservacion() || ("Internación".equals(h.getModalidad()) && "1".equals(config(em,"HOSPITALIZACION_PERMITIR_INTERNACION","0")));
    }
    public static final class IngresoNoPermitidoException extends IllegalStateException {
        public IngresoNoPermitidoException(String mensaje) { super(mensaje); }
    }

    private void validarCapacidadDisponible(EntityManager em,Hospitalizacion h) {
        if(!h.esObservacion()) return;
        int cap=Math.max(1,Math.min(50,Integer.parseInt(config(em,"HOSPITALIZACION_CAPACIDAD_OBSERVACION","1"))));
        long ocupadas=em.createQuery("SELECT COUNT(h) FROM Hospitalizacion h WHERE LOWER(h.estado)='internado' AND h.modalidad IN :tipos",Long.class)
                .setParameter("tipos",Hospitalizacion.MODALIDADES_OBSERVACION).getSingleResult();
        if(ocupadas>=cap) throw new IngresoNoPermitidoException(
                "No hay plazas disponibles para observación.\n"
                +"Ocupadas: "+ocupadas+" | Capacidad configurada: "+cap+".\n"
                +"Verifique los pacientes en observación y la capacidad real habilitada de la clínica.");
    }
    private void validarMotivoClinicoNuevo(Hospitalizacion h) {
        String motivo = java.text.Normalizer.normalize(h.getMotivo(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
        if(motivo.contains("castracion") || motivo.contains("cirug") || motivo.contains("ciruji") || motivo.contains("quirurg"))
            throw new IngresoNoPermitidoException("La programación y recuperación quirúrgica habitual se registran en Procedimientos. Use Hospitalización solo para observación clínica adicional.");
    }
    private boolean pacienteValido(Hospitalizacion h) {
        return h!=null && h.getMascota()!=null && h.getCliente()!=null && h.getMascota().getIdMascota()!=null
            && h.getMotivo()!=null && !h.getMotivo().isBlank() && !h.getMotivo().toLowerCase().startsWith("seleccion");
    }
    public static final class HospitalizacionActivaException extends IllegalStateException {
        public HospitalizacionActivaException(String mensaje) { super(mensaje); }
    }

    /** Debe ejecutarse después de adquirir el mutex transaccional. */
    public static void validarSinOtraActiva(EntityManager em, Integer idMascota, Integer idExcluir) {
        veterinaria.servicio.ValidacionPaciente.noFallecido(em, idMascota);
        var activas = em.createQuery(
                "SELECT h FROM Hospitalizacion h WHERE h.mascota.idMascota = :idMascota "
                + "AND LOWER(TRIM(COALESCE(h.estado, ''))) IN ('pendiente', 'internado', 'en observación') "
                + "AND (:idExcluir IS NULL OR h.idHospitalizacion <> :idExcluir) "
                + "ORDER BY h.fechaIngreso, h.hora, h.idHospitalizacion", Hospitalizacion.class)
                .setParameter("idMascota", idMascota)
                .setParameter("idExcluir", idExcluir)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE).setMaxResults(1).getResultList();
        if (!activas.isEmpty()) {
            Hospitalizacion existente = activas.get(0);
            String fecha = existente.getFechaIngreso()==null?"Sin fecha":existente.getFechaIngreso().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            String hora = existente.getHora()==null?"":existente.getHora().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
            throw new HospitalizacionActivaException("La mascota "+existente.getMascota().getNombre()
                    +" ya posee una hospitalización activa (N.º "+existente.getIdHospitalizacion()+").\n"
                    +"Ingreso: "+fecha+" "+hora+" | Estado: "+existente.estadoVisible()+"\n"
                    +"Utilice el registro existente o cancele el ingreso pendiente antes de generar otro.");
        }
    }

    public boolean puedeCancelarIngreso() {
        var s = SesionUsuario.getInstancia();
        return permiso("ELIMINAR") && s != null && s.puedeOperacionClinica("FormHospitalizaciones.ELIMINAR");
    }

    /** Derivación clínica atómica. No modifica el estado quirúrgico ni crea otra cirugía. */
    public Integer derivarDesdeProcedimiento(Integer id,Integer idProfesional,String motivo){
        var sesion=SesionUsuario.getInstancia();
        if(!puedeRegistrarIngreso() || !sesion.puede("FormProcedimientos") || !sesion.puedeOperacionClinica("FormProcedimientos.EDITAR"))
            throw new SecurityException("No tiene permiso para derivar pacientes.");
        String detalle=java.util.Objects.toString(motivo,"").strip();
        if(detalle.isEmpty()||detalle.length()>240)throw new IllegalArgumentException("Ingrese un motivo clínico (hasta 240 caracteres).");
        var em=JPAUtil.getEntityManager();
        try{
            em.getTransaction().begin();bloquear(em);
            var p=em.find(Procedimiento.class,id,LockModeType.PESSIMISTIC_WRITE);
            if(p==null)throw new IllegalArgumentException("No se encontró el procedimiento.");
            var estado=EstadoProcedimiento.fromEtiqueta(p.getEstado());
            if(estado!=EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA && (p.esQuirurgico()||estado!=EstadoProcedimiento.EN_PREPARACION))
                throw new IllegalArgumentException("La derivación no corresponde a la etapa actual.");
            if(p.getHospitalizacion()!=null)throw new IllegalArgumentException("Ya tiene Hospitalización N.º "+p.getHospitalizacion().getIdHospitalizacion()+" vinculada.");
            var m=em.find(Mascota.class,p.getMascota().getIdMascota(),LockModeType.PESSIMISTIC_WRITE);
            if(m==null||!m.isActivo()||m.getCliente()==null)throw new IllegalArgumentException("El paciente no está disponible.");
            var actor=em.find(Usuario.class,sesion.getUsuario().getIdUsuario());
            var elegido=idProfesional==null?null:em.find(Usuario.class,idProfesional);
            var profesional=profesionalIngreso(em,elegido);
            if(actor==null||!actor.isActivo()||profesional==null)throw new IllegalArgumentException("Identifique al veterinario responsable.");
            validarSinOtraActiva(em,m.getIdMascota(),null);
            Hospitalizacion h=new Hospitalizacion();
            h.setMascota(m);h.setCliente(m.getCliente());h.setModalidad("Observación");h.setMotivo("Observación clínica adicional");
            h.setDiagnostico(detalle);h.setEstado(EstadoHospitalizacion.INTERNADO.getEtiqueta());
            h.setFechaIngreso(java.time.LocalDate.now());h.setHora(java.time.LocalTime.now().truncatedTo(java.time.temporal.ChronoUnit.MINUTES));
            h.setVeterinario(profesional);h.setUsuarioGestion(actor);h.setUsuarioIngreso(actor);
            validarCapacidadDisponible(em,h);
            em.persist(h);em.flush();p.setHospitalizacion(h);
            auditar(em,"INGRESO_DERIVACION",h,null);
            AuditoriaService.registrarEnTransaccion(em,"DERIVAR","Procedimiento",id,"HospitalizacionService","Derivación a observación","Ambulatorio","Hospitalización N.º "+h.getIdHospitalizacion()+" | "+detalle);
            var eventos=em.createQuery("SELECT e FROM HistoriaEvento e WHERE e.refTabla='procedimiento' AND e.refId=:id",HistoriaEvento.class).setParameter("id",id).getResultList();
            for(var e:eventos)e.setObservaciones(java.util.Objects.toString(e.getObservaciones(),"")+"\nDerivación a Hospitalización N.º "+h.getIdHospitalizacion()+" | "+detalle);
            em.getTransaction().commit();return h.getIdHospitalizacion();
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }

    public boolean registrarIngresoUrgencia(Hospitalizacion h) {
        if(!puedeRegistrarIngreso() || !pacienteValido(h) || h.getDiagnostico()==null || h.getDiagnostico().isBlank()) return false;
        EntityManager em=JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin(); bloquear(em);
            Mascota m=em.find(Mascota.class,h.getMascota().getIdMascota(),LockModeType.PESSIMISTIC_WRITE);
            if(m==null || m.getCliente()==null || !java.util.Objects.equals(m.getCliente().getIdCliente(),h.getCliente().getIdCliente()) ) return false;
            validarMotivoClinicoNuevo(h);
            validarSinOtraActiva(em,m.getIdMascota(),null);
            if(!modalidadPermitida(em,h)) throw new IngresoNoPermitidoException("La modalidad de atención no está habilitada en la configuración de la clínica.");
            validarCapacidadDisponible(em,h);
            var actor=em.getReference(Usuario.class,SesionUsuario.getInstancia().getUsuario().getIdUsuario());
            Usuario profesional=profesionalIngreso(em,h.getVeterinario());
            if(profesional==null)return false;
            h.setMascota(m);h.setCliente(m.getCliente());h.setUsuarioGestion(actor);h.setUsuarioIngreso(actor);h.setVeterinario(profesional);
            h.setFechaIngreso(java.time.LocalDate.now());h.setHora(java.time.LocalTime.now().truncatedTo(java.time.temporal.ChronoUnit.MINUTES));
            h.setEstado(EstadoHospitalizacion.INTERNADO.getEtiqueta());h.setSlot(null);
            em.persist(h);auditar(em,"INGRESO_URGENTE",h,null);em.getTransaction().commit();return true;
        } finally {if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }

    public boolean reservarIngreso(Hospitalizacion h, Long idSlot) {
        if (!permiso("GUARDAR") || !pacienteValido(h) || idSlot == null) return false;

        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();

            bloquear(em);
            Mascota paciente = em.find(Mascota.class, h.getMascota().getIdMascota(), LockModeType.PESSIMISTIC_WRITE);
            if (paciente == null || paciente.getCliente() == null || !java.util.Objects.equals(paciente.getCliente().getIdCliente(), h.getCliente().getIdCliente())) {
                em.getTransaction().rollback();
                return false;
            }
            validarMotivoClinicoNuevo(h);
            validarSinOtraActiva(em, paciente.getIdMascota(), null);
            h.setMascota(paciente);
            h.setCliente(paciente.getCliente());
            if (!modalidadPermitida(em,h)) { em.getTransaction().rollback(); return false; }
            AgendaSlot slot = slotDAO.findByIdForUpdate(em, idSlot);
            if (slot == null || slot.getEstadoSlot() != AgendaSlot.EstadoSlot.LIBRE || slot.getFecha().atTime(slot.getHoraInicio()).isBefore(LocalDateTime.now())) {
                em.getTransaction().rollback();
                return false;
            }
            Hospitalizacion existente = hospitalizacionDAO.buscarPorSlotId(em, idSlot);
            if (existente != null) {
                em.getTransaction().rollback();
                return false;
            }

            slot.setEstadoSlot(AgendaSlot.EstadoSlot.RESERVADO);
            em.merge(slot);

            h.setSlot(slot);
            h.setFechaIngreso(slot.getFecha());
            h.setHora(slot.getHoraInicio());
            h.setVeterinario(slot.getVeterinario());
            h.setVeterinarioPrevisto(slot.getVeterinario());
            h.setEstado(EstadoHospitalizacion.PENDIENTE.getEtiqueta());

            em.persist(h);
            auditar(em,"CREATE",h,null);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public boolean actualizarIngresoReasignandoSlot(Hospitalizacion h, Long idNuevoSlot) {
        if (!permiso("EDITAR") || !pacienteValido(h) || h.getIdHospitalizacion() == null || idNuevoSlot == null) return false;

        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();

            bloquear(em);
            Hospitalizacion managed = em.find(Hospitalizacion.class, h.getIdHospitalizacion(), LockModeType.PESSIMISTIC_WRITE);
            if (managed == null || EstadoHospitalizacion.fromEtiqueta(managed.getEstado()) != EstadoHospitalizacion.PENDIENTE || (!managed.getModalidad().equals(h.getModalidad()) && !modalidadPermitida(em,h))) {
                em.getTransaction().rollback();
                return false;
            }

            if(!java.util.Objects.equals(managed.getMotivo(),h.getMotivo())) validarMotivoClinicoNuevo(h);
            validarSinOtraActiva(em, h.getMascota().getIdMascota(), managed.getIdHospitalizacion());
            String antes=resumenAuditoria(managed);
            boolean cambio = managed.getSlot() == null || !idNuevoSlot.equals(managed.getSlot().getIdSlot());
            if (cambio && managed.getSlot() != null) {
                AgendaSlot old = slotDAO.findByIdForUpdate(em, managed.getSlot().getIdSlot());
                if (old != null) {
                    old.setEstadoSlot(AgendaSlot.EstadoSlot.LIBRE);
                    em.merge(old);
                }
                managed.setSlot(null);
            }

            AgendaSlot nuevo = slotDAO.findByIdForUpdate(em, idNuevoSlot);
            if (nuevo == null || (cambio && (nuevo.getEstadoSlot()!=AgendaSlot.EstadoSlot.LIBRE || nuevo.getFecha().atTime(nuevo.getHoraInicio()).isBefore(LocalDateTime.now()))) || (!cambio && nuevo.getEstadoSlot()!=AgendaSlot.EstadoSlot.RESERVADO)) {
                em.getTransaction().rollback();
                return false;
            }
            Hospitalizacion existente = hospitalizacionDAO.buscarPorSlotId(em, idNuevoSlot);
            if (existente != null && !existingHospitalizacionEsLaMisma(existente, managed)) {
                em.getTransaction().rollback();
                return false;
            }
            nuevo.setEstadoSlot(AgendaSlot.EstadoSlot.RESERVADO);
            em.merge(nuevo);

            managed.setSlot(nuevo);
            managed.setFechaIngreso(nuevo.getFecha());
            managed.setHora(nuevo.getHoraInicio());
            managed.setVeterinario(nuevo.getVeterinario());
            managed.setVeterinarioPrevisto(nuevo.getVeterinario());

            if (h.getMascota() != null) managed.setMascota(h.getMascota());
            if (h.getCliente() != null) managed.setCliente(h.getCliente());
            if (h.getFechaAlta() != null) managed.setFechaAlta(h.getFechaAlta());
            if (h.getMotivo() != null) managed.setMotivo(h.getMotivo());
            if (h.getDiagnostico() != null) managed.setDiagnostico(h.getDiagnostico());
            if (h.getTratamiento() != null) managed.setTratamiento(h.getTratamiento());
            managed.setModalidad(h.getModalidad());
            if (h.getUsuarioGestion() != null) managed.setUsuarioGestion(h.getUsuarioGestion());

            em.merge(managed);
            auditar(em,"UPDATE",managed,antes);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private boolean existingHospitalizacionEsLaMisma(Hospitalizacion existente, Hospitalizacion managed) {
        if (existente == null || managed == null) return false;
        if (existente.getIdHospitalizacion() == null || managed.getIdHospitalizacion() == null) return false;
        return existente.getIdHospitalizacion().equals(managed.getIdHospitalizacion());
    }

    /** Una cancelación nueva nunca puede realizarse sin motivo. */
    public boolean cancelarIngreso(Integer idHospitalizacion, String motivo) {
        if(idHospitalizacion==null || !puedeCancelarIngreso() || motivo==null || motivo.isBlank() || motivo.strip().length()>500) return false;
        EntityManager em=JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();bloquear(em);
            Hospitalizacion h=em.find(Hospitalizacion.class,idHospitalizacion,LockModeType.PESSIMISTIC_WRITE);
            if(h==null || EstadoHospitalizacion.fromEtiqueta(h.getEstado())!=EstadoHospitalizacion.PENDIENTE)return false;
            if(h.getSlot()!=null){
                AgendaSlot s=slotDAO.findByIdForUpdate(em,h.getSlot().getIdSlot());
                if(s==null || s.getEstadoSlot()!=AgendaSlot.EstadoSlot.RESERVADO)return false;
                s.setEstadoSlot(AgendaSlot.EstadoSlot.LIBRE);h.setSlot(null);
            }
            String antes=resumenAuditoria(h);
            h.setMotivoCancelacion(motivo.strip());
            h.setFechaCancelacion(LocalDateTime.now());
            h.setUsuarioCancelacion(em.getReference(Usuario.class,SesionUsuario.getInstancia().getUsuario().getIdUsuario()));
            h.setEstado(EstadoHospitalizacion.CANCELADO.getEtiqueta());
            auditar(em,"CANCELAR",h,antes);em.getTransaction().commit();return true;
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }

    @Deprecated
    public boolean cancelarIngreso(Integer idHospitalizacion) {
        return cancelarIngreso(idHospitalizacion, null);
    }

    public static boolean horarioDeIngresoAlcanzado(Hospitalizacion h) {
        return h!=null && h.getFechaIngreso()!=null && h.getHora()!=null && !h.getFechaIngreso().atTime(h.getHora()).isAfter(LocalDateTime.now());
    }
    public boolean registrarIngresoPendiente(Integer idHospitalizacion,String diagnostico,Integer idUsuarioGestion) {
        return registrarIngresoPendiente(idHospitalizacion,diagnostico,idUsuarioGestion,null);
    }

    public boolean registrarIngresoPendiente(Integer idHospitalizacion,String diagnostico,Integer idUsuarioGestion,Integer idProfesional) {
        if(!puedeRegistrarIngreso()) throw new IngresoNoPermitidoException("El usuario no tiene permiso para registrar ingresos clínicos.");
        if(idHospitalizacion==null) throw new IngresoNoPermitidoException("No se identificó la hospitalización seleccionada.");
        if(diagnostico==null || diagnostico.isBlank()) throw new IngresoNoPermitidoException("Ingrese el diagnóstico del paciente.");
        if(!java.util.Objects.equals(idUsuarioGestion,SesionUsuario.getInstancia().getUsuario().getIdUsuario())) throw new IngresoNoPermitidoException("La sesión cambió. Vuelva a seleccionar el ingreso.");
        EntityManager em=JPAUtil.getEntityManager();
        try{
            em.getTransaction().begin();bloquear(em);
            Hospitalizacion h=em.find(Hospitalizacion.class,idHospitalizacion,LockModeType.PESSIMISTIC_WRITE);
            if(h==null) throw new IngresoNoPermitidoException("La hospitalización ya no está disponible.");
            if(EstadoHospitalizacion.fromEtiqueta(h.getEstado())!=EstadoHospitalizacion.PENDIENTE)
                throw new IngresoNoPermitidoException("El ingreso ya no está pendiente. Estado actual: "+h.estadoVisible()+". Actualice el listado.");
            if(!horarioDeIngresoAlcanzado(h)) throw new IngresoNoPermitidoException("Todavía no se alcanzó la fecha y hora programadas para este ingreso.");
            if(h.getMascota()==null) throw new IngresoNoPermitidoException("La hospitalización no tiene un paciente asociado.");
            if(em.find(Mascota.class,h.getMascota().getIdMascota(),LockModeType.PESSIMISTIC_WRITE)==null)
                throw new IngresoNoPermitidoException("El paciente asociado ya no está disponible.");
            validarSinOtraActiva(em,h.getMascota().getIdMascota(),h.getIdHospitalizacion());
            validarCapacidadDisponible(em,h);
            if(h.getSlot()!=null){
                AgendaSlot s=slotDAO.findByIdForUpdate(em,h.getSlot().getIdSlot());
                if(s==null || s.getEstadoSlot()!=AgendaSlot.EstadoSlot.RESERVADO) throw new IngresoNoPermitidoException("El horario asociado ya no está reservado. Revise la programación del ingreso.");
                s.setEstadoSlot(AgendaSlot.EstadoSlot.LIBRE);h.setSlot(null);
            }
            var actor=em.getReference(Usuario.class,idUsuarioGestion);
            Usuario elegido=idProfesional==null?null:em.find(Usuario.class,idProfesional);
            Usuario profesional=profesionalIngreso(em,elegido);if(profesional==null) throw new IngresoNoPermitidoException("El profesional que registra el ingreso no está activo o no está habilitado como veterinario.");
            String antes=resumenAuditoria(h);
            h.setVeterinarioPrevisto(h.getVeterinarioPrevisto());
            h.setVeterinario(profesional);h.setUsuarioGestion(actor);h.setUsuarioIngreso(actor);h.setFechaIngreso(java.time.LocalDate.now());h.setHora(java.time.LocalTime.now().truncatedTo(java.time.temporal.ChronoUnit.MINUTES));
            h.setDiagnostico(diagnostico);h.setEstado(EstadoHospitalizacion.INTERNADO.getEtiqueta());auditar(em,"REGISTRAR_INGRESO",h,antes);em.getTransaction().commit();return true;
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }
public boolean registrarAltaMedica(Integer idHospitalizacion, LocalDateTime fechaHoraAlta, String tratamiento, Integer idUsuarioGestion) {
    return registrarAltaMedica(idHospitalizacion,fechaHoraAlta,tratamiento,idUsuarioGestion,null);
}

public boolean registrarAltaMedica(Integer idHospitalizacion, LocalDateTime fechaHoraAlta, String tratamiento, Integer idUsuarioGestion, Integer idProfesional) {
    if (idHospitalizacion == null || !puedeRegistrarAlta() || fechaHoraAlta == null || fechaHoraAlta.isAfter(LocalDateTime.now()) || tratamiento == null || tratamiento.isBlank() || !java.util.Objects.equals(idUsuarioGestion,SesionUsuario.getInstancia().getUsuario().getIdUsuario())) return false;

    EntityManager em = JPAUtil.getEntityManager();
    try {
        em.getTransaction().begin();

        bloquear(em);
        Hospitalizacion managed = em.find(Hospitalizacion.class, idHospitalizacion, LockModeType.PESSIMISTIC_WRITE);
        if (managed == null || (managed.getFechaIngreso()!=null && managed.getHora()!=null && fechaHoraAlta.isBefore(managed.getFechaIngreso().atTime(managed.getHora())))) {
            em.getTransaction().rollback();
            return false;
        }

        if (EstadoHospitalizacion.INTERNADO
                != EstadoHospitalizacion.fromEtiqueta(managed.getEstado())) {
            em.getTransaction().rollback();
            return false;
        }

        if (managed.getSlot() != null) {
            AgendaSlot slot = slotDAO.findByIdForUpdate(em, managed.getSlot().getIdSlot());
            if (slot != null) {
                slot.setEstadoSlot(AgendaSlot.EstadoSlot.LIBRE);
                em.merge(slot);
            }
            managed.setSlot(null);
        }

        // Un veterinario registra su propia intervención; un administrador no profesional
        // debe identificar expresamente al veterinario que autorizó el alta.
        Usuario elegido=idProfesional==null?null:em.find(Usuario.class,idProfesional);
        Usuario profesional=profesionalIngreso(em,elegido);
        if (profesional == null) {
            em.getTransaction().rollback();
            return false;
        }
        String antes=resumenAuditoria(managed);
        managed.setVeterinarioAlta(profesional);
        managed.setUsuarioAlta(em.getReference(Usuario.class,idUsuarioGestion));
        managed.setFechaAlta(fechaHoraAlta);
        managed.setTratamiento(tratamiento);
        managed.setEstado(EstadoHospitalizacion.ALTA.getEtiqueta());
        if (idUsuarioGestion != null) {
            managed.setUsuarioGestion(em.getReference(veterinaria.entidad.Usuario.class, idUsuarioGestion));
        }

        List<Procedimiento> procedimientos = obtenerProcedimientosPorHospitalizacion(em, managed.getIdHospitalizacion());
        if (procedimientos != null && !procedimientos.isEmpty()) {
            for (Procedimiento p : procedimientos) {
                if (p == null) continue;
                EstadoProcedimiento ep = EstadoProcedimiento.fromEtiqueta(p.getEstado());
                if (ep == EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO || (ep == EstadoProcedimiento.EN_PREPARACION && p.esQuirurgico())) {
                    throw new IngresoNoPermitidoException("El paciente tiene un procedimiento en preparación o cirugía. Finalice esa etapa en Procedimientos antes del alta.");
                }
                new veterinaria.persistencia.ProcedimientoDAO().finalizarPorAltaHospitalizacion(em,p,
                        managed.getUsuarioAlta(),profesional,fechaHoraAlta,managed.getIdHospitalizacion());
            }
        }

        registrarHistoriaEventoHospitalizacionSiCorresponde(em, managed, procedimientos);

        em.merge(managed);
        auditar(em,"ALTA_MEDICA",managed,antes);
        em.getTransaction().commit();
        return true;
    } catch (Exception e) {
        if (em.getTransaction().isActive()) em.getTransaction().rollback();
        throw e;
    } finally {
        em.close();
    }
}

    private List<Procedimiento> obtenerProcedimientosPorHospitalizacion(EntityManager em, Integer idHospitalizacion) {
        if (em == null || idHospitalizacion == null) {
            return new ArrayList<>();
        }
        return em.createQuery(
                    "SELECT p FROM Procedimiento p WHERE p.hospitalizacion.idHospitalizacion = :idHosp",
                    Procedimiento.class)
                    .setParameter("idHosp", idHospitalizacion)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .getResultList();
    }

    private void registrarHistoriaEventoHospitalizacionSiCorresponde(EntityManager em, Hospitalizacion h, List<Procedimiento> procedimientos) {
        if (em == null || h == null) {
            return;
        }
        if (h.getIdHospitalizacion() == null || h.getMascota() == null) {
            return;
        }

        String estado = safe(h.getEstado()).trim();
        boolean alta = estado.equalsIgnoreCase("ALTA")
                || estado.equalsIgnoreCase(safe(EstadoHospitalizacion.ALTA.getEtiqueta()).trim());
        if (!alta) {
            return;
        }

        HistoriaEvento existente = null;
        try {
            List<HistoriaEvento> list = em.createQuery(
                    "SELECT he FROM HistoriaEvento he WHERE he.refTabla = :refTabla AND he.refId = :refId",
                    HistoriaEvento.class
            )
                    .setParameter("refTabla", "hospitalizacion")
                    .setParameter("refId", h.getIdHospitalizacion())
                    .getResultList();
            if (list != null && !list.isEmpty()) {
                existente = list.get(0);
            }
        } catch (Exception ignore) {
        }

        String motivo = safe(h.getMotivo());
        String resumenBase = "Hospitalización";
        if (!motivo.isBlank()) {
            resumenBase = (resumenBase + " - " + motivo).trim();
        }

        String procResumen = construirResumenProcedimientos(procedimientos);
        String resumen = resumenBase;
        if (!procResumen.isBlank()) {
            resumen = (resumenBase + " | " + procResumen).trim();
        }

        StringBuilder obs = new StringBuilder();
        String diag = safe(h.getDiagnostico());
        String trat = safe(h.getTratamiento());
        if (!diag.isBlank()) {
            obs.append("Diagnóstico: ").append(diag).append("\n");
        }
        if (!trat.isBlank()) {
            obs.append("Tratamiento: ").append(trat).append("\n");
        }
        String procObs = construirDetalleProcedimientos(procedimientos);
        if (!procObs.isBlank()) {
            obs.append(procObs);
        }

        String profesional = obtenerNombreProfesional(h.getVeterinarioAlta()!=null?h.getVeterinarioAlta():h.getVeterinario());
        String ingresoProfesional = obtenerNombreProfesional(h.getVeterinarioIngreso());
        String altaProfesional = obtenerNombreProfesional(h.getVeterinarioAlta());
        if(!ingresoProfesional.isBlank()) obs.append("\nVeterinario de ingreso: ").append(ingresoProfesional);
        if(!altaProfesional.isBlank()) obs.append("\nVeterinario que autoriza el alta: ").append(altaProfesional);
        LocalDateTime fechaEvento = (h.getFechaAlta() != null) ? h.getFechaAlta() : LocalDateTime.now();

        try {
            if (existente == null) {
                HistoriaEvento evento = new HistoriaEvento(
                        h.getMascota(),
                        fechaEvento,
                        "HOSPITALIZACION",
                        profesional,
                        resumen,
                        obs.toString().trim(),
                        "hospitalizacion",
                        h.getIdHospitalizacion()
                );
                em.persist(evento);
            } else {
                existente.setFecha(fechaEvento);
                existente.setTipo("HOSPITALIZACION");
                if (!profesional.isBlank()) {
                    existente.setProfesional(profesional);
                }
                if (!resumen.isBlank()) {
                    existente.setResumen(resumen);
                }
                String obsStr = obs.toString().trim();
                if (!obsStr.isBlank()) {
                    existente.setObservaciones(obsStr);
                }
                em.merge(existente);
            }
        } catch (Exception ignore) {
        }
    }

    private String construirResumenProcedimientos(List<Procedimiento> procedimientos) {
        if (procedimientos == null || procedimientos.isEmpty()) {
            return "";
        }
        List<String> nombres = new ArrayList<>();
        for (Procedimiento p : procedimientos) {
            if (p == null) continue;
            String n = safe(p.getProcedimiento());
            if (!n.isBlank()) {
                nombres.add(n);
            }
        }
        if (nombres.isEmpty()) {
            return "";
        }
        if (nombres.size() == 1) {
            return "Procedimiento: " + nombres.get(0);
        }
        return "Procedimientos: " + String.join(", ", nombres);
    }

    private String construirDetalleProcedimientos(List<Procedimiento> procedimientos) {
        if (procedimientos == null || procedimientos.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Procedimiento p : procedimientos) {
            if (p == null) continue;
            String n = safe(p.getProcedimiento());
            String m = safe(p.getMotivo());
            String cir = safe(p.getUsuarioAtiende());
            String an = safe(p.getAnestesiologo());
            String est = safe(p.getEstado());

            if (n.isBlank() && m.isBlank() && cir.isBlank() && an.isBlank() && est.isBlank()) {
                continue;
            }
            sb.append("Procedimiento: ").append(n.isBlank() ? "(sin especificar)" : n).append("\n");
            if (!m.isBlank()) sb.append("Motivo: ").append(m).append("\n");
            if (!cir.isBlank()) sb.append("Cirujano/Vet: ").append(cir).append("\n");
            if (!an.isBlank()) sb.append("Anestesiólogo: ").append(an).append("\n");
            if (!est.isBlank()) sb.append("Estado: ").append(est).append("\n");
            String ob = safe(p.getObservaciones());
            if (!ob.isBlank()) sb.append("Obs: ").append(ob).append("\n");
            sb.append("\n");
        }
        return sb.toString().trim();
    }

    private String obtenerNombreProfesional(Usuario u) {
        if (u == null) return "";
        try {
            if (u.getPersona() != null) {
                String n = safe(u.getPersona().getNombre());
                String a = safe(u.getPersona().getApellido());
                String full = (n + " " + a).trim();
                if (!full.isBlank()) return full;
            }
        } catch (Exception ignore) {
        }
        return safe(u.getNombreUsuario());
    }

    private String safe(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }
}
