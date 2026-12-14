package veterinaria.quality;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import veterinaria.entidad.Usuario;
import veterinaria.entidad.Rol;

class CondicionProfesionalTest {
    private Rol rol(String nombre){Rol r=new Rol();r.setNombreRol(nombre);r.setRolPermisos(java.util.List.of());return r;}
    @Test void conservaVeterinariosHistoricos() {
        Usuario u=new Usuario();u.setRol(rol("Veterinario"));assertTrue(u.isProfesionalVeterinario());
    }
    @Test void administradorPuedeSerProfesionalSinCambiarRol() {
        Usuario u=new Usuario();u.setRol(rol("Administrador"));assertFalse(u.isProfesionalVeterinario());
        u.setProfesionalVeterinario(true);assertTrue(u.isProfesionalVeterinario());assertEquals("Administrador",u.getRol().getNombreRol());
    }
    @Test void condicionExplicitaNoSePierdeAlCambiarRol() {
        Usuario u=new Usuario();u.setRol(rol("Veterinario"));u.setProfesionalVeterinario(true);
        u.setRol(rol("Administrador"));assertTrue(u.isProfesionalVeterinario());u.setProfesionalVeterinario(false);assertFalse(u.isProfesionalVeterinario());
    }
}
