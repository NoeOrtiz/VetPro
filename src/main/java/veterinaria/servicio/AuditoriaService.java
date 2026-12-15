package veterinaria.servicio;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import veterinaria.entidad.Auditoria;
import veterinaria.entidad.Usuario;
import veterinaria.persistencia.AuditoriaDAO;
import veterinaria.util.SesionUsuario;

public class AuditoriaService {

    public static final String RESULT_OK = "OK";
    public static final String RESULT_ERROR = "ERROR";

    private final AuditoriaDAO auditoriaDAO = new AuditoriaDAO();

    /** Registro de negocio dentro de la misma transacción. */
    public static void registrarEnTransaccion(javax.persistence.EntityManager em, String accion,
            String entidad, Integer id, String modulo, String descripcion, String antes, String despues) {
        registrarOperacion(em,SesionUsuario.getInstancia().getUsuario(),accion,entidad,
                id==null?null:id.longValue(),modulo,descripcion,antes,despues);
    }

    /** Auditoría atómica con el actor explícito de la operación financiera. */
    public static void registrarOperacion(javax.persistence.EntityManager em, Usuario actor, String accion,
            String entidad, Long id, String modulo, String descripcion, String antes, String despues) {
        if(actor==null || actor.getIdUsuario()==null) throw new SecurityException("La operación requiere un usuario autenticado.");
        Auditoria a=new Auditoria();
        a.setUsuario(em.getReference(Usuario.class,actor.getIdUsuario()));
        a.setFechaHora(LocalDateTime.now());a.setAccion(accion);a.setEntidad(entidad);
        a.setEntidadId(id);a.setModulo(modulo);a.setDescripcion(descripcion);
        a.setResultado(RESULT_OK);a.setDatosAntes(antes);a.setDatosDespues(despues);
        em.persist(a);
    }

    public void registrar(String accion, String entidad, Long entidadId, String modulo,
            String descripcion, String resultado,
            String datosAntes, String datosDespues, String errorDetalle) {

        Usuario usuario = SesionUsuario.getInstancia().getUsuario();
        if (usuario == null) {
            return;
        }

        try {
            Auditoria a = new Auditoria();
            a.setFechaHora(LocalDateTime.now());
            a.setUsuario(usuario);
            a.setAccion(accion);
            a.setEntidad(entidad);
            a.setEntidadId(entidadId);
            a.setModulo(modulo);
            a.setDescripcion(descripcion);
            a.setResultado(resultado != null ? resultado : RESULT_OK);
            a.setDatosAntes(datosAntes);
            a.setDatosDespues(datosDespues);
            a.setErrorDetalle(errorDetalle);

            auditoriaDAO.guardar(a);
        } catch (Exception ex) {
            System.err.println("[AUDITORIA] No se pudo registrar evento: " + ex.getMessage());
        }
    }

    // NUEVO MÉTODO: Permite guardar una auditoría asignándole un usuario específico (ideal para logins fallidos)
    public void registrarConUsuario(Usuario usuarioEspecifico, String accion, String entidad, Long entidadId, String modulo,
            String descripcion, String resultado,
            String datosAntes, String datosDespues, String errorDetalle) {
        try {
            Auditoria a = new Auditoria();
            a.setFechaHora(LocalDateTime.now());
            a.setUsuario(usuarioEspecifico); // Si pasamos un usuario existente, se guarda acá y aparece en la tabla
            a.setAccion(accion);
            a.setEntidad(entidad);
            a.setEntidadId(entidadId);
            a.setModulo(modulo);
            a.setDescripcion(descripcion);
            a.setResultado(resultado != null ? resultado : RESULT_OK);
            a.setDatosAntes(datosAntes);
            a.setDatosDespues(datosDespues);
            a.setErrorDetalle(errorDetalle);

            auditoriaDAO.guardar(a);
        } catch (Exception ex) {
            System.err.println("[AUDITORIA] No se pudo registrar evento con usuario específico: " + ex.getMessage());
        }
    }

    public void registrarSinSesion(String accion, String entidad, Long entidadId, String modulo,
            String descripcion, String resultado,
            String datosAntes, String datosDespues, String errorDetalle) {
        try {
            Auditoria a = new Auditoria();
            a.setFechaHora(LocalDateTime.now());
            a.setUsuario(null);
            a.setAccion(accion);
            a.setEntidad(entidad);
            a.setEntidadId(entidadId);
            a.setModulo(modulo);
            a.setDescripcion(descripcion);
            a.setResultado(resultado != null ? resultado : RESULT_OK);
            a.setDatosAntes(datosAntes);
            a.setDatosDespues(datosDespues);
            a.setErrorDetalle(errorDetalle);

            auditoriaDAO.guardar(a);
        } catch (Exception ex) {
            System.err.println("[AUDITORIA] No se pudo registrar evento (sin sesión): " + ex.getMessage());
        }
    }

    public AuditoriaDAO.OpcionesFiltro opcionesFiltro() {
        return auditoriaDAO.opcionesFiltro();
    }

    public List<Auditoria> buscar(Date desde, Date hasta, Integer usuarioId, String accion, String entidad) {
        return buscar(desde, hasta, usuarioId, accion, entidad, null);
    }

    public List<Auditoria> buscar(Date desde, Date hasta, Integer usuarioId, String accion, String entidad, String resultado) {
        return buscarCodigos(desde,hasta,usuarioId,
                accion==null || accion.isBlank() ? List.of() : List.of(accion.trim()),
                entidad==null || entidad.isBlank() ? List.of() : List.of(entidad.trim()),resultado);
    }

    public List<Auditoria> buscarCodigos(Date desde, Date hasta, Integer usuarioId,
            List<String> acciones, List<String> entidades, String resultado) {
        java.time.LocalDateTime desdeLDT = null;
        java.time.LocalDateTime hastaLDT = null;

        if (desde != null) {
            desdeLDT = desde.toInstant()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDate()
                    .atStartOfDay();
        }

        if (hasta != null) {
            hastaLDT = hasta.toInstant()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDate()
                    .atTime(java.time.LocalTime.MAX);
        }

        return auditoriaDAO.buscarCodigos(desdeLDT, hastaLDT, usuarioId, acciones, entidades, resultado);
    }

    public Auditoria obtenerPorId(Long id) {
        return auditoriaDAO.obtenerPorId(id);
    }
}
