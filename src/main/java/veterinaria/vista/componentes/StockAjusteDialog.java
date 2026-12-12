package veterinaria.vista.componentes;

import java.awt.Component;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import net.miginfocom.swing.MigLayout;
import veterinaria.servicio.StockAjusteService;

public final class StockAjusteDialog {

    private StockAjusteDialog() { }

    public static boolean mostrar(Component padre, int idProducto, String producto) {
        StockAjusteService servicio = new StockAjusteService();
        StockAjusteService.Saldo saldo;
        try {
            saldo = servicio.consultar(idProducto);
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(padre, "No se pudo consultar el saldo del producto.",
                    "Ajustar stock", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        JTextField cantidad = new JTextField(Integer.toString(saldo.cantidad()), 10);
        JTextArea motivo = new JTextArea(3, 30);
        motivo.setLineWrap(true);
        motivo.setWrapStyleWord(true);
        JPanel contenido = new JPanel(new MigLayout("insets 4, fillx, wrap 1", "[grow,fill]"));
        contenido.add(new JLabel(producto));
        contenido.add(new JLabel("Stock actual: " + saldo.cantidad()));
        contenido.add(new JLabel("Stock después del ajuste"));
        contenido.add(cantidad);
        contenido.add(new JLabel("Motivo del ajuste"));
        contenido.add(new JScrollPane(motivo));

        while (JOptionPane.showOptionDialog(padre, contenido, "Ajustar stock",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                new Object[]{"Guardar ajuste", "Cancelar"}, "Cancelar") == JOptionPane.OK_OPTION) {
            try {
                servicio.ajustar(idProducto, saldo, Integer.parseInt(cantidad.getText().trim()), motivo.getText());
                return true;
            } catch (NumberFormatException ex) {
                mostrarError(padre, "Ingresá una cantidad entera válida.");
            } catch (IllegalArgumentException ex) {
                mostrarError(padre, ex.getMessage());
            } catch (IllegalStateException | SecurityException ex) {
                mostrarError(padre, ex.getMessage());
                return false;
            } catch (RuntimeException ex) {
                mostrarError(padre, "No se pudo confirmar el ajuste. Actualizá el informe y revisá el historial.");
                return false;
            }
        }
        return false;
    }

    private static void mostrarError(Component padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Ajustar stock", JOptionPane.ERROR_MESSAGE);
    }
}
