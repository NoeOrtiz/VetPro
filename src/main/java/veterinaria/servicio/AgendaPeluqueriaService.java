package veterinaria.servicio;

import java.time.*;
import java.util.*;
import javax.persistence.*;
import veterinaria.entidad.*;
import veterinaria.persistencia.JPAUtil;
import veterinaria.util.SesionUsuario;

/** Agenda del servicio de peluquería, independiente de la agenda de veterinarios. */
public final class AgendaPeluqueriaService {
    private static final String PREFIX="PELUQUERIA_";
    private static Map<String,String> config(EntityManager em){
        Map<String,String> m=new HashMap<>();
        for(Configuracion c:em.createQuery("SELECT c FROM Configuracion c WHERE c.clave LIKE 'PELUQUERIA_%'",Configuracion.class).getResultList())m.put(c.getClave(),c.getValor());
        return m;
    }
    private static int dur(Map<String,String> m){return Math.max(5,Math.min(240,Integer.parseInt(m.getOrDefault(PREFIX+"DURACION_TURNO_MIN","60"))));}
    private static boolean habilitado(Map<String,String> m,LocalDate dia){
        return Arrays.stream(m.getOrDefault(PREFIX+"DIAS_HABILITADOS","1,2,3,4,5").split(",")).map(String::trim).anyMatch(String.valueOf(dia.getDayOfWeek().getValue())::equals);
    }
    public boolean habilitado(LocalDate dia){var em=JPAUtil.getEntityManager();try{return habilitado(config(em),dia);}finally{em.close();}}
    static boolean horarioVigente(LocalDate dia,LocalTime hora,LocalDateTime ahora){
        return dia!=null&&hora!=null&&!dia.atTime(hora).isBefore(ahora);
    }
    private static List<AgendaSlot> franjas(Map<String,String> m,LocalDate dia){
        LocalDateTime ahora=LocalDateTime.now();
        List<AgendaSlot> res=new ArrayList<>();if(dia.isBefore(ahora.toLocalDate())||!habilitado(m,dia))return res;
        int minutos=dur(m);
        for(String[] f:new String[][]{{"MANANA","09:00","11:00"},{"TARDE","17:00","20:00"}}){
            LocalTime ini=LocalTime.parse(m.getOrDefault(PREFIX+"HORARIO_"+f[0]+"_DESDE",f[1]));
            LocalTime fin=LocalTime.parse(m.getOrDefault(PREFIX+"HORARIO_"+f[0]+"_HASTA",f[2]));
            for(int n=ini.toSecondOfDay()/60;n+minutos<=fin.toSecondOfDay()/60;n+=minutos){
                LocalTime h=LocalTime.ofSecondOfDay(n*60L);
                if(horarioVigente(dia,h,ahora))res.add(new AgendaSlot(dia,h,h.plusMinutes(minutos),null,AgendaSlot.EstadoSlot.LIBRE));
            }
        }return res;
    }
    private static List<Peluqueria> turnos(EntityManager em,LocalDate dia){
        return em.createQuery("SELECT p FROM Peluqueria p WHERE p.fecha=:dia",Peluqueria.class).setParameter("dia",dia).getResultList();
    }
    private static LocalTime fin(Peluqueria p,int duracion){
        if(p.getHoraFinServicio()!=null)return p.getHoraFinServicio();
        if(p.getSlot()!=null&&p.getSlot().getHoraFin()!=null)return p.getSlot().getHoraFin();
        return p.getHora().plusMinutes(duracion);
    }
    private static boolean ocupa(Peluqueria p){return p.getEstado()!=EstadoPeluqueriaEnum.CANCELADO&&p.getEstado()!=EstadoPeluqueriaEnum.ELIMINADO;}
    public static boolean solapan(LocalTime a,LocalTime b,LocalTime c,LocalTime d){return a.isBefore(d)&&c.isBefore(b);}
    private static boolean libre(List<Peluqueria> turnos,AgendaSlot slot,int dur,Integer excluir){
        return turnos.stream().filter(AgendaPeluqueriaService::ocupa).filter(p->!Objects.equals(p.getIdTurno(),excluir)&&p.getHora()!=null)
            .noneMatch(p->solapan(p.getHora(),fin(p,dur),slot.getHoraInicio(),slot.getHoraFin()));
    }
    private static AgendaSlot actual(Peluqueria p,int dur){return new AgendaSlot(p.getFecha(),p.getHora(),fin(p,dur),null,AgendaSlot.EstadoSlot.LIBRE);}
    public AgendaSlot turnoActual(Peluqueria p){var em=JPAUtil.getEntityManager();try{return actual(p,dur(config(em)));}finally{em.close();}}
    public List<AgendaSlot> listarDisponibles(LocalDate dia,Integer excluir){
        var em=JPAUtil.getEntityManager();try{
            var m=config(em);var turnos=turnos(em,dia);int dur=dur(m);List<AgendaSlot> res=new ArrayList<>();
            for(var f:franjas(m,dia))if(libre(turnos,f,dur,excluir))res.add(f);
            if(excluir!=null)for(var p:turnos)if(excluir.equals(p.getIdTurno())&&ocupa(p)&&horarioVigente(dia,p.getHora(),LocalDateTime.now())&&res.stream().noneMatch(f->f.getHoraInicio().equals(p.getHora())))res.add(actual(p,dur));
            res.sort(Comparator.comparing(AgendaSlot::getHoraInicio));return res;
        }finally{em.close();}
    }
    /** Una mascota no puede tener dos turnos pendientes o confirmados el mismo día. */
    public void validarTurnoActivo(Integer idMascota,String nombre,LocalDate dia,Integer excluir){
        var em=JPAUtil.getEntityManager();
        try{validarTurnoActivo(em,idMascota,nombre,dia,excluir,false);}
        finally{em.close();}
    }
    private static void validarTurnoActivo(EntityManager em,Integer idMascota,String nombre,
            LocalDate dia,Integer excluir,boolean bloquear){
        if(idMascota==null||dia==null)throw new IllegalArgumentException("Complete paciente y fecha.");
        String jpql="SELECT p FROM Peluqueria p WHERE p.mascota.idMascota=:mascota AND p.fecha=:dia "
                +"AND p.estado IN :estados"+(excluir==null?"":" AND p.idTurno<>:excluir")+" ORDER BY p.hora, p.idTurno";
        var consulta=em.createQuery(jpql,Peluqueria.class)
                .setParameter("mascota",idMascota).setParameter("dia",dia)
                .setParameter("estados",List.of(EstadoPeluqueriaEnum.PENDIENTE,EstadoPeluqueriaEnum.CONFIRMADO));
        if(excluir!=null)consulta.setParameter("excluir",excluir);
        if(bloquear)consulta.setLockMode(LockModeType.PESSIMISTIC_WRITE);
        var existentes=consulta.setMaxResults(1).getResultList();
        if(existentes.isEmpty())return;
        var existente=existentes.get(0);
        var formato=java.time.format.DateTimeFormatter.ofPattern("HH:mm");
        String horario=existente.getHora()==null?"Sin horario":existente.getHora().format(formato);
        LocalTime hasta=existente.getHoraFinServicio();
        if(hasta!=null)horario+=" - "+hasta.format(formato);
        String paciente=nombre==null||nombre.isBlank()?"La mascota":nombre;
        throw new IllegalArgumentException(paciente+" ya tiene un turno activo de peluquería el "
                +dia.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                +" a las "+horario+" ("+existente.getEstado().getLabel()+", turno N.º "+existente.getIdTurno()+").\n"
                +"Editá o cancelá el turno existente antes de reservar otro para ese día.");
    }
    public boolean guardar(Peluqueria datos,AgendaSlot horario){
        var sesion=SesionUsuario.getInstancia();boolean nuevo=datos.getIdTurno()==null;
        if(sesion.getUsuario()==null||!sesion.puede("FormTurnosPeluqueria.GUARDAR")||!sesion.puede("FormTurnosPeluqueria."+(nuevo?"NUEVO":"EDITAR")))throw new SecurityException("No tiene permiso para guardar turnos.");
        if(horario==null||datos.getMascota()==null||datos.getTipoCitaPeluqueria()==null)throw new IllegalArgumentException("Complete paciente, servicio y horario.");
        var em=JPAUtil.getEntityManager();try{
            em.getTransaction().begin();
            em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('PELUQUERIA_MUTEX','1','Control interno de agenda de peluquería') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
            var m=config(em);int dur=dur(m);Peluqueria p=nuevo?datos:em.find(Peluqueria.class,datos.getIdTurno(),LockModeType.PESSIMISTIC_WRITE);
            if(p==null||(!nuevo&&p.getEstado()!=EstadoPeluqueriaEnum.PENDIENTE&&p.getEstado()!=EstadoPeluqueriaEnum.CONFIRMADO))throw new IllegalArgumentException("El turno no está disponible para edición.");
            boolean mismoHorario=!nuevo&&Objects.equals(p.getFecha(),horario.getFecha())&&Objects.equals(p.getHora(),horario.getHoraInicio());
            AgendaSlot elegido=mismoHorario?actual(p,dur):franjas(m,horario.getFecha()).stream().filter(f->f.getHoraInicio().equals(horario.getHoraInicio())&&f.getHoraFin().equals(horario.getHoraFin())).findFirst().orElse(null);
            if(elegido==null||(!mismoHorario&&!libre(turnos(em,horario.getFecha()),elegido,dur,datos.getIdTurno())))throw new IllegalArgumentException("El horario ya no está disponible. Elegí otro.");
            var mascota=em.find(Mascota.class,datos.getMascota().getIdMascota(),LockModeType.PESSIMISTIC_WRITE);
            if(mascota==null||!mascota.isActivo())throw new IllegalArgumentException("La mascota no está activa.");
            // Se ejecuta bajo el mutex de agenda y antes de modificar o insertar el turno.
            validarTurnoActivo(em,mascota.getIdMascota(),mascota.getNombre(),elegido.getFecha(),datos.getIdTurno(),true);
            var tipo=em.find(TipoCitaPeluqueria.class,datos.getTipoCitaPeluqueria().getId());
            if(tipo==null)throw new IllegalArgumentException("El tipo de cita no existe.");
            boolean mismoTipo=!nuevo&&p.getTipoCitaPeluqueria()!=null&&Objects.equals(p.getTipoCitaPeluqueria().getId(),tipo.getId());
            if(!mismoTipo&&!tipo.isActivo())throw new IllegalArgumentException("El tipo de cita está desactivado.");
            String antes=nuevo?null:p.getFecha()+" "+p.getHora()+" | "+p.getTipoDeCita();
            if(!nuevo&&p.getSlot()!=null){var slot=em.find(AgendaSlot.class,p.getSlot().getIdSlot(),LockModeType.PESSIMISTIC_WRITE);if(slot!=null)slot.setEstadoSlot(AgendaSlot.EstadoSlot.LIBRE);}
            p.setSlot(null);p.setVeterinario(null);p.setMascota(mascota);p.setFecha(elegido.getFecha());p.setHora(elegido.getHoraInicio());p.setHoraFinServicio(elegido.getHoraFin());
            p.setTipoCitaPeluqueria(tipo);p.setTipoDeCita(tipo.getDescripcion());if(!mismoTipo||p.getPrecioCerrado()==null)p.setPrecioCerrado(tipo.getPrecio());
            p.setPresupuesto(p.getPrecioCerrado()==null?"0.00":p.getPrecioCerrado().toPlainString());p.setUsuarioGestion(datos.getUsuarioGestion());
            if(nuevo){p.setEstado(EstadoPeluqueriaEnum.PENDIENTE);em.persist(p);}em.flush();
            AuditoriaService.registrarEnTransaccion(em,nuevo?"CREATE":"UPDATE","Peluqueria",p.getIdTurno(),"AgendaPeluqueriaService","Turno de peluquería",antes,p.getFecha()+" "+p.getHora()+" | "+p.getTipoDeCita());
            em.getTransaction().commit();datos.setIdTurno(p.getIdTurno());return true;
        }finally{if(em.getTransaction().isActive())em.getTransaction().rollback();em.close();}
    }
}
