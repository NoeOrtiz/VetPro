package veterinaria.servicio;

import java.util.*;
import java.text.Normalizer;
import javax.persistence.EntityManager;
import veterinaria.entidad.Configuracion;
import veterinaria.util.SesionUsuario;

/** Catálogo compartido en MySQL, usando la tabla configuracion existente.
 * La clave es estable; los movimientos conservan el nombre vigente al registrarlos.
 */
public final class CatalogoGastosService {
    private static final String PREFIJO="GASTO_CAT_V1:";
    private static final String MUTEX="GASTO_CATALOGO_MUTEX";
    private static final TxRunner TX=new TxRunner();
    private CatalogoGastosService(){}

    public record Categoria(String codigo,String nombre,boolean activa){
        @Override public String toString(){return nombre;}
    }
    private static List<Categoria> iniciales(){return List.of(
        new Categoria("SERVICIOS","Servicios",true),
        new Categoria("ALQUILERES","Alquileres",true),
        new Categoria("INSUMOS","Insumos",true),
        new Categoria("MANTENIMIENTO","Mantenimiento",true),
        new Categoria("HONORARIOS","Honorarios",true),
        new Categoria("ADMINISTRATIVOS","Gastos administrativos",true),
        new Categoria("OTROS","Otros",true)
    );}
    public static Categoria inicial(String codigo){
        return iniciales().stream().filter(c->c.codigo().equals(codigo)).findFirst().orElseThrow();
    }
    private static Map<String,Categoria> catalogo(EntityManager em,boolean bloquear){
        Map<String,Categoria> resultado=new LinkedHashMap<>();
        for(var c:iniciales())resultado.put(c.codigo(),c);
        var q=em.createQuery("SELECT c FROM Configuracion c WHERE c.clave LIKE :p",Configuracion.class)
            .setParameter("p",PREFIJO+"%");
        if(bloquear)q.setLockMode(javax.persistence.LockModeType.PESSIMISTIC_WRITE);
        for(var fila:q.getResultList()){
            if(!fila.getClave().startsWith(PREFIJO))continue;
            String codigo=fila.getClave().substring(PREFIJO.length());
            if(!"1".equals(fila.getValor())&&!"0".equals(fila.getValor()))
                throw new IllegalStateException("Estado inválido de categoría de gasto.");
            resultado.put(codigo,new Categoria(codigo,fila.getDescripcion(),"1".equals(fila.getValor())));
        }
        return resultado;
    }
    public static List<Categoria> listar(){
        return TX.runInTx(em->catalogo(em,false).values().stream()
            .sorted(Comparator.comparing(Categoria::nombre,String.CASE_INSENSITIVE_ORDER)).toList());
    }
    public static List<Categoria> activas(){return listar().stream().filter(Categoria::activa).toList();}
    private static void bloquearCatalogo(EntityManager em){
        em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('"+MUTEX+"','1','Control transaccional del catálogo de gastos') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
    }
    public static void validarActiva(EntityManager em,Categoria seleccion){
        if(seleccion==null)throw new IllegalArgumentException("Seleccioná una categoría.");
        bloquearCatalogo(em);
        Categoria vigente=catalogo(em,true).get(seleccion.codigo());
        if(vigente==null||!vigente.activa()||!vigente.equals(seleccion))
            throw new IllegalStateException("La categoría cambió o está inactiva. Cerrá el formulario y seleccioná una categoría vigente.");
    }
    static String normalizar(String nombre){
        return Normalizer.normalize(nombre,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);
    }
    public static void guardar(Categoria anterior,String nombre,boolean activa){
        var sesion=SesionUsuario.getInstancia();
        if(sesion.getUsuario()==null||!sesion.getUsuario().isActivo()||!sesion.isAdministrador())
            throw new SecurityException("Solo el administrador puede modificar las categorías.");
        String limpio=Objects.toString(nombre,"").strip().replaceAll("\\s+"," ");
        if(limpio.isEmpty()||limpio.length()>60||limpio.contains("|")||limpio.contains("[")||limpio.contains("]"))
            throw new IllegalArgumentException("Ingresá un nombre de hasta 60 caracteres, sin | ni corchetes.");
        TX.runInTx(em->{
            bloquearCatalogo(em);
            var todos=catalogo(em,true);
            String codigo=anterior==null?UUID.randomUUID().toString():anterior.codigo();
            if(anterior!=null&&!anterior.equals(todos.get(codigo)))
                throw new IllegalStateException("La categoría fue modificada. Actualizá el listado.");
            for(var c:todos.values()){
                if(!c.codigo().equals(codigo)&&normalizar(c.nombre()).equals(normalizar(limpio)))
                    throw new IllegalArgumentException("Ya existe una categoría con ese nombre, incluso si está inactiva.");
            }
            if(!activa&&todos.values().stream().noneMatch(c->!c.codigo().equals(codigo)&&c.activa()))
                throw new IllegalArgumentException("Debe quedar al menos una categoría activa.");
            Categoria nueva=new Categoria(codigo,limpio,activa);
            if(nueva.equals(anterior))return null;
            String clave=PREFIJO+codigo;
            var fila=em.createQuery("SELECT c FROM Configuracion c WHERE c.clave=:clave",Configuracion.class)
                .setParameter("clave",clave).getResultStream().findFirst().orElse(null);
            if(fila==null){fila=new Configuracion(null,clave,activa?"1":"0",limpio);em.persist(fila);}
            else{fila.setValor(activa?"1":"0");fila.setDescripcion(limpio);}
            em.flush();
            String accion=anterior==null?"CREATE":"UPDATE";
            AuditoriaService.registrarEnTransaccion(em,accion,"Configuracion",fila.getIdConfiguracion(),
                "Categorías de gastos","Categoría: "+limpio,detalle(anterior),detalle(nueva));
            return null;
        },ConfiguracionService::invalidateCache);
    }
    private static String detalle(Categoria c){
        return c==null?null:"Nombre: "+c.nombre()+" | Estado: "+(c.activa()?"Activa":"Inactiva");
    }
}
