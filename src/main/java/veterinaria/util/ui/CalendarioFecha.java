package veterinaria.util.ui;

import com.toedter.calendar.JDateChooser;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/**
 * Calendario desplegable de VetPRO (diseño «B»): encabezado con mes y año,
 * flechas, días redondos, hoy marcado con un anillo, el día elegido en el
 * color de acento, vista de meses al tocar el título y los accesos «Hoy» y
 * «Limpiar». Reemplaza la ventana de JCalendar dentro de cada JDateChooser
 * (ver {@link DateChooserThemeSupport}); la fecha se sigue guardando con
 * {@link JDateChooser#setDate(Date)}, así que los formularios no cambian.
 */
public final class CalendarioFecha extends JPanel {

    private static final Locale ES = Locale.forLanguageTag("es-AR");
    private static final ZoneId ZONA = ZoneId.systemDefault();
    private static final String DIAS = "dias";
    private static final String MESES = "meses";
    private static final int CELDA_ANCHO = 36;
    private static final int CELDA_ALTO = 34;

    private final JDateChooser chooser;
    private final JPopupMenu popup;
    private final Paleta paleta;
    private final LocalDate hoy;
    private final LocalDate seleccion;
    private final LocalDate minimo;
    private final LocalDate maximo;

    private YearMonth vista;
    private boolean modoMeses;

    private final Celda titulo;
    private final Celda anterior;
    private final Celda siguiente;
    private final CardLayout cartas = new CardLayout();
    private final JPanel centro = new JPanel(cartas);
    private final List<Celda> dias = new ArrayList<>(42);
    private final List<Celda> meses = new ArrayList<>(12);

    /** Abre el calendario debajo del selector. */
    public static void mostrar(JDateChooser chooser) {
        if (chooser == null || !chooser.isEnabled() || !chooser.isShowing()) {
            return;
        }
        JPopupMenu popup = new JPopupMenu();
        // Swing instala los atajos de cierre solo en menús emergentes enfocables.
        popup.setFocusable(true);
        CalendarioFecha calendario = new CalendarioFecha(chooser, popup);
        popup.setBackground(calendario.paleta.fondo);
        popup.add(calendario);
        instalarCierreConEscape(popup);
        popup.show(chooser, 0, chooser.getHeight() + 2);
    }

    private static void instalarCierreConEscape(JPopupMenu popup) {
        KeyboardFocusManager teclado = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        // Un diálogo anfitrión puede tener su propio atajo de Escape para cancelar.
        KeyEventDispatcher cerrar = evento -> {
            if (evento.getID() != KeyEvent.KEY_PRESSED || evento.getKeyCode() != KeyEvent.VK_ESCAPE) {
                return false;
            }
            popup.setVisible(false);
            return true;
        };
        popup.addPopupMenuListener(new PopupMenuListener() {
            @Override public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                teclado.addKeyEventDispatcher(cerrar);
            }
            @Override public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                teclado.removeKeyEventDispatcher(cerrar);
            }
            @Override public void popupMenuCanceled(PopupMenuEvent e) {
                teclado.removeKeyEventDispatcher(cerrar);
            }
        });
    }

    CalendarioFecha(JDateChooser chooser, JPopupMenu popup) {
        super(new BorderLayout(0, 8));
        this.chooser = chooser;
        this.popup = popup;
        this.paleta = Paleta.actual();
        this.hoy = LocalDate.now(ZONA);
        this.seleccion = aLocalDate(chooser.getDate());
        this.minimo = aLocalDate(chooser.getMinSelectableDate());
        this.maximo = aLocalDate(chooser.getMaxSelectableDate());
        this.vista = YearMonth.from(seleccion != null ? seleccion : hoy);

        Font base = UIManager.getFont("Label.font");
        if (base == null) {
            base = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        }

        setOpaque(true);
        setBackground(paleta.fondo);
        setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));

        titulo = new Celda(Celda.Forma.REDONDEADA);
        titulo.setFont(base.deriveFont(Font.BOLD, base.getSize2D() + 1f));
        titulo.chevronAbajo = true;
        titulo.relleno = paleta.hover;
        titulo.setPreferredSize(new Dimension(150, 30));
        titulo.getAccessibleContext().setAccessibleName("Cambiar entre días y meses");
        titulo.addActionListener(e -> {
            modoMeses = !modoMeses;
            refrescar();
        });

        anterior = new Celda(Celda.Forma.REDONDEADA);
        anterior.flecha = -1;
        anterior.setPreferredSize(new Dimension(30, 30));
        anterior.addActionListener(e -> mover(-1));

        siguiente = new Celda(Celda.Forma.REDONDEADA);
        siguiente.flecha = 1;
        siguiente.setPreferredSize(new Dimension(30, 30));
        siguiente.addActionListener(e -> mover(1));

        JPanel izquierda = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        izquierda.setOpaque(false);
        izquierda.add(titulo);
        JPanel flechas = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        flechas.setOpaque(false);
        flechas.add(anterior);
        flechas.add(siguiente);
        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        cabecera.add(izquierda, BorderLayout.WEST);
        cabecera.add(flechas, BorderLayout.EAST);
        add(cabecera, BorderLayout.NORTH);

        centro.setOpaque(false);
        centro.add(crearVistaDias(base), DIAS);
        centro.add(crearVistaMeses(base), MESES);
        centro.addMouseWheelListener(e -> mover(e.getWheelRotation() > 0 ? 1 : -1));
        add(centro, BorderLayout.CENTER);

        Celda btnHoy = new Celda(Celda.Forma.REDONDEADA);
        btnHoy.setText("Hoy");
        btnHoy.setFont(base.deriveFont(Font.BOLD));
        btnHoy.colorTexto = paleta.textoAcento;
        btnHoy.setPreferredSize(new Dimension(64, 30));
        btnHoy.addActionListener(e -> {
            if (dentroDeRango(hoy)) {
                elegir(hoy);
            } else {
                vista = YearMonth.from(hoy);
                modoMeses = false;
                refrescar();
            }
        });

        Celda btnLimpiar = new Celda(Celda.Forma.REDONDEADA);
        btnLimpiar.setText("Limpiar");
        btnLimpiar.setFont(base);
        btnLimpiar.colorTexto = paleta.tenue;
        btnLimpiar.setPreferredSize(new Dimension(76, 30));
        btnLimpiar.addActionListener(e -> {
            chooser.setDate(null);
            cerrar();
        });

        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, paleta.borde),
                BorderFactory.createEmptyBorder(8, 0, 0, 0)));
        pie.add(btnHoy, BorderLayout.WEST);
        pie.add(btnLimpiar, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);

        refrescar();
    }

    private JComponent crearVistaDias(Font base) {
        JPanel cabeza = new JPanel(new GridLayout(1, 7));
        cabeza.setOpaque(false);
        Font chica = base.deriveFont(Font.PLAIN, Math.max(10f, base.getSize2D() - 2f));
        for (int i = 0; i < 7; i++) {
            DayOfWeek dia = DayOfWeek.MONDAY.plus(i);
            String nombre = dia.getDisplayName(TextStyle.SHORT, ES).replace(".", "");
            JLabel etiqueta = new JLabel(nombre.length() > 2 ? nombre.substring(0, 2) : nombre, SwingConstants.CENTER);
            etiqueta.setFont(chica);
            etiqueta.setForeground(paleta.tenue);
            etiqueta.setPreferredSize(new Dimension(CELDA_ANCHO, 24));
            cabeza.add(etiqueta);
        }

        JPanel grilla = new JPanel(new GridLayout(6, 7, 0, 2));
        grilla.setOpaque(false);
        for (int i = 0; i < 42; i++) {
            Celda celda = new Celda(Celda.Forma.CIRCULO);
            celda.setFont(base);
            celda.setPreferredSize(new Dimension(CELDA_ANCHO, CELDA_ALTO));
            celda.addActionListener(e -> {
                Object valor = celda.getClientProperty(LocalDate.class);
                if (valor instanceof LocalDate fecha) {
                    elegir(fecha);
                }
            });
            dias.add(celda);
            grilla.add(celda);
        }

        JPanel panel = new JPanel(new BorderLayout(0, 2));
        panel.setOpaque(false);
        panel.add(cabeza, BorderLayout.NORTH);
        panel.add(grilla, BorderLayout.CENTER);
        return panel;
    }

    private JComponent crearVistaMeses(Font base) {
        JPanel grilla = new JPanel(new GridLayout(4, 3, 8, 8));
        grilla.setOpaque(false);
        grilla.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        for (Month mes : Month.values()) {
            Celda celda = new Celda(Celda.Forma.PILDORA);
            celda.setFont(base);
            String corto = mes.getDisplayName(TextStyle.SHORT, ES).replace(".", "");
            if (corto.length() > 3) {
                corto = corto.substring(0, 3);
            }
            celda.setText(mayuscula(corto));
            celda.getAccessibleContext().setAccessibleName(mayuscula(mes.getDisplayName(TextStyle.FULL, ES)));
            celda.addActionListener(e -> {
                vista = YearMonth.of(vista.getYear(), mes);
                modoMeses = false;
                refrescar();
            });
            meses.add(celda);
            grilla.add(celda);
        }
        return grilla;
    }

    private void mover(int paso) {
        vista = modoMeses ? vista.plusYears(paso) : vista.plusMonths(paso);
        refrescar();
    }

    private void refrescar() {
        String nombreMes = mayuscula(vista.getMonth().getDisplayName(TextStyle.FULL, ES));
        titulo.setText(modoMeses ? String.valueOf(vista.getYear()) : nombreMes + " " + vista.getYear());
        anterior.getAccessibleContext().setAccessibleName(modoMeses ? "Año anterior" : "Mes anterior");
        siguiente.getAccessibleContext().setAccessibleName(modoMeses ? "Año siguiente" : "Mes siguiente");
        anterior.setToolTipText(anterior.getAccessibleContext().getAccessibleName());
        siguiente.setToolTipText(siguiente.getAccessibleContext().getAccessibleName());

        LocalDate primero = vista.atDay(1);
        int desfase = primero.getDayOfWeek().getValue() - 1;
        int total = vista.lengthOfMonth();
        for (int i = 0; i < dias.size(); i++) {
            Celda celda = dias.get(i);
            int numero = i - desfase + 1;
            if (numero < 1 || numero > total) {
                celda.putClientProperty(LocalDate.class, null);
                celda.setText(null);
                celda.setEnabled(false);
                celda.relleno = null;
                celda.anillo = false;
                celda.setFocusable(false);
                continue;
            }
            LocalDate fecha = vista.atDay(numero);
            boolean elegido = fecha.equals(seleccion);
            boolean esHoy = fecha.equals(hoy);
            boolean habilitado = dentroDeRango(fecha);
            celda.putClientProperty(LocalDate.class, fecha);
            celda.setText(String.valueOf(numero));
            celda.setEnabled(habilitado);
            celda.relleno = elegido ? paleta.acento : null;
            celda.colorTexto = elegido ? paleta.sobreAcento : (habilitado ? paleta.texto : paleta.deshabilitado);
            celda.anillo = esHoy && !elegido;
            celda.negrita = elegido || esHoy;
            celda.getAccessibleContext().setAccessibleName(numero + " de "
                    + fecha.getMonth().getDisplayName(TextStyle.FULL, ES) + " de " + fecha.getYear());
        }

        for (Celda celda : meses) {
            int indice = meses.indexOf(celda);
            boolean actual = indice == vista.getMonthValue() - 1;
            celda.relleno = actual ? paleta.acento : null;
            celda.colorTexto = actual ? paleta.sobreAcento : paleta.texto;
            celda.negrita = actual;
        }

        cartas.show(centro, modoMeses ? MESES : DIAS);
        repaint();
    }

    private boolean dentroDeRango(LocalDate fecha) {
        return (minimo == null || !fecha.isBefore(minimo)) && (maximo == null || !fecha.isAfter(maximo));
    }

    /** Conserva la hora de la fecha anterior (como hacía JCalendar) y cambia solo el día. */
    private void elegir(LocalDate fecha) {
        Calendar calendario = Calendar.getInstance();
        Date actual = chooser.getDate();
        if (actual != null) {
            calendario.setTime(actual);
        }
        calendario.set(fecha.getYear(), fecha.getMonthValue() - 1, fecha.getDayOfMonth());
        chooser.setDate(calendario.getTime());
        cerrar();
    }

    private void cerrar() {
        popup.setVisible(false);
        Component editor = chooser.getDateEditor().getUiComponent();
        if (editor != null) {
            editor.requestFocusInWindow();
        }
    }

    static LocalDate aLocalDate(Date fecha) {
        if (fecha == null) {
            return null;
        }
        return fecha.toInstant().atZone(ZONA).toLocalDate();
    }

    private static String mayuscula(String texto) {
        if (texto == null || texto.isEmpty()) {
            return texto;
        }
        return texto.substring(0, 1).toUpperCase(ES) + texto.substring(1);
    }

    /** Colores del calendario, tomados del tema activo (claro u oscuro). */
    static final class Paleta {
        final Color fondo;
        final Color texto;
        final Color tenue;
        final Color acento;
        final Color sobreAcento;
        final Color textoAcento;
        final Color anillo;
        final Color hover;
        final Color borde;
        final Color deshabilitado;

        private Paleta(boolean oscuro) {
            Color panel = color("Panel.background", oscuro ? new Color(49, 62, 74) : new Color(250, 250, 250));
            texto = color("Label.foreground", oscuro ? new Color(240, 240, 240) : new Color(60, 60, 60));
            tenue = color("App.muted.foreground", oscuro ? new Color(0xB9C3CD) : new Color(0x53606E));
            acento = color("App.accent.orange", oscuro ? new Color(0xFF9F0A) : new Color(0xFF9500));
            borde = color("App.borderColor", color("Component.borderColor",
                    oscuro ? new Color(0x4E5C69) : new Color(0xD9DFE5)));
            fondo = oscuro ? mezclar(panel, Color.WHITE, 0.05f) : Color.WHITE;
            sobreAcento = new Color(0x1A1A1A);
            textoAcento = oscuro ? new Color(0xFFB240) : new Color(0xB35F00);
            anillo = oscuro ? acento : new Color(0xB35F00);
            hover = oscuro ? mezclar(fondo, Color.WHITE, 0.08f) : new Color(0xEEF2F6);
            deshabilitado = mezclar(texto, fondo, 0.6f);
        }

        static Paleta actual() {
            return new Paleta(UIManager.getBoolean("laf.dark"));
        }

        private static Color color(String clave, Color porDefecto) {
            Color c = UIManager.getColor(clave);
            return c != null ? new Color(c.getRGB(), true) : porDefecto;
        }

        static Color mezclar(Color a, Color b, float proporcionB) {
            float p = Math.max(0f, Math.min(1f, proporcionB));
            return new Color(
                    Math.round(a.getRed() + (b.getRed() - a.getRed()) * p),
                    Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * p),
                    Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * p));
        }
    }

    /** Botón plano del calendario: días, meses, flechas y accesos del pie. */
    static final class Celda extends JButton {

        enum Forma { CIRCULO, REDONDEADA, PILDORA }

        private final Forma forma;
        Color relleno;
        Color colorTexto;
        boolean anillo;
        boolean negrita;
        boolean chevronAbajo;
        int flecha;

        Celda(Forma forma) {
            this.forma = forma;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFocusable(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setMargin(new java.awt.Insets(0, 0, 0, 0));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        public void updateUI() {
            super.updateUI();
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                Paleta paleta = paletaDe(this);
                int w = getWidth();
                int h = getHeight();
                boolean activo = isEnabled() && (getText() != null || flecha != 0);
                Color fondoActual = relleno;
                if (activo && getModel().isRollover() && relleno == null) {
                    fondoActual = paleta.hover;
                } else if (activo && getModel().isRollover() && forma == Forma.REDONDEADA && relleno != null) {
                    fondoActual = Paleta.mezclar(relleno, Color.WHITE, 0.06f);
                }

                java.awt.Shape figura;
                if (forma == Forma.CIRCULO) {
                    int d = Math.min(w, h);
                    figura = new java.awt.geom.Ellipse2D.Float((w - d) / 2f, (h - d) / 2f, d, d);
                } else if (forma == Forma.PILDORA) {
                    float alto = Math.min(h, 38f);
                    float ancho = Math.min(w, 72f);
                    figura = new RoundRectangle2D.Float((w - ancho) / 2f, (h - alto) / 2f, ancho, alto, alto, alto);
                } else {
                    figura = new RoundRectangle2D.Float(0, 0, w, h, 10, 10);
                }
                if (fondoActual != null) {
                    g2.setColor(fondoActual);
                    g2.fill(figura);
                }
                if (anillo) {
                    int d = Math.min(w, h) - 2;
                    g2.setColor(paleta.anillo);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.draw(new java.awt.geom.Ellipse2D.Float((w - d) / 2f, (h - d) / 2f, d, d));
                }

                Color tinta = colorTexto != null ? colorTexto : (isEnabled() ? paleta.texto : paleta.deshabilitado);
                g2.setColor(tinta);

                if (flecha != 0) {
                    dibujarChevron(g2, w / 2f, h / 2f, 5f, flecha < 0 ? 180 : 0);
                    return;
                }
                String texto = getText();
                if (texto == null || texto.isEmpty()) {
                    return;
                }
                Font fuente = getFont();
                if (negrita && !fuente.isBold()) {
                    fuente = fuente.deriveFont(Font.BOLD);
                }
                g2.setFont(fuente);
                FontMetrics fm = g2.getFontMetrics();
                int anchoTexto = fm.stringWidth(texto);
                int extra = chevronAbajo ? 16 : 0;
                int x = forma == Forma.REDONDEADA && chevronAbajo ? 10 : (w - anchoTexto - extra) / 2;
                int y = (h - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(texto, x, y);
                if (chevronAbajo) {
                    dibujarChevron(g2, x + anchoTexto + 10f, h / 2f, 4f, 90);
                }
            } finally {
                g2.dispose();
            }
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            if (chevronAbajo && getText() != null) {
                FontMetrics fm = getFontMetrics(getFont());
                d = new Dimension(fm.stringWidth(getText()) + 36, Math.max(d.height, 30));
            }
            return d;
        }

        /** Chevron «>» girado: 0 derecha, 90 abajo, 180 izquierda. */
        private static void dibujarChevron(Graphics2D g2, float cx, float cy, float r, int grados) {
            Graphics2D g = (Graphics2D) g2.create();
            try {
                g.translate(cx, cy);
                g.rotate(Math.toRadians(grados));
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D p = new Path2D.Float();
                p.moveTo(-r / 2f, -r);
                p.lineTo(r / 2f, 0);
                p.lineTo(-r / 2f, r);
                g.draw(p);
            } finally {
                g.dispose();
            }
        }

        private static Paleta paletaDe(Component c) {
            for (Component p = c; p != null; p = p.getParent()) {
                if (p instanceof CalendarioFecha cal) {
                    return cal.paleta;
                }
            }
            return Paleta.actual();
        }
    }

    /** Ícono de calendario de línea para el botón dentro del campo de fecha. */
    static final class IconoCalendario implements Icon {

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                Color color = c != null && !c.isEnabled()
                        ? UIManager.getColor("Label.disabledForeground")
                        : UIManager.getColor("App.muted.foreground");
                if (color == null) {
                    color = c != null ? c.getForeground() : Color.GRAY;
                }
                g2.setColor(color);
                g2.translate(x, y);
                g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new RoundRectangle2D.Float(2f, 3.5f, 12f, 11f, 3f, 3f));
                g2.draw(new java.awt.geom.Line2D.Float(2f, 7.5f, 14f, 7.5f));
                g2.draw(new java.awt.geom.Line2D.Float(5.5f, 1.5f, 5.5f, 4.5f));
                g2.draw(new java.awt.geom.Line2D.Float(10.5f, 1.5f, 10.5f, 4.5f));
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    }
}
