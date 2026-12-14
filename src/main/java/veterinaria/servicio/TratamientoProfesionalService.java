package veterinaria.servicio;
import veterinaria.entidad.*;
import veterinaria.persistencia.JPAUtil;
import veterinaria.util.SesionUsuario;
import java.util.Objects;

public final class TratamientoProfesionalService {
    private TratamientoProfesionalService(){}
    private static String clave(boolean externo,Integer id){return "TRATAMIENTO_"+(externo?"EXTERNO_":"USUARIO_")+id;}
    public static String obtener(boolean externo,Integer id){
        if(id==null)return "";
        String t=new ConfiguracionService().getString(clave(externo,id),"");
        return "Dr.".equals(t)||"Dra.".equals(t)?t:"";
    }
    private static String nombre(String tratamiento,String base){
        String limpio=Objects.toString(base,"").strip();
        if(tratamiento.isBlank()||limpio.matches("(?i)^dra?\\.?\\s+.*"))return limpio;
        return tratamiento+" "+limpio;
    }
    public static String nombreInterno(Usuario u,String base){return nombre(obtener(false,u.getIdUsuario()),base);}
    public static String nombreExterno(ProfesionalExterno p){return nombre(obtener(true,p.getIdProfesionalExterno()),p.getNombreCompleto());}
    public static void guardar(boolean externo,Integer id,String tratamiento){
        var s=SesionUsuario.getInstancia();
        if(s.getUsuario()==null||!s.isAdministrador())throw new SecurityException("Solo el administrador puede configurar tratamientos.");
        if(id==null||!(tratamiento.isEmpty()||"Dr.".equals(tratamiento)||"Dra.".equals(tratamiento)))throw new IllegalArgumentException("Tratamiento inválido.");
        var em=JPAUtil.getEntityManager();
        try{
            em.getTransaction().begin();
            if(externo){if(em.find(ProfesionalExterno.class,id)==null)throw new IllegalArgumentException("Profesional no encontrado.");}
            else{var u=em.find(Usuario.class,id);if(u==null||!u.isProfesionalVeterinario())throw new IllegalArgumentException("Veterinario no encontrado.");}
            String k=clave(externo,id);
            var c=em.createQuery("SELECT c FROM Configuracion c WHERE c.clave=:k",Configuracion.class).setParameter("k",k).getResultStream().findFirst().orElse(null);
            String antes=c==null?null:c.getValor();
            if(c==null){c=new Configuracion(null,k,tratamiento,"Tratamiento profesional elegido");em.persist(c);}else c.setValor(tratamiento);
            em.flush();AuditoriaService.registrarEnTransaccion(em,"UPDATE","Configuracion",c.getIdConfiguracion(),"Profesionales","Tratamiento profesional",antes,tratamiento);
            em.getTransaction().commit();ConfiguracionService.invalidateCache();
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }
}
