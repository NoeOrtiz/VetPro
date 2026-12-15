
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
            if(EstadoProcedimiento.fromEtiqueta(procedimiento.getEstado())!=EstadoProcedimiento.PENDIENTE)
                throw new IllegalArgumentException("La programación comienza en estado Pendiente.");
            fijarCatalogo(em,procedimiento,null);
            validar(em,procedimiento,null);
            gestionarReserva(em,procedimiento,null);
            em.persist(procedimiento);em.flush();
            sincronizarHistoria(em,procedimiento);
            veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,"CREATE","Procedimiento",procedimiento.getIdProcedimiento(),"ProcedimientoDAO","Registro de procedimiento",null,resumenAuditoria(procedimiento));
            em.getTransaction().commit();
        } finally {if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }

    private static String resumenAuditoria(Procedimiento p) {
        return "Estado: "+p.getEstado()+" | Fecha: "+p.getFechaIngreso()+" "+p.getHora()+" | Profesional: "+p.getUsuarioAtiende()+" | Anestesiólogo: "+p.getAnestesiologo()+" | ID profesional externo: "+idAnestesia(p)+" | Procedimiento: "+p.getProcedimiento()+" | Motivo: "+p.getMotivo()+" | Observaciones: "+p.getObservaciones()+" | Hospitalización: "+(p.getHospitalizacion()==null?"Ambulatorio":p.getHospitalizacion().getIdHospitalizacion());
    }

    public Procedimiento buscarPorId(Integer iProcedimiento) {
        EntityManager em = getEntityManager();
        Procedimiento procedimiento = em.createQuery("SELECT p FROM Procedimiento p LEFT JOIN FETCH p.hospitalizacion WHERE p.idProcedimiento=:id",Procedimiento.class).setParameter("id",iProcedimiento).getResultStream().findFirst().orElse(null);
        em.close();
        return procedimiento;
    }

    public List<Procedimiento> obtenerTodas() {
        EntityManager em = getEntityManager();
        List<Procedimiento> procedimiento = em.createQuery("SELECT p FROM Procedimiento p LEFT JOIN FETCH p.hospitalizacion", Procedimiento.class).getResultList();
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
            if(EstadoProcedimiento.fromEtiqueta(anterior.getEstado())!=EstadoProcedimiento.PENDIENTE || EstadoProcedimiento.fromEtiqueta(procedimiento.getEstado())!=EstadoProcedimiento.PENDIENTE)
                throw new IllegalArgumentException("Solo se puede editar la programación pendiente. Utilice las acciones clínicas para cambiar el estado.");
            fijarCatalogo(em,procedimiento,anterior);
            validar(em,procedimiento,anterior);
            String antes=resumenAuditoria(anterior);
            gestionarReserva(em,procedimiento,anterior);
            Procedimiento guardado=em.merge(procedimiento);
            sincronizarHistoria(em,guardado);
            veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,EstadoProcedimiento.CANCELADO==EstadoProcedimiento.fromEtiqueta(guardado.getEstado())?"CANCELAR":"UPDATE","Procedimiento",guardado.getIdProcedimiento(),"ProcedimientoDAO","Actualización de procedimiento",antes,resumenAuditoria(guardado));
            em.getTransaction().commit();
        } finally {if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }

    public List<veterinaria.entidad.ProcedimientoTransicion> listarTransiciones(Integer id) {
        var s=SesionUsuario.getInstancia();
        if(s.getUsuario()==null || (!s.puede("FormProcedimientos") && !s.puede("FormHistoriaClinica")))
            throw new SecurityException("No tiene permiso para consultar la evolución.");
        try(var emCerrable=new CierreEM(getEntityManager())) {
            return transiciones(emCerrable.em,id);
        }
    }
    private static final class CierreEM implements AutoCloseable {
        final EntityManager em;
        CierreEM(EntityManager em){this.em=em;}
        public void close(){em.close();}
    }
    private List<veterinaria.entidad.ProcedimientoTransicion> transiciones(EntityManager em,Integer id){
        return em.createQuery("SELECT t FROM ProcedimientoTransicion t WHERE t.procedimiento.idProcedimiento=:id ORDER BY t.fechaHora,t.idTransicion",veterinaria.entidad.ProcedimientoTransicion.class)
            .setParameter("id",id).getResultList();
    }
    public void cambiarEstado(Integer id,EstadoProcedimiento esperado,EstadoProcedimiento destino,Integer idProfesional,String nota) {
        cambiarEstado(id,esperado,destino,idProfesional,nota,null);
    }
    public void cambiarEstado(Integer id,EstadoProcedimiento esperado,EstadoProcedimiento destino,Integer idProfesional,String nota,Boolean castracionRealizada) {
        var sesion=SesionUsuario.getInstancia();
        if(sesion.getUsuario()==null || !sesion.puede("FormProcedimientos") || !sesion.puedeOperacionClinica("FormProcedimientos.EDITAR"))
            throw new SecurityException("No tiene autorización para esta operación clínica.");
        String detalle=Objects.toString(nota,"").strip();
        boolean requiereNota=destino==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA || destino==EstadoProcedimiento.DADO_DE_ALTA || destino==EstadoProcedimiento.CANCELADO;
        int max=destino==EstadoProcedimiento.CANCELADO?250:2000;
        if((requiereNota && detalle.isEmpty()) || detalle.length()>max)
            throw new IllegalArgumentException("Ingrese el detalle requerido (máximo "+max+" caracteres).");
        EntityManager em=getEntityManager();
        try{
            em.getTransaction().begin();bloquearAgenda(em);
            var anterior=em.find(Procedimiento.class,id,javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(anterior==null)throw new IllegalArgumentException("No se encontró el procedimiento.");
            var actual=EstadoProcedimiento.fromEtiqueta(anterior.getEstado());
            boolean quirurgico=anterior.esQuirurgico();
            if(actual!=esperado || actual==null || !actual.permiteTransicion(destino,quirurgico))
                throw new IllegalArgumentException("El estado del procedimiento cambió o la acción no corresponde a su etapa actual. Actualice el listado.");
            if(destino==EstadoProcedimiento.DADO_DE_ALTA && anterior.getHospitalizacion()!=null
                    && veterinaria.util.enums.EstadoHospitalizacion.INTERNADO==veterinaria.util.enums.EstadoHospitalizacion.fromEtiqueta(anterior.getHospitalizacion().getEstado()))
                throw new IllegalArgumentException("El paciente está en observación. Registre el alta desde Hospitalización.");
            boolean finalizaCastracion=esFinalizacionCastracion(anterior.getProcedimiento(),actual,destino);
            if(finalizaCastracion && castracionRealizada==null)
                throw new IllegalArgumentException("Confirme si la castración se realizó efectivamente.");
            if(!finalizaCastracion && castracionRealizada!=null)
                throw new IllegalArgumentException("El resultado de castración solo corresponde al finalizar esa cirugía.");
            if(finalizaCastracion && detalle.length()>1900)
                throw new IllegalArgumentException("El resultado de castración admite hasta 1900 caracteres.");
            var actor=em.find(veterinaria.entidad.Usuario.class,sesion.getUsuario().getIdUsuario());
            if(actor==null || !actor.isActivo())throw new SecurityException("La sesión ya no está habilitada.");
            veterinaria.entidad.Usuario profesional=null;
            if(actor.isProfesionalVeterinario()) {
                if(idProfesional!=null && !Objects.equals(idProfesional,actor.getIdUsuario()))throw new SecurityException("Debe registrar su propia intervención.");
                profesional=actor;
            } else if(idProfesional!=null && sesion.isAdministrador()) {
                profesional=em.find(veterinaria.entidad.Usuario.class,idProfesional);
                if(profesional==null || !profesional.isActivo() || !profesional.isProfesionalVeterinario())throw new IllegalArgumentException("Seleccione un veterinario activo.");
            }
            if(destino!=EstadoProcedimiento.CANCELADO && profesional==null)throw new IllegalArgumentException("Identifique al veterinario que confirma la etapa.");
            // Copia de los datos existentes; no se modifican agenda, paciente ni equipo previsto desde una acción.
            var siguiente=new Procedimiento(id,anterior.getUsuarioGestion(),anterior.getUsuarioAtiende(),anterior.getMascota(),anterior.getCliente(),
                anterior.getFechaIngreso(),anterior.getHora(),anterior.getProcedimiento(),anterior.getMotivo(),anterior.getAnestesiologo(),destino.getEtiqueta(),
                destino==EstadoProcedimiento.CANCELADO?detalle:anterior.getObservaciones());
            siguiente.setSlot(anterior.getSlot());siguiente.setHospitalizacion(anterior.getHospitalizacion());siguiente.setAnestesiologoExterno(anterior.getAnestesiologoExterno());
            siguiente.fijarTipo(anterior.getDuracionEstimadaMin(),anterior.getTipoQuirurgico(),anterior.getRequiereAnestesia());
            validar(em,siguiente,anterior);
            String antes=resumenAuditoria(anterior);
            gestionarReserva(em,siguiente,anterior);
            var guardado=em.merge(siguiente);
            if(finalizaCastracion){
                detalle=(Boolean.TRUE.equals(castracionRealizada)?"Castración realizada: Sí.":"Castración realizada: No. Ficha de mascota sin cambios.")+"\n"+detalle;
                if(Boolean.TRUE.equals(castracionRealizada)){
                    var mascota=em.find(veterinaria.entidad.Mascota.class,guardado.getMascota().getIdMascota(),javax.persistence.LockModeType.PESSIMISTIC_WRITE);
                    if(mascota==null)throw new IllegalArgumentException("No se encontró la mascota.");
                    String valorAnterior=mascota.getCastrado();
                    if(!"Sí".equals(valorAnterior)){
                        mascota.setCastrado("Sí");
                        veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,"UPDATE","Mascota",mascota.getIdMascota(),"Procedimientos",
                            "Actualización automática de castración","Castrado: "+Objects.toString(valorAnterior,"Sin registrar"),
                            "Castrado: Sí | Procedimiento N.º "+id+" | Veterinario: "+nombreProfesional(profesional));
                    }
                }
            }
            LocalDateTime ahora=LocalDateTime.now();
            var evento=new veterinaria.entidad.ProcedimientoTransicion(guardado,actual.getEtiqueta(),destino.getEtiqueta(),ahora,actor.getIdUsuario(),actor.getNombreUsuario(),
                profesional==null?null:profesional.getIdUsuario(),profesional==null?null:nombreProfesional(profesional),detalle.isEmpty()?null:detalle);
            em.persist(evento);em.flush();
            sincronizarHistoria(em,guardado);
            veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,destino==EstadoProcedimiento.CANCELADO?"CANCELAR":"UPDATE","Procedimiento",id,"ProcedimientoDAO",
                "Cambio de estado: "+actual.etiquetaBreve()+" → "+destino.etiquetaBreve(),antes,resumenAuditoria(guardado)+" | "+evento.resumen());
            em.getTransaction().commit();
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }
    public static boolean esFinalizacionCastracion(String tipo,EstadoProcedimiento actual,EstadoProcedimiento destino){
        return "Castración".equalsIgnoreCase(Objects.toString(tipo,"").strip()) &&
            actual==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO &&
            destino==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA;
    }
    private static String nombreProfesional(veterinaria.entidad.Usuario u){
        String base=u.getPersona()==null?u.getNombreUsuario():u.getPersona().getNombre()+" "+u.getPersona().getApellido();
        return veterinaria.servicio.TratamientoProfesionalService.nombreInterno(u,base);
    }

    private void bloquearAgenda(EntityManager em) {
        em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('HOSPITALIZACION_MUTEX','1','Control transaccional de ingresos') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
    }

    private void fijarCatalogo(EntityManager em,Procedimiento p,Procedimiento anterior){
        if(anterior!=null && anterior.getDuracionEstimadaMin()!=null){
            if(!Objects.equals(anterior.getProcedimiento(),p.getProcedimiento()))throw new IllegalArgumentException("No se puede cambiar el tipo de un registro existente.");
            p.fijarTipo(anterior.getDuracionEstimadaMin(),anterior.getTipoQuirurgico(),anterior.getRequiereAnestesia());return;
        }
        var tipo=veterinaria.servicio.CatalogoProcedimientosService.buscar(em,p.getProcedimiento());
        if(tipo==null || (!tipo.activo() && anterior==null))throw new IllegalArgumentException("El tipo de procedimiento no está habilitado.");
        // Los registros legados mantienen su circuito original; al editar se fija duración.
        p.fijarTipo(tipo.minutos(),anterior==null?tipo.quirurgico():anterior.esQuirurgico(),anterior==null?tipo.anestesia():anterior.necesitaAnestesia());
    }

    private void gestionarReserva(EntityManager em,Procedimiento p,Procedimiento anterior) {
        EstadoProcedimiento estado=EstadoProcedimiento.fromEtiqueta(p.getEstado());
        EstadoProcedimiento previo=anterior==null?null:EstadoProcedimiento.fromEtiqueta(anterior.getEstado());
        Long viejo=anterior==null||anterior.getSlot()==null?null:anterior.getSlot().getIdSlot();
        Long nuevo=p.getSlot()==null?null:p.getSlot().getIdSlot();
        boolean terminal=estado==EstadoProcedimiento.CANCELADO || estado==EstadoProcedimiento.DADO_DE_ALTA;
        boolean reprograma=anterior==null || !Objects.equals(anterior.getFechaIngreso(),p.getFechaIngreso())
                || !Objects.equals(anterior.getHora(),p.getHora()) || !Objects.equals(anterior.getUsuarioAtiende(),p.getUsuarioAtiende());
        if(anterior!=null && previo!=EstadoProcedimiento.PENDIENTE && (!Objects.equals(viejo,nuevo) || reprograma))
            throw new IllegalArgumentException("No se puede modificar el horario o profesional de una atención iniciada.");
        if(reprograma && nuevo==null && !terminal)
            throw new IllegalArgumentException("Seleccione un horario disponible en la agenda.");
        if(nuevo!=null) {
            var slot=em.find(veterinaria.entidad.AgendaSlot.class,nuevo,javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(slot==null || !Objects.equals(slot.getFecha(),p.getFechaIngreso()) || !Objects.equals(slot.getHoraInicio(),p.getHora()))
                throw new IllegalArgumentException("El horario seleccionado ya no es válido.");
            if(estado==EstadoProcedimiento.PENDIENTE && p.getDuracionEstimadaMin()!=null && java.time.Duration.between(slot.getHoraInicio(),slot.getHoraFin()).toMinutes()<p.getDuracionEstimadaMin())
                throw new IllegalArgumentException("El bloque no cubre la duración estimada de "+p.getDuracionEstimadaMin()+" minutos.");
            var vet=slot.getVeterinario();
            if(vet==null || !vet.isActivo() || !vet.isProfesionalVeterinario() || !coincideProfesional(vet,p.getUsuarioAtiende()))
                throw new IllegalArgumentException("El horario no corresponde al profesional seleccionado.");
            if(!Objects.equals(viejo,nuevo)) {
                if(slot.getEstadoSlot()!=veterinaria.entidad.AgendaSlot.EstadoSlot.LIBRE || slot.getFecha().atTime(slot.getHoraInicio()).isBefore(LocalDateTime.now()))
                    throw new IllegalArgumentException("El horario ya no está disponible. Elegí otro turno.");
                long ocupados=em.createQuery("SELECT COUNT(p) FROM Procedimiento p WHERE p.slot.idSlot=:id",Long.class).setParameter("id",nuevo).getSingleResult()
                    +em.createQuery("SELECT COUNT(h) FROM Hospitalizacion h WHERE h.slot.idSlot=:id",Long.class).setParameter("id",nuevo).getSingleResult()
                    +em.createQuery("SELECT COUNT(l) FROM Laboratorio l WHERE l.slot.idSlot=:id",Long.class).setParameter("id",nuevo).getSingleResult()
                    +em.createQuery("SELECT COUNT(t) FROM Peluqueria t WHERE t.slot.idSlot=:id",Long.class).setParameter("id",nuevo).getSingleResult();
                if(ocupados>0)throw new IllegalArgumentException("El horario ya fue reservado por otra atención.");
            }
            if(!terminal) {slot.setEstadoSlot(veterinaria.entidad.AgendaSlot.EstadoSlot.RESERVADO);p.setSlot(slot);}
        }
        if(viejo!=null && (terminal || !Objects.equals(viejo,nuevo))) {
            var slot=em.find(veterinaria.entidad.AgendaSlot.class,viejo,javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(slot!=null)slot.setEstadoSlot(veterinaria.entidad.AgendaSlot.EstadoSlot.LIBRE);
        }
        if(terminal)p.setSlot(null);
    }

    private static String normalizarProfesional(String texto) {
        return java.text.Normalizer.normalize(Objects.toString(texto,""),java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}","").toLowerCase(java.util.Locale.ROOT).replaceAll("^dr(a)?\\.?\\s+","").strip();
    }
    public static boolean coincideProfesional(veterinaria.entidad.Usuario u,String nombre) {
        if(u==null || u.getPersona()==null || nombre==null)return false;
        String n=Objects.toString(u.getPersona().getNombre(),""), a=Objects.toString(u.getPersona().getApellido(),"");
        String buscado=normalizarProfesional(nombre);
        return buscado.equals(normalizarProfesional(n+" "+a)) || buscado.equals(normalizarProfesional(a+" "+n));
    }

    public static final class ProcedimientoDuplicadoException extends IllegalArgumentException {
        private final Integer idExistente;
        private final String detalle;
        public ProcedimientoDuplicadoException(Procedimiento existente) {
            super("El paciente ya tiene un procedimiento de "+existente.getProcedimiento()+" pendiente o en curso (N.º "+existente.getIdProcedimiento()+").");
            idExistente=existente.getIdProcedimiento();
            detalle="N.º "+idExistente+" | "+existente.getFechaIngreso().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                +" "+existente.getHora().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))+" | "+existente.getEstado()+" | "+existente.getUsuarioAtiende();
        }
        public Integer getIdExistente(){return idExistente;}
        public String getDetalle(){return detalle;}
    }
    private static Integer idAnestesia(Procedimiento p) {
        return p==null || p.getAnestesiologoExterno()==null?null:p.getAnestesiologoExterno().getIdProfesionalExterno();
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
        if(estado==EstadoProcedimiento.PENDIENTE || estado==EstadoProcedimiento.EN_PREPARACION || estado==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO)
            veterinaria.servicio.ValidacionPaciente.noFallecido(em, p.getMascota().getIdMascota());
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
        if(estado==EstadoProcedimiento.PENDIENTE || (previo==EstadoProcedimiento.PENDIENTE && estado==EstadoProcedimiento.EN_PREPARACION)) {
            var activos=em.createQuery("SELECT otro FROM Procedimiento otro WHERE otro.mascota.idMascota=:mascota",Procedimiento.class)
                    .setParameter("mascota",p.getMascota().getIdMascota()).getResultList();
            for(var otro:activos){
                if(Objects.equals(otro.getIdProcedimiento(),p.getIdProcedimiento()))continue;
                var e=EstadoProcedimiento.fromEtiqueta(otro.getEstado());
                if(e==EstadoProcedimiento.PENDIENTE || e==EstadoProcedimiento.EN_PREPARACION
                        || e==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO || e==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA)
                    throw new ProcedimientoDuplicadoException(otro);
            }
        }
        if(!p.esQuirurgico()) {
            if(anterior!=null && estado!=previo && !previo.permiteTransicion(estado,false))throw new IllegalArgumentException("Transición no permitida.");
            if(estado!=EstadoProcedimiento.PENDIENTE && estado!=EstadoProcedimiento.CANCELADO && LocalDateTime.of(p.getFechaIngreso(),p.getHora()).isAfter(LocalDateTime.now()))throw new IllegalArgumentException("Todavía no se alcanzó el horario programado.");
            return;
        }
        boolean cambioAnestesia=!Objects.equals(idAnestesia(anterior),idAnestesia(p));
        if(estado==EstadoProcedimiento.CANCELADO && anterior!=null) {
            p.setAnestesiologoExterno(anterior.getAnestesiologoExterno());
            p.setAnestesiologo(anterior.getAnestesiologo());
        } else if(estado!=EstadoProcedimiento.CANCELADO && p.necesitaAnestesia()) {
            boolean requiereVerificar=anterior==null || (estado==EstadoProcedimiento.PENDIENTE) || estado==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO || cambioAnestesia;
            if(requiereVerificar) {
                var externo=veterinaria.servicio.ProfesionalExternoService.validarAnestesiologo(em,idAnestesia(p),p.getUsuarioAtiende());
                p.setAnestesiologoExterno(externo);
                // Conservar la denominación existente si se trata de la misma intervención iniciada.
                p.setAnestesiologo(anterior!=null && previo!=EstadoProcedimiento.PENDIENTE && !cambioAnestesia
                    ?anterior.getAnestesiologo():veterinaria.servicio.TratamientoProfesionalService.nombreExterno(externo));
            } else if(anterior!=null) {
                p.setAnestesiologoExterno(anterior.getAnestesiologoExterno());
                p.setAnestesiologo(anterior.getAnestesiologo());
            }
        }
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
        if(estado==EstadoProcedimiento.CANCELADO || estado==EstadoProcedimiento.DADO_DE_ALTA || estado==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA) return;
        var otros=em.createQuery("SELECT p FROM Procedimiento p WHERE LOWER(TRIM(p.estado)) NOT IN ('dado de alta','cancelado','procedimiento cancelado')",Procedimiento.class).getResultList();
        for(Procedimiento otro:otros) {
            if(Objects.equals(otro.getIdProcedimiento(),p.getIdProcedimiento())) continue;
            if(Objects.equals(otro.getMascota().getIdMascota(),p.getMascota().getIdMascota()) && otro.getProcedimiento().equalsIgnoreCase(p.getProcedimiento()))
                throw new ProcedimientoDuplicadoException(otro);
            boolean mismoHorario=Objects.equals(otro.getFechaIngreso(),p.getFechaIngreso()) && otro.getHora()!=null && otro.getHora().withSecond(0).withNano(0).equals(p.getHora().withSecond(0).withNano(0));
            boolean mismoProfesional=normalizarProfesional(otro.getUsuarioAtiende()).equals(normalizarProfesional(p.getUsuarioAtiende())) || (otro.getSlot()!=null && p.getSlot()!=null && Objects.equals(otro.getSlot().getVeterinario().getIdUsuario(),p.getSlot().getVeterinario().getIdUsuario()))
                || (idAnestesia(p)!=null && Objects.equals(idAnestesia(p),idAnestesia(otro)))
                || ((idAnestesia(p)==null || idAnestesia(otro)==null) && p.getAnestesiologo()!=null && normalizarProfesional(p.getAnestesiologo()).equals(normalizarProfesional(otro.getAnestesiologo())));
            boolean solapado=mismoHorario;
            if(Objects.equals(otro.getFechaIngreso(),p.getFechaIngreso()) && otro.getSlot()!=null && p.getSlot()!=null) {
                solapado=otro.getSlot().getHoraInicio().isBefore(p.getSlot().getHoraFin())
                    && p.getSlot().getHoraInicio().isBefore(otro.getSlot().getHoraFin());
            }
            if(solapado && mismoProfesional) throw new IllegalArgumentException("El cirujano o anestesiólogo ya tiene una cirugía en ese horario.");
            if(estado==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO && EstadoProcedimiento.fromEtiqueta(otro.getEstado())==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO && mismoProfesional)
                throw new IllegalArgumentException("El profesional ya está interviniendo en otra cirugía.");
        }
    }

    /** Cierre vinculado: participa en la misma transacción del alta de hospitalización. */
    public void finalizarPorAltaHospitalizacion(EntityManager em, Procedimiento p,
            veterinaria.entidad.Usuario actor, veterinaria.entidad.Usuario profesional,
            LocalDateTime fecha, Integer idHospitalizacion) {
        var actual=EstadoProcedimiento.fromEtiqueta(p.getEstado());
        if(actual!=EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA
                && !(actual==EstadoProcedimiento.EN_PREPARACION && !p.esQuirurgico())) return;
        String antes=resumenAuditoria(p);
        String destino=EstadoProcedimiento.DADO_DE_ALTA.getEtiqueta();
        if(p.getSlot()!=null){
            var slot=em.find(veterinaria.entidad.AgendaSlot.class,p.getSlot().getIdSlot(),javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(slot!=null)slot.setEstadoSlot(veterinaria.entidad.AgendaSlot.EstadoSlot.LIBRE);
            p.setSlot(null);
        }
        p.setEstado(destino);
        var evento=new veterinaria.entidad.ProcedimientoTransicion(p,actual.getEtiqueta(),destino,fecha,
                actor.getIdUsuario(),actor.getNombreUsuario(),profesional.getIdUsuario(),nombreProfesional(profesional),
                "Alta médica vinculada a Hospitalización N.º "+idHospitalizacion);
        em.persist(evento);
        em.flush();
        sincronizarHistoria(em,p);
        veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,"UPDATE","Procedimiento",p.getIdProcedimiento(),
                "ProcedimientoDAO","Cierre por alta médica de Hospitalización N.º "+idHospitalizacion,
                antes,resumenAuditoria(p)+" | "+evento.resumen());
    }

    private void sincronizarHistoria(EntityManager em,Procedimiento p) {
        EstadoProcedimiento estado=EstadoProcedimiento.fromEtiqueta(p.getEstado());
        var eventos=em.createQuery("SELECT h FROM HistoriaEvento h WHERE h.refTabla='procedimiento' AND h.refId=:id",HistoriaEvento.class)
                .setParameter("id",p.getIdProcedimiento()).setMaxResults(1).getResultList();
        if(eventos.isEmpty() && (estado==EstadoProcedimiento.PENDIENTE || estado==EstadoProcedimiento.CANCELADO)) return;
        String resumen=p.getProcedimiento()+(p.getMotivo()==null?"":" - "+p.getMotivo());
        String obs="Estado: "+p.getEstado()+(p.getHospitalizacion()==null?"":" | Hospitalización N.º "+p.getHospitalizacion().getIdHospitalizacion())+(p.getAnestesiologo()==null?"":" | Anestesiólogo: "+p.getAnestesiologo())+(p.getObservaciones()==null?"":" | Observaciones: "+p.getObservaciones());
        var pasos=transiciones(em,p.getIdProcedimiento());
        for(var paso:pasos)obs+="\n"+paso.resumen();
        if(eventos.isEmpty()) em.persist(new HistoriaEvento(p.getMascota(),pasos.isEmpty()?LocalDateTime.of(p.getFechaIngreso(),p.getHora()):pasos.get(0).getFechaHora(),"PROCEDIMIENTO",p.getUsuarioAtiende(),resumen,obs,"procedimiento",p.getIdProcedimiento()));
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