package veterinaria.servicio;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.util.SesionUsuario;
import javax.persistence.TypedQuery;
import veterinaria.entidad.AgendaSlot;
import veterinaria.entidad.HistoriaEvento;
import veterinaria.entidad.Laboratorio;
import veterinaria.persistencia.AgendaSlotDAO;
import veterinaria.persistencia.LaboratorioDAO;
import veterinaria.persistencia.JPAUtil;
import veterinaria.util.Constantes;
import veterinaria.util.enums.EstadoLaboratorio;

public class LaboratorioService {

    private final AgendaSlotDAO slotDAO = new AgendaSlotDAO();
    private final LaboratorioDAO laboratorioDAO = new LaboratorioDAO();

    private static String resumenAuditoria(Laboratorio l) {
        return "Estado: "+l.getEstado()+" | Extracción: "+l.getFechaExtraccion()+" "+l.getHoraExtraccion()
                +" | Profesional ID: "+(l.getVeterinario()==null?"Sin asignar":l.getVeterinario().getIdUsuario())
                +" | Estudio: "+l.getTipoAnalisis()+" | Motivo: "+l.getMotivoExtraccion();
    }
    private static void auditar(EntityManager em,String accion,Laboratorio l,String antes) {
        em.flush();
        AuditoriaService.registrarEnTransaccion(em,accion,"Laboratorio",l.getIdLaboratorio(),"LaboratorioService",
                "Operación de laboratorio",antes,resumenAuditoria(l));
    }

    private boolean autorizado(Laboratorio lab) {
        var s = SesionUsuario.getInstancia();
        return lab != null && s != null && s.getUsuario() != null && s.puede("FormLaboratorio") && s.puede("FormLaboratorio.GUARDAR");
    }

    public boolean esVeterinario() {
        var s = SesionUsuario.getInstancia();
        return s != null && s.esProfesionalVeterinario();
    }

    public boolean puedeGestionarClinica() {
        var s=SesionUsuario.getInstancia();
        return s.puede("FormLaboratorio") && s.puedeOperacionClinica("FormLaboratorio.GUARDAR");
    }
    public boolean esResponsable(Laboratorio lab) {
        var s=SesionUsuario.getInstancia();
        return puedeGestionarClinica() && lab != null && lab.getVeterinario() != null
                && (s.isAdministrador() || java.util.Objects.equals(lab.getVeterinario().getIdUsuario(),s.getUsuario().getIdUsuario()));
    }

    private void liberarSlotAnterior(EntityManager em, Laboratorio lab) {
        if (lab.getSlot() == null) return;
        AgendaSlot anterior = slotDAO.findByIdForUpdate(em, lab.getSlot().getIdSlot());
        lab.setSlot(null);
        if (anterior != null) anterior.setEstadoSlot(AgendaSlot.EstadoSlot.LIBRE);
    }

    private boolean programado(Laboratorio lab) {
        EstadoLaboratorio estado = EstadoLaboratorio.fromEtiqueta(lab.getEstado());
        return estado == EstadoLaboratorio.PENDIENTE || estado == EstadoLaboratorio.CONFIRMADO;
    }

    private boolean estudioValido(Laboratorio lab) {
        if (lab == null || lab.getMascota() == null || lab.getCliente() == null || lab.getMotivoExtraccion() == null || lab.getTipoAnalisis() == null) return false;
        String motivo = lab.getMotivoExtraccion().strip().toLowerCase(java.util.Locale.ROOT);
        return !motivo.isBlank() && !motivo.startsWith("seleccion") && !lab.getTipoAnalisis().isBlank()
                && lab.getMascota().getCliente() != null && java.util.Objects.equals(lab.getCliente().getIdCliente(), lab.getMascota().getCliente().getIdCliente());
    }

    public boolean avanzarEstado(Integer id, EstadoLaboratorio esperado, EstadoLaboratorio destino) {
        return avanzarEstado(id,esperado,destino,null);
    }
    public boolean avanzarEstado(Integer id, EstadoLaboratorio esperado, EstadoLaboratorio destino,Integer profesionalId) {
        if (id == null || esperado == null || destino == null) return false;
        boolean permitido = esperado == EstadoLaboratorio.PENDIENTE && destino == EstadoLaboratorio.CONFIRMADO
                || (esperado == EstadoLaboratorio.PENDIENTE || esperado == EstadoLaboratorio.CONFIRMADO) && destino == EstadoLaboratorio.EN_EXTRACCION
                || esperado == EstadoLaboratorio.EN_EXTRACCION && destino == EstadoLaboratorio.PROCESADO
                || esperado == EstadoLaboratorio.PROCESADO && destino == EstadoLaboratorio.ENVIADO
                || esperado == EstadoLaboratorio.ENVIADO && destino == EstadoLaboratorio.RECIBIDO;
        if (!permitido) return false;
        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();
            AgendaLaboratorioService.bloquear(em);
            Laboratorio lab = em.find(Laboratorio.class, id, LockModeType.PESSIMISTIC_WRITE);
            if (!autorizado(lab) || EstadoLaboratorio.fromEtiqueta(lab.getEstado()) != esperado) return false;
            String antes=resumenAuditoria(lab);
            if (destino == EstadoLaboratorio.EN_EXTRACCION) {
                veterinaria.servicio.ValidacionPaciente.noFallecido(em, lab.getMascota().getIdMascota());
                if (!puedeGestionarClinica() || lab.getFechaExtraccion() == null || lab.getFechaExtraccion().isAfter(LocalDate.now())) return false;
                var simultaneas=em.createQuery("SELECT COUNT(l) FROM Laboratorio l WHERE l.mascota.idMascota=:mascota AND l.idLaboratorio<>:id AND l.estado=:estado",Long.class)
                        .setParameter("mascota",lab.getMascota().getIdMascota()).setParameter("id",id)
                        .setParameter("estado",EstadoLaboratorio.EN_EXTRACCION.getEtiqueta()).getSingleResult();
                if(simultaneas>0)throw new IllegalArgumentException("El paciente ya tiene una extracción en curso.");
                var sesion=SesionUsuario.getInstancia();
                Integer idProfesional=esVeterinario()?sesion.getUsuario().getIdUsuario():profesionalId;
                if(idProfesional==null)return false;
                var profesional=em.find(veterinaria.entidad.Usuario.class,idProfesional,LockModeType.PESSIMISTIC_WRITE);
                if(profesional==null || !profesional.isActivo() || !profesional.isProfesionalVeterinario())return false;
                long ocupadas = em.createQuery("SELECT COUNT(l) FROM Laboratorio l WHERE l.veterinario.idUsuario = :id AND l.estado = :estado", Long.class)
                        .setParameter("id", profesional.getIdUsuario()).setParameter("estado", EstadoLaboratorio.EN_EXTRACCION.getEtiqueta()).getSingleResult();
                if (ocupadas > 0) return false;
                long enCurso = em.createQuery("SELECT COUNT(l) FROM Laboratorio l WHERE l.estado = :estado", Long.class)
                        .setParameter("estado", EstadoLaboratorio.EN_EXTRACCION.getEtiqueta()).getSingleResult();
                if (enCurso >= AgendaLaboratorioService.capacidad(em)) return false;
                liberarSlotAnterior(em, lab);
                lab.setVeterinario(em.getReference(veterinaria.entidad.Usuario.class, profesional.getIdUsuario()));
                lab.setUsuarioAtiende(profesional.getPersona()==null?profesional.getNombreUsuario():profesional.getPersona().getNombre()+" "+profesional.getPersona().getApellido());
            }
            if (destino == EstadoLaboratorio.PROCESADO && !esResponsable(lab)) return false;
            if (destino == EstadoLaboratorio.ENVIADO) lab.setFechaEnvio(LocalDate.now());
            if (destino == EstadoLaboratorio.RECIBIDO) lab.setFechaRecepcion(LocalDate.now());
            lab.setEstado(destino.getEtiqueta());
            auditar(em,"CAMBIAR_ESTADO",lab,antes);
            em.getTransaction().commit();
            return true;
        } finally {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.close();
        }
    }

    public static void validarEstudioActivo(EntityManager em,Integer mascota,String estudio,Integer excluir) {
        if(mascota==null || estudio==null || estudio.isBlank())throw new IllegalArgumentException("Seleccione paciente y estudio.");
        veterinaria.servicio.ValidacionPaciente.noFallecido(em, mascota);
        var lista=em.createQuery("SELECT l FROM Laboratorio l WHERE l.mascota.idMascota=:mascota",Laboratorio.class)
                .setParameter("mascota",mascota).getResultList();
        for(var otro:lista){
            if(java.util.Objects.equals(otro.getIdLaboratorio(),excluir))continue;
            var estado=EstadoLaboratorio.fromEtiqueta(otro.getEstado());
            if(estado==EstadoLaboratorio.COMPLETADO || estado==EstadoLaboratorio.CANCELADO)continue;
            if(otro.getTipoAnalisis()!=null && otro.getTipoAnalisis().strip().equalsIgnoreCase(estudio.strip()))
                throw new IllegalArgumentException("El paciente ya tiene el estudio "+otro.getTipoAnalisis()+" activo (N.º "+otro.getIdLaboratorio()+", "+otro.getEstado()+"). Utilice el pedido existente.");
        }
    }

    public boolean reservarExtraccion(Laboratorio lab, LocalDate dia, LocalTime hora) {
        return guardarReserva(lab, dia, hora, true);
    }

    public boolean actualizarExtraccionReasignandoSlot(Laboratorio lab, LocalDate dia, LocalTime hora) {
        return guardarReserva(lab, dia, hora, false);
    }

    private boolean guardarReserva(Laboratorio lab, LocalDate dia, LocalTime hora, boolean alta) {
        if (!estudioValido(lab) || !autorizado(lab) || dia == null || hora == null) return false;
        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();
            AgendaLaboratorioService.bloquear(em);
            Laboratorio pedido = alta ? lab : em.find(Laboratorio.class, lab.getIdLaboratorio(), LockModeType.PESSIMISTIC_WRITE);
            if (!autorizado(pedido) || (!alta && !programado(pedido))) return false;
            if (!alta && (!java.util.Objects.equals(pedido.getFechaExtraccion(), lab.getFechaExtraccion())
                    || !java.util.Objects.equals(pedido.getHoraExtraccion(), lab.getHoraExtraccion()))) return false;
            validarEstudioActivo(em,pedido.getMascota().getIdMascota(),lab.getTipoAnalisis(),alta?null:pedido.getIdLaboratorio());
            String antes=alta?null:resumenAuditoria(pedido);
            boolean cambio = alta || !java.util.Objects.equals(pedido.getFechaExtraccion(), dia)
                    || !java.util.Objects.equals(pedido.getHoraExtraccion(), hora);
            if (cambio && !AgendaLaboratorioService.disponible(em, dia, hora, pedido.getIdLaboratorio())) return false;
            if (!alta) liberarSlotAnterior(em, pedido);
            pedido.setSlot(null);
            pedido.setVeterinario(null);
            pedido.setUsuarioAtiende(null);
            pedido.setFechaExtraccion(dia);
            pedido.setHoraExtraccion(hora);
            if (cambio) pedido.setEstado(EstadoLaboratorio.PENDIENTE.getEtiqueta());
            pedido.setMotivoExtraccion(lab.getMotivoExtraccion());
            pedido.setTipoAnalisis(lab.getTipoAnalisis());
            if (alta) em.persist(pedido);
            auditar(em,alta?"CREATE":"UPDATE",pedido,antes);
            em.getTransaction().commit();
            return true;
        } finally {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.close();
        }
    }

    public boolean cancelarExtraccion(Integer idLaboratorio) {
        if (idLaboratorio == null || !SesionUsuario.getInstancia().puede("FormLaboratorio.ELIMINAR")) return false;
        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();

            AgendaLaboratorioService.bloquear(em);
            Laboratorio managed = em.find(Laboratorio.class, idLaboratorio, LockModeType.PESSIMISTIC_WRITE);
            if (!autorizado(managed) || !(programado(managed) || (esResponsable(managed) && (EstadoLaboratorio.PROCESADO.getEtiqueta().equalsIgnoreCase(managed.getEstado()) || EstadoLaboratorio.EN_EXTRACCION.getEtiqueta().equalsIgnoreCase(managed.getEstado()))))) {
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

            String antes=resumenAuditoria(managed);
            managed.setEstado(EstadoLaboratorio.CANCELADO.getEtiqueta());
            em.merge(managed);
            auditar(em,"CANCELAR",managed,antes);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public boolean completarExtraccion(Integer idLaboratorio, String informeFinal, String usuarioAtiende) {
        if (idLaboratorio == null || informeFinal == null || informeFinal.isBlank()) return false;

        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();

            Laboratorio managed = em.find(Laboratorio.class, idLaboratorio, LockModeType.PESSIMISTIC_WRITE);
            if (!autorizado(managed) || !esResponsable(managed) || !EstadoLaboratorio.RECIBIDO.getEtiqueta().equalsIgnoreCase(managed.getEstado())) {
                em.getTransaction().rollback();
                return false;
            }

            String antes=resumenAuditoria(managed);
            if (informeFinal != null) {
                managed.setDiagnostico(informeFinal);
            }
            // Conservar al profesional responsable; el operador se registra en auditoría.

            if (managed.getSlot() != null) {
                AgendaSlot slot = slotDAO.findByIdForUpdate(em, managed.getSlot().getIdSlot());
                if (slot != null) {
                    slot.setEstadoSlot(AgendaSlot.EstadoSlot.LIBRE);
                    em.merge(slot);
                }
                managed.setSlot(null);
            }

            managed.setEstado(EstadoLaboratorio.COMPLETADO.getEtiqueta());
            em.merge(managed);

            registrarHistoriaEventoLaboratorioSiCorresponde(em, managed);
            auditar(em,"COMPLETAR_INFORME",managed,antes);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    private void registrarHistoriaEventoLaboratorioSiCorresponde(EntityManager em, Laboratorio lab) {
        if (em == null || lab == null) {
            return;
        }
        if (lab.getIdLaboratorio() == null) {
            return;
        }
        if (lab.getMascota() == null) {
            return;
        }

        String estado = safe(lab.getEstado()).trim();
        boolean completado
                = estado.equalsIgnoreCase("COMPLETADO")
                || estado.equalsIgnoreCase(safe(EstadoLaboratorio.COMPLETADO.getEtiqueta()).trim());

        if (!completado) {
            return;
        }

        try {
            Long c = em.createQuery(
                    "SELECT COUNT(h) FROM HistoriaEvento h WHERE h.refTabla = :refTabla AND h.refId = :refId",
                    Long.class
            )
                    .setParameter("refTabla", "laboratorio")
                    .setParameter("refId", lab.getIdLaboratorio())
                    .getSingleResult();

            if (c != null && c > 0) {
                return;
            }
        } catch (Exception ignore) {
        }

        LocalDateTime dt = LocalDateTime.now();
        String tipoAnalisis = safe(lab.getTipoAnalisis());
        String motivo = safe(lab.getMotivoExtraccion());
        String resumen = (tipoAnalisis + " - " + motivo).trim();
        if (resumen.isEmpty() || resumen.isBlank()) {
            resumen = "Laboratorio";
        }

        HistoriaEvento evento = new HistoriaEvento(
                lab.getMascota(),
                dt,
                "LABORATORIO",
                safe(lab.getUsuarioAtiende()),
                resumen,
                safe(lab.getDiagnostico()),
                "laboratorio",
                lab.getIdLaboratorio()
        );

        try {
            em.persist(evento);
        } catch (Exception e) {
        }
    }

    private String safe(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private String safe(String s) {
        return (s == null) ? "" : s;
    }
}
