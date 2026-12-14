package veterinaria.entidad;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import javax.persistence.*;

@Entity
@Table(name = "hospitalizacion")
public class Hospitalizacion implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idHospitalizacion")
    private Integer idHospitalizacion;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuarioGestion", referencedColumnName = "idUsuario")
    private Usuario usuarioGestion;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "idVeterinario")
    private Usuario veterinario;

    // idVeterinario conserva su función histórica: previsto en agenda, efectivo tras el ingreso.
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "idVeterinarioPrevisto")
    private Usuario veterinarioPrevisto;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "idVeterinarioAlta")
    private Usuario veterinarioAlta;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "idUsuarioIngreso")
    private Usuario usuarioIngreso;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "idUsuarioAlta")
    private Usuario usuarioAlta;

    public Usuario getVeterinarioPrevisto() {
        if (veterinarioPrevisto != null) return veterinarioPrevisto;
        return ("Pendiente".equalsIgnoreCase(estado) || "Cancelado".equalsIgnoreCase(estado)) ? veterinario : null;
    }
    public void setVeterinarioPrevisto(Usuario u) { veterinarioPrevisto = u; }
    public Usuario getVeterinarioIngreso() {
        return ("Internado".equalsIgnoreCase(estado) || "Alta medica".equalsIgnoreCase(estado)) ? veterinario : null;
    }
    public Usuario getVeterinarioAlta() { return veterinarioAlta; }
    public void setVeterinarioAlta(Usuario u) { veterinarioAlta = u; }
    public Usuario getUsuarioIngreso() { return usuarioIngreso; }
    public void setUsuarioIngreso(Usuario u) { usuarioIngreso = u; }
    public Usuario getUsuarioAlta() { return usuarioAlta; }
    public void setUsuarioAlta(Usuario u) { usuarioAlta = u; }

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "idSlot", unique = true)
    private AgendaSlot slot;

    @ManyToOne
    @JoinColumn(name = "idMascota", nullable = false)
    private Mascota mascota;

    @ManyToOne
    @JoinColumn(name = "idCliente", nullable = false)
    private Cliente cliente;
    
    @Column (name ="fechaIngreso")
    private LocalDate fechaIngreso;
    
    @Column (name ="fechaAlta")
    private LocalDateTime fechaAlta;
    
    @Column (name ="hora")
    private LocalTime hora;
    
    @Column (name = "motivo")
    private String motivo;
    
    @Column (name ="diagnostico")
    private String diagnostico;
    
     @Column (name ="tratamiento")
    private String tratamiento;
    
    @Column (name ="estado")
    private String estado;
    @Column(name = "motivoCancelacion", length = 500)
    private String motivoCancelacion;

    @Column(name = "fechaCancelacion")
    private LocalDateTime fechaCancelacion;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "usuarioCancelacion", referencedColumnName = "idUsuario")
    private Usuario usuarioCancelacion;

    public String getMotivoCancelacion() { return motivoCancelacion; }
    public void setMotivoCancelacion(String motivo) { this.motivoCancelacion = motivo; }
    public LocalDateTime getFechaCancelacion() { return fechaCancelacion; }
    public void setFechaCancelacion(LocalDateTime fecha) { this.fechaCancelacion = fecha; }
    public Usuario getUsuarioCancelacion() { return usuarioCancelacion; }
    public void setUsuarioCancelacion(Usuario usuario) { this.usuarioCancelacion = usuario; }

    @Column(name="modalidad", length=32)
    private String modalidad;
    public String getModalidad() { return modalidad == null || modalidad.isBlank() ? "Internación" : modalidad; }
    public void setModalidad(String valor) { modalidad = valor; }
    public static final java.util.List<String> MODALIDADES_OBSERVACION = java.util.List.of("Observación","Sueroterapia","Postquirúrgico","Control / recuperación");
    public boolean esObservacion() { return MODALIDADES_OBSERVACION.contains(getModalidad()); }
    public String estadoVisible() {
        if ("Internado".equalsIgnoreCase(estado) && esObservacion()) return "En observación";
        if ("Alta medica".equalsIgnoreCase(estado)) return "Alta médica";
        return estado;
    }

    public Hospitalizacion() {
    }

    public Hospitalizacion(Integer idHospitalizacion, Usuario usuarioGestion, String usuarioAtiende, Mascota mascota, Cliente cliente, LocalDate fechaIngreso, LocalDateTime fechaAlta, LocalTime hora, String motivo, String diagnostico, String tratamiento, String estado) {
        this.idHospitalizacion = idHospitalizacion;
        this.usuarioGestion = usuarioGestion;
        this.mascota = mascota;
        this.cliente = cliente;
        this.fechaIngreso = fechaIngreso;
        this.fechaAlta = fechaAlta;
        this.hora = hora;
        this.motivo = motivo;
        this.diagnostico = diagnostico;
        this.tratamiento = tratamiento;
        this.estado = estado;
    }

    public Integer getIdHospitalizacion() {
        return idHospitalizacion;
    }

    public void setIdHospitalizacion(Integer idHospitalizacion) {
        this.idHospitalizacion = idHospitalizacion;
    }

    public Usuario getUsuarioGestion() {
        return usuarioGestion;
    }

    public void setUsuarioGestion(Usuario usuarioGestion) {
        this.usuarioGestion = usuarioGestion;
    }

    public Usuario getVeterinario() {
        return veterinario;
    }

    public void setVeterinario(Usuario veterinario) {
        this.veterinario = veterinario;
    }

    public AgendaSlot getSlot() {
        return slot;
    }

    public void setSlot(AgendaSlot slot) {
        this.slot = slot;
    }

    public Mascota getMascota() {
        return mascota;
    }

    public void setMascota(Mascota mascota) {
        this.mascota = mascota;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public void setCliente(Cliente cliente) {
        this.cliente = cliente;
    }

    public LocalDate getFechaIngreso() {
        return fechaIngreso;
    }

    public void setFechaIngreso(LocalDate fechaIngreso) {
        this.fechaIngreso = fechaIngreso;
    }

    public LocalDateTime getFechaAlta() {
        return fechaAlta;
    }

    public void setFechaAlta(LocalDateTime fechaAlta) {
        this.fechaAlta = fechaAlta;
    }

    public LocalTime getHora() {
        return hora;
    }

    public void setHora(LocalTime hora) {
        this.hora = hora;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public String getDiagnostico() {
        return diagnostico;
    }

    public void setDiagnostico(String diagnostico) {
        this.diagnostico = diagnostico;
    }

    public String getTratamiento() {
        return tratamiento;
    }

    public void setTratamiento(String tratamiento) {
        this.tratamiento = tratamiento;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    

    

   

}