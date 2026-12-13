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

    private boolean autorizado(Laboratorio lab) {
        var sesion = SesionUsuario.getInstancia();
        if (sesion == null || sesion.getUsuario() == null || lab == null || !sesion.puede("FormLaboratorio.GUARDAR")) return false;
        if (sesion.getRol() != null && "Administrador".equalsIgnoreCase(sesion.getRol().getNombreRol())) return true;
        if (lab.getVeterinario() != null && java.util.Objects.equals(sesion.getUsuario().getIdUsuario(), lab.getVeterinario().getIdUsuario())) return true;
        return lab.getUsuarioGestion() != null && lab.getUsuarioGestion().equalsIgnoreCase(sesion.getNombreApellido());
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
        if (id == null || esperado == null || destino == null) return false;
        boolean permitido = esperado == EstadoLaboratorio.PENDIENTE && destino == EstadoLaboratorio.CONFIRMADO
                || (esperado == EstadoLaboratorio.PENDIENTE || esperado == EstadoLaboratorio.CONFIRMADO) && destino == EstadoLaboratorio.PROCESADO
                || esperado == EstadoLaboratorio.PROCESADO && destino == EstadoLaboratorio.ENVIADO
                || esperado == EstadoLaboratorio.ENVIADO && destino == EstadoLaboratorio.RECIBIDO;
        if (!permitido) return false;
        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();
            Laboratorio lab = em.find(Laboratorio.class, id, LockModeType.PESSIMISTIC_WRITE);
            if (!autorizado(lab) || EstadoLaboratorio.fromEtiqueta(lab.getEstado()) != esperado) return false;
            if (programado(lab)) {
                if (lab.getSlot() == null) return false;
                AgendaSlot slot = slotDAO.findByIdForUpdate(em, lab.getSlot().getIdSlot());
                if (slot == null || slot.getEstadoSlot() != AgendaSlot.EstadoSlot.RESERVADO) return false;
                if (destino == EstadoLaboratorio.PROCESADO && slot.getFecha().isAfter(LocalDate.now())) return false;
            }
            if (destino == EstadoLaboratorio.ENVIADO) lab.setFechaEnvio(LocalDate.now());
            if (destino == EstadoLaboratorio.RECIBIDO) lab.setFechaRecepcion(LocalDate.now());
            lab.setEstado(destino.getEtiqueta());
            em.getTransaction().commit();
            return true;
        } finally {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            em.close();
        }
    }

    public boolean reservarExtraccion(Laboratorio lab, Long idSlot) {
        if (!estudioValido(lab) || idSlot == null || !autorizado(lab)) return false;

        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();

            AgendaSlot slot = slotDAO.findByIdForUpdate(em, idSlot);
            if (slot == null || slot.getEstadoSlot() != AgendaSlot.EstadoSlot.LIBRE || slot.getFecha().isBefore(LocalDate.now())) {
                em.getTransaction().rollback();
                return false;
            }

            

Laboratorio existente = laboratorioDAO.buscarPorSlotId(em, idSlot);
if (existente != null) {
    em.getTransaction().rollback();
    return false;
}
slot.setEstadoSlot(AgendaSlot.EstadoSlot.RESERVADO);
            em.merge(slot);

            lab.setSlot(slot);
            lab.setFechaExtraccion(slot.getFecha());
            lab.setHoraExtraccion(slot.getHoraInicio());
            lab.setVeterinario(slot.getVeterinario());

            if (lab.getEstado() == null || lab.getEstado().isBlank()) {
                lab.setEstado(EstadoLaboratorio.PENDIENTE.getEtiqueta());
            }

            em.persist(lab);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public boolean actualizarExtraccionReasignandoSlot(Laboratorio lab, Long idNuevoSlot) {
        if (!estudioValido(lab) || lab.getIdLaboratorio() == null || idNuevoSlot == null) return false;

        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();

            Laboratorio managed = em.find(Laboratorio.class, lab.getIdLaboratorio(), LockModeType.PESSIMISTIC_WRITE);
            if (!autorizado(managed) || !programado(managed) || !java.util.Objects.equals(managed.getSlot() == null ? null : managed.getSlot().getIdSlot(), lab.getSlot() == null ? null : lab.getSlot().getIdSlot())) {
                em.getTransaction().rollback();
                return false;
            }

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
            if (nuevo == null || (cambio && (nuevo.getEstadoSlot() != AgendaSlot.EstadoSlot.LIBRE || nuevo.getFecha().isBefore(LocalDate.now()))) || (!cambio && nuevo.getEstadoSlot() != AgendaSlot.EstadoSlot.RESERVADO)) {
                em.getTransaction().rollback();
                return false;
            }
            nuevo.setEstadoSlot(AgendaSlot.EstadoSlot.RESERVADO);
            em.merge(nuevo);

            if (cambio) managed.setEstado(EstadoLaboratorio.PENDIENTE.getEtiqueta());
            managed.setSlot(nuevo);
            managed.setFechaExtraccion(nuevo.getFecha());
            managed.setHoraExtraccion(nuevo.getHoraInicio());
            managed.setVeterinario(nuevo.getVeterinario());

            managed.setMascota(lab.getMascota());
            managed.setCliente(lab.getCliente());
            managed.setMotivoExtraccion(lab.getMotivoExtraccion());
            managed.setTipoAnalisis(lab.getTipoAnalisis());
            managed.setDiagnostico(lab.getDiagnostico());
            // Conservar el responsable original del pedido.

            em.merge(managed);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    public boolean cancelarExtraccion(Integer idLaboratorio) {
        if (idLaboratorio == null) return false;
        EntityManager em = JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();

            Laboratorio managed = em.find(Laboratorio.class, idLaboratorio, LockModeType.PESSIMISTIC_WRITE);
            if (!autorizado(managed) || !(programado(managed) || EstadoLaboratorio.PROCESADO.getEtiqueta().equalsIgnoreCase(managed.getEstado()))) {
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

            managed.setEstado(EstadoLaboratorio.CANCELADO.getEtiqueta());
            em.merge(managed);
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
            if (!autorizado(managed) || !EstadoLaboratorio.RECIBIDO.getEtiqueta().equalsIgnoreCase(managed.getEstado())) {
                em.getTransaction().rollback();
                return false;
            }

            if (informeFinal != null) {
                managed.setDiagnostico(informeFinal);
            }
            if (usuarioAtiende != null && !usuarioAtiende.isBlank()) {
                managed.setUsuarioAtiende(usuarioAtiende);
            }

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
