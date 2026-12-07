package veterinaria.vista.application.form;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.UIManager;
import javax.swing.JScrollPane;
import java.awt.Dimension;
import java.awt.Rectangle;
import veterinaria.util.ui.EstiloHibrido;

public class FichaDialog extends JDialog {
    public FichaDialog(Window owner, String titulo, String nombre, String estado,
            String estiloEstado, JPanel campos, int anchoMinimo, JButton... adicionales) {
        super(owner, titulo, Dialog.ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel contenido = new JPanel(new BorderLayout(0, 16));
        contenido.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));
        JPanel encabezado = new JPanel(new BorderLayout(16, 0));
        encabezado.setOpaque(false);
        JLabel nombreVisible = texto(nombre);
        nombreVisible.setFont(nombreVisible.getFont().deriveFont(Font.BOLD, 20f));
        encabezado.add(nombreVisible, BorderLayout.CENTER);
        if (estado != null && !estado.isBlank()) {
            JLabel etiquetaEstado = texto(estado);
            etiquetaEstado.setOpaque(true);
            etiquetaEstado.setBackground(color("App.status." + estiloEstado + ".background", contenido.getBackground()));
            etiquetaEstado.setForeground(color("App.status." + estiloEstado + ".foreground", etiquetaEstado.getForeground()));
            etiquetaEstado.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            JPanel ladoEstado = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            ladoEstado.setOpaque(false);
            ladoEstado.add(etiquetaEstado);
            encabezado.add(ladoEstado, BorderLayout.EAST);
        }
        contenido.add(encabezado, BorderLayout.NORTH);

        campos.putClientProperty("FlatLaf.styleClass", "tarjeta");
        campos.setBackground(color("App.surface.background", contenido.getBackground()));
        campos.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JScrollPane desplazamiento = new JScrollPane(campos);
        desplazamiento.setBorder(BorderFactory.createEmptyBorder());
        desplazamiento.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        desplazamiento.getVerticalScrollBar().setUnitIncrement(16);
        Rectangle pantalla = getGraphicsConfiguration().getBounds();
        Dimension preferido = campos.getPreferredSize();
        int ancho = Math.min(Math.max(anchoMinimo - 44, preferido.width), pantalla.width - 100);
        int alto = Math.min(preferido.height, Math.min(440, pantalla.height - 180));
        desplazamiento.setPreferredSize(new Dimension(ancho, alto));
        contenido.add(desplazamiento, BorderLayout.CENTER);

        JButton cerrar = new JButton("Cerrar");
        EstiloHibrido.alturaAcciones(cerrar);
        EstiloHibrido.alturaAcciones(adicionales);
        cerrar.addActionListener(evento -> dispose());
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.setOpaque(false);
        for (JButton adicional : adicionales) acciones.add(adicional);
        acciones.add(cerrar);
        contenido.add(acciones, BorderLayout.SOUTH);
        setContentPane(contenido);
        getRootPane().setDefaultButton(cerrar);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("ESCAPE"), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent evento) {
                dispose();
            }
        });
        pack();
        setLocationRelativeTo(owner);
    }

    public static JLabel tituloSeccion(String titulo) {
        JLabel etiqueta = texto(titulo);
        etiqueta.setFont(etiqueta.getFont().deriveFont(Font.BOLD, 12f));
        etiqueta.setForeground(color("App.status.ok.foreground", new Color(66, 190, 115)));
        return etiqueta;
    }

    public static void agregarCampo(JPanel panel, int fila, String titulo, String valor) {
        JLabel etiqueta = new JLabel(titulo);
        etiqueta.setForeground(color("App.muted.foreground", etiqueta.getForeground()));
        GridBagConstraints posicion = new GridBagConstraints();
        posicion.gridx = 0;
        posicion.gridy = fila;
        posicion.anchor = GridBagConstraints.WEST;
        posicion.insets = new Insets(5, 0, 5, 18);
        panel.add(etiqueta, posicion);

        JLabel dato = texto(valor);
        posicion.gridx = 1;
        posicion.weightx = 1;
        posicion.insets = new Insets(5, 0, 5, 0);
        panel.add(dato, posicion);
    }

    private static JLabel texto(String valor) {
        JLabel etiqueta = new JLabel();
        etiqueta.putClientProperty("html.disable", Boolean.TRUE);
        etiqueta.setText(valor == null || valor.isBlank() ? "—" : valor);
        return etiqueta;
    }

    private static Color color(String clave, Color alternativo) {
        Color color = UIManager.getColor(clave);
        return color == null ? alternativo : color;
    }
}
