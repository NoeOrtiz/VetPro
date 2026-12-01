package veterinaria.vista.application.form;

import java.awt.GridBagLayout;
import java.awt.Window;
import javax.swing.JPanel;

public final class FichaUsuarioDialog extends FichaDialog {
    public record Datos(String nombre, String apellido, String dni, String telefono,
            String direccion, String rol, String usuario, String correo, String estado) {}

    public FichaUsuarioDialog(Window owner, Datos datos) {
        super(owner, "Ficha de usuario", nombreCompleto(datos), datos.estado(),
                "Activo".equalsIgnoreCase(datos.estado()) ? "ok" : "error", campos(datos), 460);
    }

    private static String nombreCompleto(Datos datos) {
        String nombre = (datos.nombre() + " " + datos.apellido()).trim();
        return nombre.isBlank() ? datos.usuario() : nombre;
    }

    private static JPanel campos(Datos datos) {
        JPanel panel = new JPanel(new GridBagLayout());
        agregarCampo(panel, 0, "Usuario", datos.usuario());
        agregarCampo(panel, 1, "Rol", datos.rol());
        agregarCampo(panel, 2, "DNI", datos.dni());
        agregarCampo(panel, 3, "Teléfono", datos.telefono());
        agregarCampo(panel, 4, "Dirección", datos.direccion());
        agregarCampo(panel, 5, "Correo electrónico", datos.correo());
        return panel;
    }
}
