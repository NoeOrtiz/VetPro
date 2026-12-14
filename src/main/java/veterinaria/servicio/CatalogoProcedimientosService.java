package veterinaria.servicio;

import java.util.*;
import javax.persistence.EntityManager;
import veterinaria.entidad.Configuracion;
import veterinaria.persistencia.JPAUtil;
import veterinaria.util.SesionUsuario;

/** Catálogo por nombre estable. Configuración no altera las prestaciones registradas. */
public final class CatalogoProcedimientosService {
    private static final String PREFIJO="TIPO_PROCEDIMIENTO_";
    private CatalogoProcedimientosService(){}
    public record Tipo(String nombre,int minutos,boolean quirurgico,boolean anestesia,boolean activo){}
    private static List<Tipo> iniciales(){return List.of(
        new Tipo("Castración",90,true,true,true),
        new Tipo("Vacunación",30,false,false,true),
        new Tipo("Fluidoterapia",60,false,false,true),
        new Tipo("Extracción de tumores",90,true,true,false),
        new Tipo("Sutura de heridas",60,true,true,false),
        new Tipo("Limpieza dental",60,true,true,false),
        new Tipo("Extracción dental",60,true,true,false),
        new Tipo("Drenaje de abscesos",60,false,false,false),
        new Tipo("Curación de heridas",30,false,false,false),
        new Tipo("Desparasitación",30,false,false,false)
    );}
    private static String clave(String nombre){
        return PREFIJO+java.util.UUID.nameUUIDFromBytes(nombre.strip().toLowerCase(Locale.ROOT).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private static String valor(Tipo t){return t.minutos()+","+t.quirurgico()+","+t.anestesia()+","+t.activo();}
    public static List<Tipo> listar(EntityManager em){
        Map<String,Tipo> tipos=new LinkedHashMap<>();for(var t:iniciales())tipos.put(clave(t.nombre()),t);
        for(var c:em.createQuery("SELECT c FROM Configuracion c WHERE c.clave LIKE :p",Configuracion.class).setParameter("p",PREFIJO+"%").getResultList()){
            String[] v=c.getValor().split(",");
            if(v.length!=4)throw new IllegalStateException("Configuración inválida de tipo de procedimiento.");
            var t=new Tipo(c.getDescripcion(),Integer.parseInt(v[0]),Boolean.parseBoolean(v[1]),Boolean.parseBoolean(v[2]),Boolean.parseBoolean(v[3]));
            tipos.put(c.getClave(),t);
        }
        return tipos.values().stream().sorted(Comparator.comparing(Tipo::nombre,String.CASE_INSENSITIVE_ORDER)).toList();
    }
    public static List<Tipo> listar(){var em=JPAUtil.getEntityManager();try{return listar(em);}finally{em.close();}}
    public static Tipo buscar(EntityManager em,String nombre){return listar(em).stream().filter(t->t.nombre().equalsIgnoreCase(Objects.toString(nombre,"").strip())).findFirst().orElse(null);}
    public static void guardar(Tipo tipo,boolean nuevo){
        var s=SesionUsuario.getInstancia();if(s.getUsuario()==null||!s.isAdministrador())throw new SecurityException("Solo el administrador puede modificar el catálogo.");
        String nombre=Objects.toString(tipo.nombre(),"").strip();
        if(nombre.isEmpty()||nombre.length()>100||nombre.toLowerCase(Locale.ROOT).startsWith("seleccionar")||tipo.minutos()<5||tipo.minutos()>480)
            throw new IllegalArgumentException("Indique nombre (hasta 100 caracteres) y duración de 5 a 480 minutos.");
        Tipo t=new Tipo(nombre,tipo.minutos(),tipo.quirurgico(),tipo.anestesia(),tipo.activo());
        // Anestesia en intervenciones no quirúrgicas requiere circuito clínico específico.
        if(t.anestesia()&&!t.quirurgico())throw new IllegalArgumentException("Para requerir anestesiólogo, habilite el circuito quirúrgico.");
        var em=JPAUtil.getEntityManager();
        try{
            em.getTransaction().begin();
            em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('HOSPITALIZACION_MUTEX','1','Control transaccional de ingresos') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
            var existente=buscar(em,nombre);
            if(nuevo&&existente!=null)throw new IllegalArgumentException("Ya existe ese tipo de procedimiento.");
            String k=clave(nombre);
            var c=em.createQuery("SELECT c FROM Configuracion c WHERE c.clave=:k",Configuracion.class).setParameter("k",k).getResultStream().findFirst().orElse(null);
            if(c==null){c=new Configuracion(null,k,valor(t),nombre);em.persist(c);}else c.setValor(valor(t));
            em.flush();AuditoriaService.registrarEnTransaccion(em,nuevo?"CREATE":"UPDATE","Configuracion",c.getIdConfiguracion(),"Procedimientos","Tipo: "+nombre,existente==null?null:valor(existente),valor(t));
            em.getTransaction().commit();ConfiguracionService.invalidateCache();
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }
}
