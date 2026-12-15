package veterinaria.vista.componentes;

import java.awt.*;
import java.time.format.DateTimeFormatter;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.Auditoria;
import veterinaria.util.ui.AuditoriaTextos;
import veterinaria.util.ui.EstiloHibrido;

/** Ficha de consulta: presenta el evento sin modificar su contenido persistido. */
public class AuditoriaDetalleDialog extends JDialog {
    public AuditoriaDetalleDialog(JFrame parent, Auditoria a) {
        super(parent, "Detalle de auditoría", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel contenido = new JPanel(new MigLayout("insets 16, fillx, wrap 1, gapy 9", "[grow,fill]"));
        JPanel referencia = new JPanel(new MigLayout("insets 0, gapx 10", "[][]"));
        referencia.setOpaque(false);
        String resultado = AuditoriaTextos.resultado(a.getResultado());
        JLabel estado = new JLabel(resultado);
        estado.setOpaque(true);
        estado.setBorder(BorderFactory.createEmptyBorder(3,10,3,10));
        Color fondoEstado = switch (resultado) {
            case "Correcto" -> new Color(0x285A46);
            case "Error" -> new Color(0x763D41);
            default -> new Color(0x586570);
        };
        estado.setBackground(fondoEstado);
        estado.setForeground(Color.WHITE);
        referencia.add(estado);
        referencia.add(new JLabel("Evento #" + a.getIdAuditoria()));
        contenido.add(referencia);
        JLabel titulo = new JLabel(AuditoriaTextos.accion(a.getAccion()));
        EstiloHibrido.tituloPrincipal(titulo);
        contenido.add(titulo);
        String fecha = a.getFechaHora() == null ? "Sin fecha"
                : a.getFechaHora().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        JLabel subtitulo = new JLabel(fecha);
        subtitulo.setForeground(colorSecundario());
        contenido.add(subtitulo, "gapbottom 3");

        JPanel evento = tarjeta();
        evento.add(encabezado("Evento"), "span 2, wrap");
        evento.add(campo("Usuario", AuditoriaTextos.usuario(a)), "growx");
        evento.add(campo("Módulo", AuditoriaTextos.modulo(a.getModulo())), "growx, wrap");
        String entidad = AuditoriaTextos.entidad(a.getEntidad())
                + (a.getEntidadId() == null ? "" : " #" + a.getEntidadId());
        evento.add(campo("Entidad", entidad), "span 2, growx, wrap");
        evento.add(campo("Descripción", AuditoriaTextos.descripcion(a.getDescripcion())), "span 2, growx, wrap");
        contenido.add(evento);

        if (presente(a.getErrorDetalle())) {
            JPanel error = tarjeta();
            error.add(encabezado("Detalle del error"), "span 2, wrap");
            error.add(texto(a.getErrorDetalle(), 530), "span 2, growx, wrap");
            contenido.add(error);
        }
        if (presente(a.getDatosAntes()) || presente(a.getDatosDespues())) {
            JPanel cambios = tarjeta();
            cambios.add(encabezado("Cambios registrados"), "span 2, wrap");
            String antes = AuditoriaTextos.datosLegibles(a.getDatosAntes());
            String despues = AuditoriaTextos.datosLegibles(a.getDatosDespues());
            if (presente(a.getDatosAntes()) && presente(a.getDatosDespues()) && antes.equals(despues)) {
                cambios.add(campo("Información registrada", antes), "span 2, growx, wrap");
                cambios.add(texto("Los datos anteriores y posteriores guardados son iguales. No se registró el valor modificado.", 530),
                        "span 2, growx, wrap");
            } else if (presente(a.getDatosAntes()) && presente(a.getDatosDespues())) {
                cambios.add(campo("Antes", antes, 250), "growx, aligny top");
                cambios.add(campo("Después", despues, 250), "growx, aligny top, wrap");
            } else if (presente(a.getDatosAntes())) {
                cambios.add(campo("Antes", antes), "span 2, growx, wrap");
            } else {
                cambios.add(campo("Después", despues), "span 2, growx, wrap");
            }
            contenido.add(cambios);
        }

        JButton cerrar = new JButton("Cerrar");
        EstiloHibrido.botonesPrimarios(cerrar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", cerrar);
        if (cerrar.getIcon() instanceof com.formdev.flatlaf.extras.FlatSVGIcon icono) {
            icono.setColorFilter(new com.formdev.flatlaf.extras.FlatSVGIcon.ColorFilter(c -> new Color(0x111111)));
        }
        EstiloHibrido.alturaAcciones(cerrar);
        cerrar.addActionListener(e -> dispose());
        JPanel pie = EstiloHibrido.filaAcciones();
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createEmptyBorder(0, 12, 8, 12));
        pie.add(cerrar);

        setLayout(new BorderLayout());
        JScrollPane scroll = new JScrollPane(contenido,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
        add(pie, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(cerrar);
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        int altoMax = Math.max(280, Math.min(650, GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getMaximumWindowBounds().height - 80));
        int alto = Math.min(altoMax, Math.max(330, contenido.getPreferredSize().height
                + pie.getPreferredSize().height + 45));
        setPreferredSize(new Dimension(640, alto));
        pack();
        EstiloHibrido.centrarDialogo(this);
    }

    private static JPanel tarjeta() {
        JPanel panel = new JPanel(new MigLayout("insets 12, fillx, wrap 2, gapx 14, gapy 5",
                "[grow,fill][grow,fill]"));
        panel.putClientProperty("FlatLaf.styleClass", "tarjeta");
        Color fondo = UIManager.getColor("Table.background");
        if (fondo != null) panel.setBackground(fondo);
        return panel;
    }
    private static JLabel encabezado(String titulo) {
        JLabel l = new JLabel(titulo);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 15f));
        return l;
    }
    private static JPanel campo(String nombre, String valor) {
        int ancho = "Usuario".equals(nombre) || "Módulo".equals(nombre) ? 250 : 530;
        return campo(nombre, valor, ancho);
    }
    private static JPanel campo(String nombre, String valor, int ancho) {
        JPanel panel = new JPanel(new BorderLayout(0, 3));
        panel.setOpaque(false);
        JLabel etiqueta = new JLabel(nombre);
        etiqueta.setForeground(colorSecundario());
        panel.add(etiqueta, BorderLayout.NORTH);
        panel.add(texto(valor, ancho), BorderLayout.CENTER);
        return panel;
    }
    private static JTextArea texto(String valor, int ancho) {
        JTextArea area = new JTextArea(presente(valor) ? valor : "—");
        area.setFont(UIManager.getFont("Label.font"));
        area.setForeground(UIManager.getColor("Label.foreground"));
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setBorder(null);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setSize(ancho, Short.MAX_VALUE);
        area.setPreferredSize(new Dimension(ancho, area.getPreferredSize().height));
        return area;
    }
    private static boolean presente(String s) { return s != null && !s.isBlank(); }
    private static Color colorSecundario() {
        Color c = UIManager.getColor("Label.disabledForeground");
        return c != null ? c : UIManager.getColor("Label.foreground");
    }
}
