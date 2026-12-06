package veterinaria.vista.application.form;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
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
import net.miginfocom.swing.MigLayout;
import veterinaria.util.ui.EstiloHibrido;

public final class FichaUsuarioDialog extends JDialog {
    public record Datos(String nombre, String apellido, String dni, String telefono,
            String direccion, String rol, String usuario, String correo, String estado) {}

    public FichaUsuarioDialog(Window owner, Datos datos) {
        super(owner, "Ficha de usuario", Dialog.ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel contenido = new JPanel(new BorderLayout(0, 14));
        contenido.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        JPanel encabezado = new JPanel(new MigLayout("insets 0, gap 8 2, fillx", "[]8[grow,fill]"));
        if (datos.estado() != null && !datos.estado().isBlank()) {
            encabezado.add(estado(datos.estado()));
        }
        encabezado.add(atenuado("Usuario " + valor(datos.usuario())), "wrap");
        String nombre = (valor(datos.nombre(), "") + " " + valor(datos.apellido(), "")).trim();
        JLabel nombreVisible = texto(nombre.isBlank() ? datos.usuario() : nombre);
        nombreVisible.putClientProperty("FlatLaf.styleClass", "titulo");
        encabezado.add(nombreVisible, "span, wrap");
        encabezado.add(atenuado(datos.rol()), "span");
        contenido.add(encabezado, BorderLayout.NORTH);

        JPanel personales = new JPanel(new MigLayout("insets 0, fillx, gapy 3",
                "[160:260,grow,fill]16[160:260,grow,fill]"));
        personales.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel tituloDatos = texto("Datos personales");
        tituloDatos.putClientProperty("FlatLaf.styleClass", "seccion");
        personales.add(tituloDatos, "span, wrap, gapbottom 6");
        personales.add(atenuado("DNI"));
        personales.add(atenuado("Teléfono"), "wrap");
        personales.add(texto(datos.dni()));
        personales.add(texto(datos.telefono()), "wrap");
        personales.add(atenuado("Dirección"), "span, wrap, gaptop 5");
        personales.add(datoExtenso(datos.direccion()), "span, wrap");
        personales.add(atenuado("Correo electrónico"), "span, wrap, gaptop 5");
        personales.add(datoExtenso(datos.correo()), "span");
        contenido.add(personales, BorderLayout.CENTER);

        JButton cerrar = new JButton("Cerrar");
        EstiloHibrido.botonesPrimarios(cerrar);
        com.formdev.flatlaf.extras.FlatSVGIcon iconoCerrar = new com.formdev.flatlaf.extras.FlatSVGIcon(
                "veterinaria/icon/svg/cancelar_usuario.svg", 0.70f);
        iconoCerrar.setColorFilter(new com.formdev.flatlaf.extras.FlatSVGIcon.ColorFilter(
                color -> new Color(23, 33, 43, color.getAlpha())));
        cerrar.setIcon(iconoCerrar);
        cerrar.setIconTextGap(6);
        cerrar.addActionListener(evento -> dispose());
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        acciones.add(cerrar);
        contenido.add(acciones, BorderLayout.SOUTH);

        setContentPane(contenido);
        getRootPane().setDefaultButton(cerrar);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("ESCAPE"), "cerrar");
        getRootPane().getActionMap().put("cerrar", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evento) {
                dispose();
            }
        });
        pack();
        setLocationRelativeTo(owner);
    }

    private static JLabel estado(String valor) {
        String estilo = "Activo".equalsIgnoreCase(valor) ? "ok" : "error";
        Color fondo = UIManager.getColor("App.status." + estilo + ".background");
        Color frente = UIManager.getColor("App.status." + estilo + ".foreground");
        JLabel etiqueta = new JLabel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                if (fondo != null) {
                    Graphics2D copia = (Graphics2D) graphics.create();
                    try {
                        copia.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
                        copia.setColor(fondo);
                        copia.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                    } finally {
                        copia.dispose();
                    }
                }
                super.paintComponent(graphics);
            }
        };
        etiqueta.putClientProperty("html.disable", Boolean.TRUE);
        etiqueta.setText(valor);
        etiqueta.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        if (frente != null) etiqueta.setForeground(frente);
        return etiqueta;
    }

    private static JLabel atenuado(String valor) {
        JLabel etiqueta = texto(valor);
        Color color = UIManager.getColor("App.muted.foreground");
        if (color != null) etiqueta.setForeground(color);
        return etiqueta;
    }

    private static JLabel texto(String valor) {
        JLabel etiqueta = new JLabel();
        etiqueta.putClientProperty("html.disable", Boolean.TRUE);
        etiqueta.setText(valor(valor));
        return etiqueta;
    }

    private static JLabel datoExtenso(String dato) {
        String seguro = valor(dato).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return new JLabel("<html><div width='470'>" + seguro + "</div></html>");
    }

    private static String valor(String texto) {
        return valor(texto, "—");
    }

    private static String valor(String texto, String alternativo) {
        return texto == null || texto.isBlank() ? alternativo : texto;
    }
}
