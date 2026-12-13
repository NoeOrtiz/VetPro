package veterinaria.servicio;

import java.time.*;
import java.util.*;
import javax.persistence.EntityManager;
import veterinaria.entidad.AgendaSlot;
import veterinaria.entidad.Laboratorio;
import veterinaria.entidad.Configuracion;
import veterinaria.persistencia.JPAUtil;

/** Agenda por servicio. Los horarios de la vista son objetos transitorios, nunca AgendaSlot persistidos. */
public final class AgendaLaboratorioService {
    // MySQL: la fila de configuración actúa como mutex entre todas las instancias.
    static void bloquear(EntityManager em) {
        em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('LABORATORIO_MUTEX','1','Control transaccional interno de agenda') ON DUPLICATE KEY UPDATE valor = valor").executeUpdate();
    }
    private static Map<String,String> configuracion(EntityManager em) {
        Map<String,String> m = new HashMap<>();
        for (Configuracion c : em.createQuery("SELECT c FROM Configuracion c WHERE c.clave LIKE 'LABORATORIO_%'", Configuracion.class).getResultList())
            m.put(c.getClave(), c.getValor());
        return m;
    }
    private static int numero(Map<String,String> m,String k,int def,int min,int max) {
        try { return Math.max(min,Math.min(max,Integer.parseInt(m.getOrDefault(k,String.valueOf(def))))); }
        catch (RuntimeException e) { return def; }
    }
    static int capacidad(EntityManager em) { return numero(configuracion(em),"LABORATORIO_CAPACIDAD",1,1,20); }
    private static int duracion(Map<String,String> m) { return numero(m,"LABORATORIO_DURACION_TURNO_MIN",30,5,480); }
    private static boolean habilitado(Map<String,String> m,LocalDate dia) {
        return Arrays.stream(m.getOrDefault("LABORATORIO_DIAS_HABILITADOS","1,3,5").split(","))
                .map(String::trim).anyMatch(String.valueOf(dia.getDayOfWeek().getValue())::equals);
    }
    public boolean habilitado(LocalDate dia) {
        EntityManager em = JPAUtil.getEntityManager();
        try { return habilitado(configuracion(em),dia); } finally { em.close(); }
    }
    private static List<AgendaSlot> franjas(Map<String,String> m,LocalDate dia) {
        List<AgendaSlot> res = new ArrayList<>();
        if (!habilitado(m,dia) || dia.isBefore(LocalDate.now())) return res;
        int dur = duracion(m);
        for (String[] f : new String[][]{{"MANANA","09:00","11:00"},{"TARDE","17:00","20:00"}}) {
            LocalTime desde = LocalTime.parse(m.getOrDefault("LABORATORIO_"+f[0]+"_DESDE",f[1]));
            LocalTime hasta = LocalTime.parse(m.getOrDefault("LABORATORIO_"+f[0]+"_HASTA",f[2]));
            for (int minuto = desde.toSecondOfDay()/60; minuto+dur <= hasta.toSecondOfDay()/60; minuto+=dur) {
                LocalTime ini=LocalTime.ofSecondOfDay(minuto*60L), fin=ini.plusMinutes(dur);
                if (!dia.equals(LocalDate.now()) || !ini.isBefore(LocalTime.now()))
                    res.add(new AgendaSlot(dia,ini,fin,null,AgendaSlot.EstadoSlot.LIBRE));
            }
        }
        return res;
    }
    private static List<Laboratorio> pedidos(EntityManager em, LocalDate dia) {
        return em.createQuery("SELECT l FROM Laboratorio l WHERE l.fechaExtraccion = :dia AND LOWER(l.estado) <> 'cancelado'",Laboratorio.class)
                .setParameter("dia",dia).getResultList();
    }
    private static long ocupados(List<Laboratorio> pedidos,AgendaSlot franja,int dur,Integer excluir) {
        return pedidos.stream().filter(l -> !Objects.equals(l.getIdLaboratorio(),excluir) && l.getHoraExtraccion()!=null)
                .filter(l -> {
                    LocalTime ini=l.getHoraExtraccion(), fin=l.getSlot()==null?ini.plusMinutes(dur):l.getSlot().getHoraFin();
                    return ini.isBefore(franja.getHoraFin()) && fin.isAfter(franja.getHoraInicio());
                }).count();
    }
    static boolean disponible(EntityManager em,LocalDate dia,LocalTime hora,Integer excluir) {
        Map<String,String> m=configuracion(em);
        var lista=pedidos(em,dia);
        return franjas(m,dia).stream().anyMatch(f -> f.getHoraInicio().equals(hora)
                && ocupados(lista,f,duracion(m),excluir)<numero(m,"LABORATORIO_CAPACIDAD",1,1,20));
    }
    public List<AgendaSlot> listarDisponibles(LocalDate dia,Integer excluir) {
        EntityManager em=JPAUtil.getEntityManager();
        try {
            Map<String,String> m=configuracion(em); var lista=pedidos(em,dia); int cap=numero(m,"LABORATORIO_CAPACIDAD",1,1,20);
            List<AgendaSlot> res=new ArrayList<>();
            for (AgendaSlot f:franjas(m,dia)) if(ocupados(lista,f,duracion(m),excluir)<cap) res.add(f);
            if(excluir!=null) for(Laboratorio l:lista) if(excluir.equals(l.getIdLaboratorio()) && l.getHoraExtraccion()!=null
                    && res.stream().noneMatch(f->f.getHoraInicio().equals(l.getHoraExtraccion()))) res.add(turno(l,duracion(m)));
            res.sort(Comparator.comparing(AgendaSlot::getHoraInicio)); return res;
        } finally { em.close(); }
    }
    private static AgendaSlot turno(Laboratorio l,int dur) {
        return new AgendaSlot(l.getFechaExtraccion(),l.getHoraExtraccion(),l.getSlot()==null?l.getHoraExtraccion().plusMinutes(dur):l.getSlot().getHoraFin(),null,AgendaSlot.EstadoSlot.LIBRE);
    }
    public AgendaSlot turnoActual(Laboratorio l) {
        EntityManager em=JPAUtil.getEntityManager();
        try { return turno(l,duracion(configuracion(em))); } finally { em.close(); }
    }
}
