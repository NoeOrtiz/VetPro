package veterinaria.entidad;

import java.time.LocalDateTime;
import javax.persistence.*;

@Entity
@Table(name="profesional_externo",uniqueConstraints=@UniqueConstraint(name="uk_profesional_externo_dni",columnNames="dni"))
public class ProfesionalExterno {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    @Column(name="idProfesionalExterno")
    private Integer idProfesionalExterno;
    @Column(nullable=false,length=100) private String nombre;
    @Column(nullable=false,length=100) private String apellido;
    @Column(length=15) private String dni;
    @Column(nullable=false,length=50) private String matricula;
    @Column(nullable=false,length=100) private String especialidad;
    @Column(length=50) private String telefono;
    @Column(name="correoElectronico",length=150) private String correoElectronico;
    @Column(nullable=false) private boolean activo=true;
    @Column(name="fechaAlta",nullable=false,updatable=false) private LocalDateTime fechaAlta;
    @PrePersist private void inicializar(){if(fechaAlta==null)fechaAlta=LocalDateTime.now();}
    public Integer getIdProfesionalExterno(){return idProfesionalExterno;}
    public String getNombre(){return nombre;}
    public void setNombre(String v){nombre=v;}
    public String getApellido(){return apellido;}
    public void setApellido(String v){apellido=v;}
    public String getDni(){return dni;}
    public void setDni(String v){dni=v;}
    public String getMatricula(){return matricula;}
    public void setMatricula(String v){matricula=v;}
    public String getEspecialidad(){return especialidad;}
    public void setEspecialidad(String v){especialidad=v;}
    public String getTelefono(){return telefono;}
    public void setTelefono(String v){telefono=v;}
    public String getCorreoElectronico(){return correoElectronico;}
    public void setCorreoElectronico(String v){correoElectronico=v;}
    public boolean isActivo(){return activo;}
    public void setActivo(boolean v){activo=v;}
    public LocalDateTime getFechaAlta(){return fechaAlta;}
    public String getNombreCompleto(){return nombre+" "+apellido;}
    public boolean esAnestesiologo(){return "Anestesiología".equalsIgnoreCase(especialidad)||"Anestesiologia".equalsIgnoreCase(especialidad);}
}
