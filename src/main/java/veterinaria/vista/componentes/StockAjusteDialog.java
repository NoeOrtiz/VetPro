package veterinaria.vista.componentes;

import java.awt.Component;
import java.awt.Dialog;
import java.awt.event.KeyEvent;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.miginfocom.swing.MigLayout;
import veterinaria.servicio.StockAjusteService;
import veterinaria.servicio.StockAjusteService.Causa;
import veterinaria.util.ui.EstiloHibrido;

public final class StockAjusteDialog extends JDialog {

    private final StockAjusteService servicio;
    private final int idProducto;
    private final StockAjusteService.Saldo saldo;
    private final JComboBox<Causa> causa = new JComboBox<>(Causa.values());
    private final JTextField cantidad = new JTextField(12);
    private final JTextField motivo = new JTextField(24);
    private final JLabel resultante = new JLabel("—");
    private final JButton guardar = new JButton("Guardar ajuste");
    private boolean guardado;

    private StockAjusteDialog(Component padre, StockAjusteService servicio, int idProducto,
            String producto, StockAjusteService.Saldo saldo) {
        super(SwingUtilities.getWindowAncestor(padre), "Ajustar existencias", Dialog.ModalityType.APPLICATION_MODAL);
        this.servicio = servicio;
        this.idProducto = idProducto;
        this.saldo = saldo;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel contenido = new JPanel(new MigLayout("insets 16, fillx, wrap 2, gapy 9",
                "[pref]18[0:340,grow,fill]"));
        JLabel titulo = new JLabel(producto);
        EstiloHibrido.tituloPrincipal(titulo);
        EstiloHibrido.titulos(titulo);
        contenido.add(titulo, "span 2, growx, gapbottom 3");
        contenido.add(new JLabel("Stock actual"));
        contenido.add(new JLabel(Integer.toString(saldo.cantidad())));
        agregarCampo(contenido, "Causa", causa);
        agregarCampo(contenido, "Cantidad", cantidad);
        agregarCampo(contenido, "Motivo", motivo);
        contenido.add(new JLabel("Stock resultante"));
        EstiloHibrido.titulos(resultante);
        resultante.setFont(resultante.getFont().deriveFont(java.awt.Font.BOLD, 16f));
        contenido.add(resultante);

        JButton cancelar = new JButton("Cancelar");
        EstiloHibrido.botonesPrimarios(guardar);
        EstiloHibrido.botonesSecundarios(cancelar);
        EstiloHibrido.alturaAcciones(guardar, cancelar);
        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(guardar);
        acciones.add(cancelar);
        contenido.add(acciones, "span 2, growx, gaptop 4");

        DocumentListener cambios = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { actualizarPrevision(); }
            @Override public void removeUpdate(DocumentEvent e) { actualizarPrevision(); }
            @Override public void changedUpdate(DocumentEvent e) { actualizarPrevision(); }
        };
        cantidad.getDocument().addDocumentListener(cambios);
        motivo.getDocument().addDocumentListener(cambios);
        causa.addActionListener(e -> actualizarPrevision());
        guardar.addActionListener(e -> guardar());
        cancelar.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(guardar);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        actualizarPrevision();
        setContentPane(contenido);
        pack();
        EstiloHibrido.centrarDialogo(this);
        SwingUtilities.invokeLater(cantidad::requestFocusInWindow);
    }

    public static boolean mostrar(Component padre, int idProducto, String producto) {
        StockAjusteService servicio = new StockAjusteService();
        StockAjusteService.Saldo saldo;
        try {
            saldo = servicio.consultar(idProducto);
        } catch (RuntimeException ex) {
            veterinaria.util.AppLog.error(StockAjusteDialog.class, "Error al consultar el saldo para ajustar stock", ex);
            mostrarError(padre, "No se pudo consultar el saldo del producto.");
            return false;
        }
        StockAjusteDialog dialogo = new StockAjusteDialog(padre, servicio, idProducto, producto, saldo);
        dialogo.setVisible(true);
        return dialogo.guardado;
    }

    private static void agregarCampo(JPanel contenido, String nombre, JComponent campo) {
        JLabel etiqueta = new JLabel(nombre);
        etiqueta.setLabelFor(campo);
        contenido.add(etiqueta);
        contenido.add(campo, "h 34!");
    }

    private void actualizarPrevision() {
        Causa seleccion = (Causa) causa.getSelectedItem();
        cantidad.putClientProperty("JTextField.placeholderText",
                seleccion == Causa.CONTEO ? "Total contado" : "Unidades a ajustar");
        try {
            int siguiente = StockAjusteService.calcularSaldo(saldo.cantidad(), seleccion, leerCantidad());
            resultante.setText(Integer.toString(siguiente));
            guardar.setEnabled(siguiente != saldo.cantidad() && !motivo.getText().isBlank());
        } catch (IllegalArgumentException ex) {
            resultante.setText("—");
            guardar.setEnabled(false);
        }
    }

    private int leerCantidad() {
        return Integer.parseInt(cantidad.getText().trim());
    }

    private void guardar() {
        try {
            servicio.ajustar(idProducto, saldo, (Causa) causa.getSelectedItem(), leerCantidad(), motivo.getText());
            guardado = true;
            dispose();
        } catch (IllegalArgumentException ex) {
            mostrarError(this, ex.getMessage());
        } catch (IllegalStateException | SecurityException ex) {
            mostrarError(this, ex.getMessage());
            dispose();
        } catch (RuntimeException ex) {
            veterinaria.util.AppLog.error(StockAjusteDialog.class, "Error al confirmar el ajuste de stock", ex);
            mostrarError(this, "No se pudo confirmar el ajuste. Actualizá el informe y revisá el historial.");
            dispose();
        }
    }

    private static void mostrarError(Component padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Ajustar existencias", JOptionPane.ERROR_MESSAGE);
    }
}
