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
                JPanel comparacion = comparar(antes, despues, "Hospitalizacion".equalsIgnoreCase(a.getEntidad()) || "Hospitalizacion".equalsIgnoreCase(a.getModulo()));
                if (comparacion != null) {
                    cambios.add(comparacion, "span 2, growx, wrap");
                } else {
                    cambios.add(campo("Antes", antes, 330), "growx, aligny top");
                    cambios.add(campo("Después", despues, 330), "growx, aligny top, wrap");
                }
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
        setPreferredSize(new Dimension(Math.min(860, GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getMaximumWindowBounds().width - 40), alto));
        pack();
        EstiloHibrido.centrarDialogo(this);
    }

    private static java.util.Map<String, String> campos(String datos) {
        java.util.Map<String, String> mapa = new java.util.LinkedHashMap<>();
        for (String linea : datos.split("\\R|\\s+\\|\\s+(?=[\\p{L}][\\p{L}\\p{N} _/-]*:)")) {
            int separador = linea.indexOf(':');
            if (separador <= 0) return null;
            String clave = linea.substring(0, separador).strip();
            if (!clave.matches("[\\p{L}][\\p{L}\\p{N} _/-]*")) return null;
            if (mapa.putIfAbsent(clave, linea.substring(separador + 1).strip()) != null) return null;
        }
        return mapa;
    }

    private static String valorVisible(String valor) {
        if (valor == null) return "—";
        if ("null".equalsIgnoreCase(valor)) return "Sin registrar";
        if (valor.matches("\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}.*")) {
            try {
                return java.time.LocalDateTime.parse(valor.replace(' ', 'T'))
                        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
            } catch (java.time.format.DateTimeParseException ex) {
                return valor;
            }
        }
        return valor;
    }

    private static String etiquetaCampo(String clave) {
        return switch (clave) {
            case "Profesional ID" -> "Profesional";
            case "Veterinario previsto ID" -> "Veterinario previsto";
            case "Veterinario ingreso ID" -> "Veterinario de ingreso";
            case "Veterinario alta ID" -> "Veterinario del alta";
            case "Usuario ingreso ID" -> "Usuario de ingreso";
            case "Usuario alta ID" -> "Usuario del alta";
            case "Usuario cancelación ID" -> "Usuario de cancelación";
            default -> clave;
        };
    }

    private static String nombreUsuario(String clave, String valor, java.util.Map<String, String> nombres) {
        if (valor == null || etiquetaCampo(clave).equals(clave) || !valor.matches("[0-9]+"))
            return valorVisible(valor);
        return nombres.computeIfAbsent(valor, id -> {
            try {
                veterinaria.entidad.Usuario usuario = new veterinaria.persistencia.UsuarioDAO()
                        .obtenerPorId(Integer.parseInt(id));
                if (usuario != null) {
                    veterinaria.entidad.Persona persona = usuario.getPersona();
                    if (persona != null) {
                        String nombre = ((persona.getNombre() == null ? "" : persona.getNombre()) + " "
                                + (persona.getApellido() == null ? "" : persona.getApellido())).strip();
                        if (!nombre.isBlank()) return nombre;
                    }
                    if (usuario.getNombreUsuario() != null && !usuario.getNombreUsuario().isBlank())
                        return usuario.getNombreUsuario();
                }
            } catch (RuntimeException ex) {
                // El evento debe seguir disponible aunque falle la consulta del usuario.
            }
            return "Usuario no disponible (ID " + id + ")";
        });
    }

    private static JPanel comparar(String antes, String despues, boolean hospitalizacion) {
        java.util.Map<String, String> previo = campos(antes);
        java.util.Map<String, String> posterior = campos(despues);
        if (previo == null || posterior == null) return null;
        java.util.Set<String> claves = new java.util.LinkedHashSet<>(previo.keySet());
        claves.addAll(posterior.keySet());
        JPanel panel = new JPanel(new MigLayout("insets 0, fillx, wrap 3, gapx 12, gapy 6",
                "[150!,fill][grow,fill][grow,fill]"));
        panel.setOpaque(false);
        for (String titulo : new String[]{"Campo", "Antes", "Después"}) {
            JLabel etiqueta = new JLabel(titulo);
            etiqueta.setFont(etiqueta.getFont().deriveFont(Font.BOLD));
            panel.add(etiqueta);
        }
        java.util.List<String> orden = new java.util.ArrayList<>(claves);
        orden.sort(java.util.Comparator.comparing(k -> java.util.Objects.equals(previo.get(k), posterior.get(k))));
        java.util.Map<String, String> nombres = new java.util.HashMap<>();
        for (String clave : orden) {
            boolean cambio = !java.util.Objects.equals(previo.get(clave), posterior.get(clave));
            panel.add(new JSeparator(), "span 3, growx, wrap");
            panel.add(texto(hospitalizacion ? etiquetaCampo(clave) : clave, 150), "aligny top");
            panel.add(texto(hospitalizacion ? nombreUsuario(clave, previo.get(clave), nombres) : valorVisible(previo.get(clave)), 280), "aligny top");
            JTextArea nuevo = texto(hospitalizacion ? nombreUsuario(clave, posterior.get(clave), nombres) : valorVisible(posterior.get(clave)), 280);
            if (cambio) nuevo.setFont(nuevo.getFont().deriveFont(Font.BOLD));
            panel.add(nuevo, "aligny top");
        }
        return panel;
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
