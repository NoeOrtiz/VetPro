package veterinaria.util.ui;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.border.LineBorder;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

/**
 * Puente entre el estilo visual del compañero y los formularios funcionales
 * originales. No modifica modelos, listeners, filtros, columnas, ni permisos.
 */
public final class EstiloHibrido {
    public static final int ALTO_BOTON_ACCION = 34;
    private EstiloHibrido() {}

    private static boolean centradoDialogosInstalado;

    /** Área útil del monitor de la ventana propietaria, sin barras del sistema. */
    public static java.awt.Rectangle areaUtilDialogo(java.awt.Window ventana) {
        java.awt.Window propietario = ventana.getOwner();
        java.awt.GraphicsConfiguration gc = propietario != null
                ? propietario.getGraphicsConfiguration() : ventana.getGraphicsConfiguration();
        if (gc == null) gc = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration();
        java.awt.Rectangle area = new java.awt.Rectangle(gc.getBounds());
        java.awt.Insets margenes = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc);
        area.x += margenes.left;
        area.y += margenes.top;
        area.width -= margenes.left + margenes.right;
        area.height -= margenes.top + margenes.bottom;
        return area;
    }

    /** Centrar en el monitor, no en el campo ni en el panel que abre el diálogo. */
    public static void centrarDialogo(javax.swing.JDialog dialogo) {
        java.awt.Rectangle area = areaUtilDialogo(dialogo);
        int x = area.x + Math.max(0, (area.width - dialogo.getWidth()) / 2);
        int y = area.y + Math.max(0, (area.height - dialogo.getHeight()) / 2);
        if (dialogo.getX() != x || dialogo.getY() != y) dialogo.setLocation(x, y);
    }

    /** Política general para ventanas flotantes nuevas y reutilizadas de VetPRO. */
    public static synchronized void instalarCentradoDialogos() {
        if (centradoDialogosInstalado) return;
        centradoDialogosInstalado = true;
        java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(evento -> {
            boolean apertura = evento.getID() == java.awt.event.ComponentEvent.COMPONENT_SHOWN
                    || evento.getID() == java.awt.event.WindowEvent.WINDOW_OPENED;
            if (apertura && evento.getSource() instanceof javax.swing.JDialog dialogo
                    && dialogo.isShowing()) {
                centrarDialogo(dialogo);
            }
        }, java.awt.AWTEvent.COMPONENT_EVENT_MASK | java.awt.AWTEvent.WINDOW_EVENT_MASK);
    }

    public static void superficies(JPanel... paneles) {
        if (paneles == null) return;
        for (JPanel p : paneles) {
            if (p != null && p.isOpaque()) aplicarClase(p, "hibridoSuperficie");
        }
    }

    public static void tituloPrincipal(JLabel... etiquetas) {
        for (JLabel etiqueta : etiquetas) {
            etiqueta.setFont(etiqueta.getFont().deriveFont(java.awt.Font.BOLD, 18f));
        }
    }

    public static void titulos(JLabel... etiquetas) {
        if (etiquetas == null) return;
        for (JLabel l : etiquetas) if (l != null) aplicarClase(l, "hibridoTitulo");
    }

    /** Conserva el ancho natural de las acciones y hace lugar para las filas necesarias. */
    public static JPanel filaAcciones() {
        JPanel panel = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 4) {
            @Override
            public Dimension preferredLayoutSize(java.awt.Container contenedor) {
                Dimension preferido = super.preferredLayoutSize(contenedor);
                int ancho = contenedor.getWidth();
                if (ancho <= 0 || ancho >= preferido.width) return preferido;

                int disponible = ancho - 2 * getHgap();
                int anchoFila = 0;
                int altoFila = 0;
                int alto = getVgap();
                for (Component componente : contenedor.getComponents()) {
                    if (!componente.isVisible()) continue;
                    Dimension medida = componente.getPreferredSize();
                    int necesario = anchoFila == 0 ? medida.width : getHgap() + medida.width;
                    if (anchoFila > 0 && anchoFila + necesario > disponible) {
                        alto += altoFila + getVgap();
                        anchoFila = 0;
                        altoFila = 0;
                        necesario = medida.width;
                    }
                    anchoFila += necesario;
                    altoFila = Math.max(altoFila, medida.height);
                }
                return new Dimension(ancho, alto + altoFila + getVgap());
            }
        });
        panel.setOpaque(false);
        panel.addComponentListener(new java.awt.event.ComponentAdapter() {
            private int anchoAnterior;

            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (anchoAnterior == panel.getWidth()) return;
                anchoAnterior = panel.getWidth();
                panel.revalidate();
            }
        });
        return panel;
    }

    public static void iconosBoton(String archivo, JButton... botones) {
        for (JButton boton : botones) {
            boton.setIcon(new com.formdev.flatlaf.extras.FlatSVGIcon("veterinaria/icon/svg/" + archivo, 0.70f));
            boton.setIconTextGap(6);
        }
    }

    public static void botonesPrimarios(JButton... botones) {
        botonesConClase("hibridoPrimario", false, botones);
    }

    public static void estilizarAccionOperacion(JButton boton, String archivoIcono) {
        boton.putClientProperty("FlatLaf.style",
                "arc: 10; background: #647480; foreground: #FFFFFF; "
                + "hoverBackground: #71838F; pressedBackground: #536570; "
                + "disabledBackground: #45525C; disabledText: #C2CBD1; margin: 4,12,4,12");
        var icono = new com.formdev.flatlaf.extras.FlatSVGIcon("veterinaria/icon/svg/" + archivoIcono, 0.85f);
        icono.setColorFilter(new com.formdev.flatlaf.extras.FlatSVGIcon.ColorFilter(
                color -> boton.isEnabled() ? java.awt.Color.WHITE : new java.awt.Color(0xC2CBD1)));
        boton.setIcon(icono);
        boton.setDisabledIcon(icono);
        boton.setIconTextGap(7);
    }

    public static void botonesSecundarios(JButton... botones) {
        botonesConClase("hibridoSecundario", false, botones);
    }

    public static void botonesPeligro(JButton... botones) {
        botonesConClase("hibridoPeligro", false, botones);
    }

    public static void botonesSutiles(JButton... botones) {
        botonesConClase("hibridoSutil", true, botones);
    }

    public static void instalarEstiloCancelar() {
        java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(evento -> {
            if (!(evento instanceof java.awt.event.HierarchyEvent cambio)
                    || (cambio.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) == 0
                    || !(cambio.getComponent() instanceof JButton boton) || !boton.isShowing()
                    || !"Cancelar".equalsIgnoreCase(boton.getText())
                    || javax.swing.SwingUtilities.getAncestorOfClass(javax.swing.JFileChooser.class, boton) != null
                    || javax.swing.SwingUtilities.getAncestorOfClass(javax.swing.JOptionPane.class, boton) != null) {
                return;
            }
            botonesConClase("hibridoCancelar", false, boton);
            boton.setContentAreaFilled(true);
            boton.setBorderPainted(true);
            iconosBoton("cancelar_usuario.svg", boton);
            Dimension natural = boton.getUI().getPreferredSize(boton);
            Dimension actual = boton.getPreferredSize();
            int alto = com.formdev.flatlaf.util.UIScale.scale(ALTO_BOTON_ACCION);
            boton.setPreferredSize(new Dimension(Math.max(actual.width, natural.width),
                    Math.max(actual.height, alto)));
        }, java.awt.AWTEvent.HIERARCHY_EVENT_MASK);
    }

    private static void botonesConClase(String clase, boolean sinBorde, JButton... botones) {
        if (botones == null) return;
        for (JButton boton : botones) {
            if (boton == null) continue;
            aplicarClase(boton, clase);
            if (sinBorde) boton.putClientProperty(
                    FlatClientProperties.BUTTON_TYPE,
                    FlatClientProperties.BUTTON_TYPE_BORDERLESS);
            else boton.putClientProperty(FlatClientProperties.BUTTON_TYPE, null);
        }
    }

    public static void alturaAcciones(JButton... botones) {
        for (JButton boton : botones) {
            boton.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, ALTO_BOTON_ACCION);
        }
    }

    /** Tamaño natural de Buscar, con margen para texto e icono en informes de Caja. */
    public static void dimensionBuscarInforme(JButton boton) {
        alturaAcciones(boton);
        Dimension natural = boton.getPreferredSize();
        int ancho = Math.max(natural.width, com.formdev.flatlaf.util.UIScale.scale(100));
        int alto = Math.max(natural.height, com.formdev.flatlaf.util.UIScale.scale(ALTO_BOTON_ACCION));
        boton.setPreferredSize(new Dimension(ancho, alto));
        boton.setMinimumSize(new Dimension(ancho, alto));
    }

    public static java.util.function.IntUnaryOperator envolverColumna(JTable tabla, int columna) {
        return envolverColumna(tabla, columna, null);
    }

    public static java.util.function.IntUnaryOperator envolverColumna(JTable tabla, int columna,
            javax.swing.JTextField busqueda) {
        javax.swing.table.TableColumn datos = tabla.getColumnModel().getColumn(columna);
        datos.setCellRenderer(new veterinaria.vista.table.TableGradientCell() {
            @Override
            public Component getTableCellRendererComponent(JTable tabla, Object valor,
                    boolean seleccionado, boolean foco, int fila, int columnaVista) {
                super.getTableCellRendererComponent(tabla, valor, seleccionado, foco, fila, columnaVista);
                setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                String consulta = busqueda == null ? "" : busqueda.getText().trim();
                boolean prefijo = Boolean.TRUE.equals(tabla.getClientProperty("vetpro.busqueda.soloPrefijo"));
                setText(textoEnLineas(valor, datos.getWidth(), consulta, prefijo));
                setToolTipText(valor == null ? null : textoEnLineas(valor, 440));
                return this;
            }
        });
        JLabel medida = new JLabel();
        return fila -> {
            medida.setFont(tabla.getFont());
            String consulta = busqueda == null ? "" : busqueda.getText().trim();
            boolean prefijo = Boolean.TRUE.equals(tabla.getClientProperty("vetpro.busqueda.soloPrefijo"));
            medida.setText(textoEnLineas(tabla.getModel().getValueAt(fila, datos.getModelIndex()),
                    datos.getWidth(), consulta, prefijo));
            return Math.max(tabla.getRowHeight(), medida.getPreferredSize().height + 10);
        };
    }

    /** Salto explícito medido en píxeles Swing: evita recortes por el ancho CSS del renderer HTML. */
    public static java.util.function.IntUnaryOperator envolverColumnaAjustada(JTable tabla, int columna,
            javax.swing.JTextField busqueda) {
        return envolverColumnaAjustada(tabla, columna, busqueda, true);
    }

    /** Permite mostrar textos completos en varias líneas sin ayudas flotantes sobre las filas. */
    public static java.util.function.IntUnaryOperator envolverColumnaAjustada(JTable tabla, int columna,
            javax.swing.JTextField busqueda, boolean mostrarAyuda) {
        TableColumn datos = tabla.getColumnModel().getColumn(columna);
        var renderer = new veterinaria.vista.table.TableGradientCell(0) {
            @Override public Component getTableCellRendererComponent(JTable t, Object valor,
                    boolean seleccionado, boolean foco, int fila, int vista) {
                super.getTableCellRendererComponent(t, valor, seleccionado, foco, fila, vista);
                setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
                setText(textoAjustado(t, valor, datos.getWidth(), busqueda));
                String ayuda = java.util.Objects.toString(valor, "");
                setToolTipText(!mostrarAyuda || ayuda.isBlank() ? null
                        : ayuda.indexOf('\n') < 0 && t.getFontMetrics(t.getFont()).stringWidth(ayuda) <= 440
                        ? ayuda : textoAjustado(t, ayuda, 440, null));
                return this;
            }
        };
        datos.setCellRenderer(renderer);
        JLabel medida = new JLabel();
        medida.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        return fila -> {
            medida.setFont(tabla.getFont());
            medida.setText(textoAjustado(tabla, tabla.getModel().getValueAt(fila, datos.getModelIndex()),
                    datos.getWidth(), busqueda));
            return Math.max(tabla.getRowHeight(), medida.getPreferredSize().height + 3);
        };
    }

    private static String textoAjustado(JTable tabla, Object valor, int ancho, javax.swing.JTextField busqueda) {
        String texto = java.util.Objects.toString(valor, "");
        String consulta = busqueda == null ? "" : busqueda.getText().trim();
        String criterio = normalizarCoincidencia(consulta);
        int inicio = criterio.isEmpty() ? -1 : normalizarCoincidencia(texto).indexOf(criterio);
        boolean prefijo = Boolean.TRUE.equals(tabla.getClientProperty("vetpro.busqueda.soloPrefijo"));
        if (prefijo && inicio != 0) inicio = -1;
        int fin = inicio < 0 ? -1 : Math.min(texto.length(), inicio + consulta.length());
        java.awt.Font fuente = tabla.getFont();
        if (inicio >= 0) fuente = fuente.deriveFont(java.awt.Font.BOLD);
        java.awt.FontMetrics fm = tabla.getFontMetrics(fuente);
        int limite = Math.max(8, ancho - 16);
        StringBuilder html = new StringBuilder("<html>");
        int pos = 0;
        while (pos < texto.length()) {
            int salto = texto.indexOf('\n', pos);
            int hasta = salto < 0 ? texto.length() : salto;
            int corte = pos;
            int espacio = -1;
            while (corte < hasta) {
                int siguiente = corte + Character.charCount(texto.codePointAt(corte));
                if (corte > pos && fm.stringWidth(texto.substring(pos, siguiente)) > limite) break;
                corte = siguiente;
                if (Character.isWhitespace(texto.charAt(corte - 1))) espacio = corte;
            }
            if (corte < hasta && espacio > pos) corte = espacio;
            if (corte == pos && pos < hasta) corte += Character.charCount(texto.codePointAt(pos));
            int a = Math.max(pos, inicio), b = Math.min(corte, fin);
            if (inicio >= 0 && a < b) {
                html.append(escaparTextoTabla(texto.substring(pos, a)))
                    .append("<span style='color:#FFA500;font-weight:bold'>")
                    .append(escaparTextoTabla(texto.substring(a, b))).append("</span>")
                    .append(escaparTextoTabla(texto.substring(b, corte)));
            } else html.append(escaparTextoTabla(texto.substring(pos, corte)));
            pos = corte == hasta && salto >= 0 ? corte + 1 : corte;
            if (pos < texto.length()) html.append("<br>");
        }
        return html.append("</html>").toString();
    }

    private static String textoEnLineas(Object valor, int ancho) {
        return textoEnLineas(valor, ancho, "", false);
    }

    private static String textoEnLineas(Object valor, int ancho, String consulta, boolean prefijo) {
        String texto = java.util.Objects.toString(valor, "");
        String html = escaparTextoTabla(texto);
        if (!consulta.isEmpty()) {
            String normalizado = normalizarCoincidencia(texto);
            String criterio = normalizarCoincidencia(consulta);
            int inicio = criterio.isEmpty() ? -1 : normalizado.indexOf(criterio);
            int fin = inicio + consulta.length();
            if (inicio >= 0 && (!prefijo || inicio == 0) && fin <= texto.length()) {
                html = escaparTextoTabla(texto.substring(0, inicio))
                        + "<span style='color:#FFA500;font-weight:bold'>"
                        + escaparTextoTabla(texto.substring(inicio, fin)) + "</span>"
                        + escaparTextoTabla(texto.substring(fin));
            }
        }
        return "<html><div style='width:" + Math.max(12, ancho - 20) + "px'>" + html + "</div></html>";
    }

    private static String normalizarCoincidencia(String texto) {
        return java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
    }

    private static String escaparTextoTabla(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\n", "<br>");
    }

    public static javax.swing.JLayer<JScrollPane> tablaRedondeada(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(null);
        return new javax.swing.JLayer<>(scroll, new javax.swing.plaf.LayerUI<JScrollPane>() {
            @Override
            public void paint(Graphics graphics, JComponent componente) {
                Graphics2D recorte = (Graphics2D) graphics.create();
                try {
                    int arco = com.formdev.flatlaf.util.UIScale.scale(12);
                    recorte.clip(new java.awt.geom.RoundRectangle2D.Float(
                            0, 0, componente.getWidth(), componente.getHeight(), arco, arco));
                    super.paint(recorte, componente);
                } finally {
                    recorte.dispose();
                }
            }
        });
    }

    public static void bordeTablaSeleccion(JScrollPane scroll, boolean seleccionada) {
        Color borde = UIManager.getColor("Component.borderColor");
        if (borde == null) borde = new Color(64, 82, 95);
        Color color = seleccionada ? new Color(238, 153, 45) : borde;
        if (scroll.getBorder() instanceof LineBorder actual && actual.getLineColor().equals(color)
                && actual.getThickness() == 1 && actual.getRoundedCorners()) {
            return;
        }
        scroll.setBorder(BorderFactory.createLineBorder(color, 1, true));
    }

    /**
     * Conserva la casilla de selección y el modelo de columnas del original.
     * Solo copia dimensiones, bandas y visualización del estado de la otra UI.
     * Llamar después de configurar el modelo/renderizadores originales.
     */
    public static void tablaClientes(JTable tabla, int columnaEstadoModelo) {
        if (tabla == null || tabla.getColumnModel() == null) return;
        tabla.setRowHeight(Math.max(32, tabla.getRowHeight()));
        tabla.setShowGrid(false);
        tabla.setIntercellSpacing(new Dimension(0, 0));
        tabla.setRowMargin(0);
        tabla.getColumnModel().setColumnMargin(0);
        // La misma paleta para todas las columnas, incluida la selección.
        tabla.putClientProperty("vetpro.gradienteCompanero", Boolean.TRUE);
        tabla.setFillsViewportHeight(true);
        tabla.putClientProperty("FlatLaf.styleClass", "hibridoTabla");
        if (tabla.getTableHeader() != null) {
            Dimension original = tabla.getTableHeader().getPreferredSize();
            tabla.getTableHeader().setPreferredSize(
                    new Dimension(original == null ? 0 : original.width, 34));
            tabla.getTableHeader().setReorderingAllowed(false);
        }
        for (int i = 0; i < tabla.getColumnModel().getColumnCount(); i++) {
            TableColumn columna = tabla.getColumnModel().getColumn(i);
            int modelo = columna.getModelIndex();
            // Degradado de selección: sólo si no existe un renderer personalizado.
            // No sobreescribe el checkbox, los badges ni el resaltado del buscador.
            if (modelo != 0 && modelo != columnaEstadoModelo
                    && columna.getCellRenderer() == null) {
                columna.setCellRenderer(new veterinaria.vista.table.TableGradientCell(0));
            }
            if (modelo == columnaEstadoModelo) {
                columna.setCellRenderer(new EstadoClienteRenderer());
                break;
            }
        }
        tabla.repaint();
    }

    private static void aplicarClase(JComponent componente, String clase) {
        // Una clase de presentación por rol visual: no acumular estilos antiguos
        // que pueden impedir cambios de tema.
        componente.putClientProperty(FlatClientProperties.STYLE_CLASS, clase);
    }

    private static Color color(String key, Color fallback) {
        Color fromUI = UIManager.getColor(key);
        return fromUI == null ? fallback : fromUI;
    }

    /**
     * Píldora "Activo / Inactivo" como en la UI del compañero. La selección
     * continúa controlada por el checkbox y por el modelo original.
     */
    /** Etiquetas de inventario con la misma paleta y degradado del sistema. */
    public static void estadoStock(JTable tabla, int columnaModelo) {
        int vista = tabla.convertColumnIndexToView(columnaModelo);
        if (vista >= 0) tabla.getColumnModel().getColumn(vista).setCellRenderer(new EstadoClienteRenderer(true));
    }

    private static final class EstadoClienteRenderer extends JPanel
            implements TableCellRenderer {
        private final EstadoEtiqueta etiqueta = new EstadoEtiqueta();
        private boolean marcada;
        private int offsetX;
        private int anchoTabla;
        private Color inicioDegradado;
        private Color finDegradado;

        private final boolean stock;

        private EstadoClienteRenderer() { this(false); }

        private EstadoClienteRenderer(boolean stock) {
            super(new GridBagLayout());
            this.stock = stock;
            // Si JPanel queda opaco, tapa el degradado en la última columna.
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 4));
            add(etiqueta);
        }

        @Override
        public Component getTableCellRendererComponent(JTable tabla, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            String estado = value == null ? "" : String.valueOf(value).trim();
            boolean activo = estado.equalsIgnoreCase("Activo") || estado.equalsIgnoreCase("Activa");
            boolean inactivo = estado.equalsIgnoreCase("Inactivo") || estado.equalsIgnoreCase("Inactiva");
            if (stock) {
                activo = estado.equalsIgnoreCase("Stock normal");
                inactivo = estado.equalsIgnoreCase("Agotado") || estado.equalsIgnoreCase("Sin stock") || estado.equalsIgnoreCase("Stock negativo");
            }
            etiqueta.setText(estado);
            etiqueta.setFont(tabla.getFont().deriveFont(
                    Math.max(11f, tabla.getFont().getSize2D() - 1f)));
            etiqueta.fondo = activo
                    ? color("App.status.ok.background", new Color(31, 77, 58))
                    : inactivo
                        ? color("App.status.error.background", new Color(85, 52, 58))
                        : color("App.status.warning.background", new Color(87, 69, 32));
            etiqueta.setForeground(activo
                    ? color("App.status.ok.foreground", new Color(143, 227, 186))
                    : inactivo
                        ? color("App.status.error.foreground", new Color(243, 169, 169))
                        : color("App.status.warning.foreground", new Color(242, 205, 122)));
            setBackground(veterinaria.vista.table.TableRowAppearance.fondo(tabla, row));
            marcada = tabla.getColumnCount() > 0
                    && Boolean.TRUE.equals(tabla.getValueAt(row, 0));
            if (stock && marcada) {
                boolean oscuro = com.formdev.flatlaf.FlatLaf.isLafDark();
                etiqueta.fondo = oscuro ? new Color(255,255,255,46) : new Color(255,255,255,150);
                etiqueta.setForeground(oscuro ? Color.WHITE : new Color(35,39,45));
            }
            java.awt.Rectangle celda = tabla.getCellRect(row, column, true);
            offsetX = -celda.x;
            anchoTabla = Math.max(1, tabla.getWidth());
            inicioDegradado = veterinaria.vista.table.TableRowAppearance.inicio(tabla);
            finDegradado = veterinaria.vista.table.TableRowAppearance.fin(tabla);
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            veterinaria.vista.table.TableRowAppearance.pintar(
                    g, getWidth(), getHeight(), marcada, offsetX, anchoTabla,
                    inicioDegradado, finDegradado, getBackground());
            super.paintComponent(g);
        }
    }

    private static final class EstadoEtiqueta extends JLabel {
        private Color fondo = new Color(31, 77, 58);

        EstadoEtiqueta() {
            setHorizontalAlignment(JLabel.CENTER);
            setBorder(BorderFactory.createEmptyBorder(2, 9, 2, 9));
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fondo);
            g2.fillRoundRect(0, 1, getWidth(), Math.max(1, getHeight() - 2), 18, 18);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
