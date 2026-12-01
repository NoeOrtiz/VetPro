package veterinaria.reportes.pdf;

import java.awt.Component;
import java.awt.GridLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

public class ReporteSelectorUtil {

    public enum Formato {
        PDF,
        XLS
    }

    public record Configuracion(int indiceAlcance, Formato formato) {}

    public static Formato solicitarFormato(Component padre) {
        return solicitarFormatoCombo(padre, "Configurar informe");
    }

    public static Formato solicitarFormatoCombo(Component padre, String titulo) {
        Configuracion configuracion = configurar(padre, titulo, null, null, true);
        return configuracion == null ? null : configuracion.formato();
    }

    public static Configuracion configurar(Component padre, String titulo, String etiquetaAlcance,
            JComboBox<String> alcance, boolean permiteExcel) {
        String[] formatosDisponibles = permiteExcel
                ? new String[]{"PDF", "Excel (XLS)"} : new String[]{"PDF"};
        JComboBox<String> formatos = new JComboBox<>(formatosDisponibles);
        JPanel panel = new JPanel(new GridLayout(alcance == null ? 1 : 2, 2, 10, 10));
        if (alcance != null) {
            panel.add(new JLabel(etiquetaAlcance));
            panel.add(alcance);
        }
        panel.add(new JLabel("Formato:"));
        panel.add(formatos);
        int respuesta = JOptionPane.showConfirmDialog(padre, panel,
                titulo == null || titulo.isBlank() ? "Configurar informe" : titulo,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (respuesta != JOptionPane.OK_OPTION) return null;
        Formato formato = formatos.getSelectedIndex() == 0 ? Formato.PDF : Formato.XLS;
        return new Configuracion(alcance == null ? -1 : alcance.getSelectedIndex(), formato);
    }
}
