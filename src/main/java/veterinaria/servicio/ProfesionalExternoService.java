package veterinaria.servicio;

import java.util.List;
import java.util.Objects;
import javax.persistence.EntityManager;
import veterinaria.entidad.ProfesionalExterno;
import veterinaria.persistencia.JPAUtil;
import veterinaria.persistencia.ProfesionalExternoDAO;
import veterinaria.util.SesionUsuario;

public class ProfesionalExternoService {
    private final ProfesionalExternoDAO dao=new ProfesionalExternoDAO();
    private void exigirAdministrador(){
        var sesion=SesionUsuario.getInstancia();
        if(sesion.getUsuario()==null || !sesion.isAdministrador())throw new SecurityException("Solo el administrador puede gestionar profesionales externos.");
    }
    public List<ProfesionalExterno> listar(){exigirAdministrador();return dao.listar();}
    public List<ProfesionalExterno> listarAnestesiologos(){
        if(SesionUsuario.getInstancia().getUsuario()==null)throw new SecurityException("Se requiere una sesión activa.");
        return dao.listar().stream().filter(p->p.isActivo()&&p.esAnestesiologo()).toList();
    }
    public static ProfesionalExterno validarAnestesiologo(EntityManager em,Integer id,String cirujano){
        var p=new ProfesionalExternoDAO().buscarBloqueado(em,id);
        if(p==null||!p.isActivo()||!p.esAnestesiologo())throw new IllegalArgumentException("Seleccione un anestesiólogo externo activo registrado en Configuración.");
        // Comparar nombre solo como control adicional; el vínculo real utiliza la clave primaria.
        String n=normalizar(cirujano);
        if(n.equals(normalizar(p.getNombreCompleto())) || n.equals(normalizar(p.getApellido()+" "+p.getNombre())))
            throw new IllegalArgumentException("El cirujano y el anestesiólogo deben ser personas diferentes.");
        return p;
    }
    private static String normalizar(String s){
        return java.text.Normalizer.normalize(Objects.toString(s,""),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","")
            .toLowerCase(java.util.Locale.ROOT).replaceAll("^dr(a)?\\.?\\s+","").strip();
    }
    private static String campo(String valor,int max,boolean obligatorio,String etiqueta){
        String v=Objects.toString(valor,"").strip();
        if(v.isEmpty()){if(obligatorio)throw new IllegalArgumentException("Complete "+etiqueta+".");return null;}
        if(v.length()>max)throw new IllegalArgumentException(etiqueta+" supera "+max+" caracteres.");
        return v;
    }
    private static String resumen(ProfesionalExterno p){
        return p.getNombreCompleto()+" | Matrícula: "+p.getMatricula()+" | Especialidad: "+p.getEspecialidad()+" | Activo: "+p.isActivo()
            +" | DNI: "+Objects.toString(p.getDni(),"—")+" | Teléfono: "+Objects.toString(p.getTelefono(),"—")+" | Correo: "+Objects.toString(p.getCorreoElectronico(),"—");
    }
    public void guardar(Integer id,ProfesionalExterno datos){
        exigirAdministrador();
        String nombre=campo(datos.getNombre(),100,true,"nombre"),apellido=campo(datos.getApellido(),100,true,"apellido");
        String dni=campo(datos.getDni(),15,false,"DNI");
        if(dni!=null){dni=dni.replace(".","").replace(" ","");if(!dni.matches("[0-9]{1,15}"))throw new IllegalArgumentException("Ingrese un DNI numérico válido.");}
        String matricula=campo(datos.getMatricula(),50,true,"matrícula");
        String especialidad=campo(datos.getEspecialidad(),100,true,"especialidad");
        String telefono=campo(datos.getTelefono(),50,false,"teléfono"),correo=campo(datos.getCorreoElectronico(),150,false,"correo");
        if(correo!=null&&!correo.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))throw new IllegalArgumentException("Ingrese un correo electrónico válido.");
        var em=JPAUtil.getEntityManager();
        try{
            em.getTransaction().begin();
            var p=id==null?new ProfesionalExterno():dao.buscarBloqueado(em,id);
            if(p==null)throw new IllegalArgumentException("No se encontró el profesional.");
            if(dao.existeDni(em,dni,id))throw new IllegalArgumentException("Ya existe un profesional con ese DNI.");
            String antes=id==null?null:resumen(p);
            p.setNombre(nombre);p.setApellido(apellido);p.setDni(dni);p.setMatricula(matricula);p.setEspecialidad(especialidad);p.setTelefono(telefono);p.setCorreoElectronico(correo);
            if(id==null)em.persist(p);
            em.flush();
            AuditoriaService.registrarEnTransaccion(em,id==null?"CREATE":"UPDATE","ProfesionalExterno",p.getIdProfesionalExterno(),"Profesionales externos","Registro de profesional externo",antes,resumen(p));
            em.getTransaction().commit();
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }
    public void cambiarEstado(Integer id,boolean activo){
        exigirAdministrador();
        var em=JPAUtil.getEntityManager();
        try{
            em.getTransaction().begin();var p=dao.buscarBloqueado(em,id);
            if(p==null)throw new IllegalArgumentException("No se encontró el profesional.");
            String antes=resumen(p);p.setActivo(activo);
            AuditoriaService.registrarEnTransaccion(em,activo?"ACTIVAR":"DESACTIVAR","ProfesionalExterno",id,"Profesionales externos","Cambio de estado",antes,resumen(p));
            em.getTransaction().commit();
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }
}
