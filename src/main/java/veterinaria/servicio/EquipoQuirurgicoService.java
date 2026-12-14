package veterinaria.servicio;

import java.util.*;
import javax.persistence.EntityManager;
import veterinaria.entidad.Configuracion;
import veterinaria.entidad.Usuario;
import veterinaria.persistencia.JPAUtil;
import veterinaria.persistencia.UsuarioDAO;
import veterinaria.persistencia.ProcedimientoDAO;
import veterinaria.util.SesionUsuario;

/** La función de anestesia exige una habilitación explícita de la clínica. */
public final class EquipoQuirurgicoService {
    public static final String CLAVE="PROCEDIMIENTOS_ANESTESIA_USUARIOS";
    private EquipoQuirurgicoService(){}
    private static Set<Integer> ids(String valor) {
        Set<Integer> salida=new LinkedHashSet<>();
        if(valor!=null)for(String token:valor.split(","))try{salida.add(Integer.valueOf(token.strip()));}catch(NumberFormatException ignored){}
        return salida;
    }
    private static Configuracion configuracion(EntityManager em) {
        return em.createQuery("SELECT c FROM Configuracion c WHERE c.clave=:clave",Configuracion.class).setParameter("clave",CLAVE).getResultStream().findFirst().orElse(null);
    }
    public static Set<Integer> habilitados() {
        var em=JPAUtil.getEntityManager();
        try{var c=configuracion(em);return ids(c==null?null:c.getValor());}finally{em.close();}
    }
    public static List<Usuario> anestesiologosActivos() {
        Set<Integer> lista=habilitados();
        return new UsuarioDAO().obtenerUsuariosVeterinarios().stream().filter(u->lista.contains(u.getIdUsuario())).toList();
    }
    public static void validarAnestesia(EntityManager em,String cirujano,String anestesia) {
        var c=configuracion(em);var ids=ids(c==null?null:c.getValor());
        var candidatos=em.createQuery("SELECT u FROM Usuario u LEFT JOIN FETCH u.persona LEFT JOIN FETCH u.rol WHERE u.activo=true",Usuario.class).getResultList().stream()
            .filter(u->u.isProfesionalVeterinario() && ids.contains(u.getIdUsuario()) && ProcedimientoDAO.coincideProfesional(u,anestesia)).toList();
        if(candidatos.size()!=1)throw new IllegalArgumentException("Seleccione un profesional activo habilitado para anestesia en Configuración → Procedimientos.");
        if(ProcedimientoDAO.coincideProfesional(candidatos.get(0),cirujano))
            throw new IllegalArgumentException("El cirujano y el responsable de anestesia deben ser profesionales diferentes.");
    }
    public static void guardar(Set<Integer> seleccion) {
        if(!SesionUsuario.getInstancia().isAdministrador())throw new SecurityException("Solo el administrador puede habilitar profesionales.");
        String valor=seleccion.stream().sorted().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        if(valor.length()>500)throw new IllegalArgumentException("Demasiados profesionales seleccionados.");
        var em=JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('HOSPITALIZACION_MUTEX','1','Control transaccional de ingresos') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
            for(Integer id:seleccion){Usuario u=em.find(Usuario.class,id);if(u==null||!u.isActivo()||!u.isProfesionalVeterinario())throw new IllegalArgumentException("Seleccione únicamente veterinarios activos.");}
            var c=configuracion(em);String antes=c==null?null:c.getValor();
            if(c==null){c=new Configuracion(null,CLAVE,valor,"Profesionales habilitados por la clínica para anestesia");em.persist(c);}else c.setValor(valor);
            em.flush();AuditoriaService.registrarEnTransaccion(em,"UPDATE","Configuracion",c.getIdConfiguracion(),"Procedimientos","Habilitación de responsables de anestesia",antes,valor);
            em.getTransaction().commit();ConfiguracionService.invalidateCache();
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }
}
