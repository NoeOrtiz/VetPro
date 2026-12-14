package veterinaria.entidad;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.persistence.*;

@Entity
@Table(name="procedimiento_transicion")
public class ProcedimientoTransicion {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    @Column(name="idTransicion")
    private Integer idTransicion;
    @ManyToOne(fetch=FetchType.LAZY,optional=false)
    @JoinColumn(name="idProcedimiento",nullable=false,foreignKey=@ForeignKey(name="fk_transicion_procedimiento"))
    private Procedimiento procedimiento;
    @Column(nullable=false,length=60) private String estadoAnterior;
    @Column(nullable=false,length=60) private String estadoNuevo;
    @Column(nullable=false) private LocalDateTime fechaHora;
    @Column(nullable=false) private Integer idUsuario;
    @Column(nullable=false,length=255) private String usuario;
    private Integer idProfesional;
    @Column(length=255) private String profesional;
    @Column(length=2000) private String detalle;
    protected ProcedimientoTransicion(){}
    public ProcedimientoTransicion(Procedimiento p,String anterior,String nuevo,LocalDateTime fecha,Integer idUsuario,String usuario,Integer idProfesional,String profesional,String detalle){
        this.procedimiento=p;this.estadoAnterior=anterior;this.estadoNuevo=nuevo;this.fechaHora=fecha;this.idUsuario=idUsuario;this.usuario=usuario;this.idProfesional=idProfesional;this.profesional=profesional;this.detalle=detalle;
    }
    public LocalDateTime getFechaHora(){return fechaHora;}
    public String getEstadoAnterior(){return estadoAnterior;}
    public String getEstadoNuevo(){return estadoNuevo;}
    public String getUsuario(){return usuario;}
    public String getProfesional(){return profesional;}
    public String getDetalle(){return detalle;}
    public String resumen(){
        var antes=veterinaria.util.enums.EstadoProcedimiento.fromEtiqueta(estadoAnterior);
        var despues=veterinaria.util.enums.EstadoProcedimiento.fromEtiqueta(estadoNuevo);
        return fechaHora.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))+" | "+(antes==null?estadoAnterior:antes.etiquetaBreve())+" → "+(despues==null?estadoNuevo:despues.etiquetaBreve())+
            "\nVeterinario que confirma: "+(profesional==null?"No corresponde":profesional)+" | Usuario: "+usuario+(detalle==null?"":"\nDetalle: "+detalle);
    }
}
