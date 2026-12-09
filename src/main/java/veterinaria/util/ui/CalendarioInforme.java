package veterinaria.util.ui;

import com.toedter.calendar.JDateChooser;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import javax.swing.*;

final class CalendarioInforme {
    private static final DateTimeFormatter MES =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es-AR"));
    private final JDateChooser campo;
    private final JPopupMenu popup = new JPopupMenu();
    private final JPanel contenido = new JPanel(new BorderLayout(0, 8));
    private YearMonth mes;

    private CalendarioInforme(JDateChooser campo) {
        this.campo = campo;
        contenido.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        popup.setLayout(new BorderLayout());
        popup.add(contenido);
    }

    static void instalar(JDateChooser campo) {
        if (Boolean.TRUE.equals(campo.getClientProperty("vetpro.calendarioInforme"))) return;
        campo.putClientProperty("vetpro.calendarioInforme", true);
        JButton boton = campo.getCalendarButton();
        for (var listener : boton.getActionListeners()) boton.removeActionListener(listener);
        CalendarioInforme calendario = new CalendarioInforme(campo);
        boton.addActionListener(e -> calendario.abrir());
    }

    private void abrir() {
        if (popup.isVisible()) {
            popup.setVisible(false);
            return;
        }
        LocalDate elegida = fechaElegida();
        mes = YearMonth.from(elegida == null ? LocalDate.now() : elegida);
        dibujar();
        popup.show(campo, 0, campo.getHeight());
    }

    private LocalDate fechaElegida() {
        Date fecha = campo.getDate();
        return fecha == null ? null : java.time.Instant.ofEpochMilli(fecha.getTime())
                .atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private void dibujar() {
        contenido.removeAll();
        JPanel encabezado = new JPanel(new BorderLayout());
        String titulo = mes.atDay(1).format(MES);
        JLabel etiqueta = new JLabel(titulo.substring(0, 1).toUpperCase(Locale.ROOT) + titulo.substring(1));
        etiqueta.setFont(etiqueta.getFont().deriveFont(java.awt.Font.BOLD));
        encabezado.add(etiqueta, BorderLayout.CENTER);
        JPanel navegacion = new JPanel(new GridLayout(1, 2, 3, 0));
        JButton anterior = new JButton("‹");
        JButton siguiente = new JButton("›");
        anterior.setToolTipText("Mes anterior");
        siguiente.setToolTipText("Mes siguiente");
        EstiloHibrido.botonesSutiles(anterior, siguiente);
        anterior.addActionListener(e -> cambiarMes(-1));
        siguiente.addActionListener(e -> cambiarMes(1));
        navegacion.add(anterior);
        navegacion.add(siguiente);
        encabezado.add(navegacion, BorderLayout.EAST);
        contenido.add(encabezado, BorderLayout.NORTH);

        JPanel dias = new JPanel(new GridLayout(7, 7, 2, 2));
        for (String nombre : new String[]{"lu", "ma", "mi", "ju", "vi", "sá", "do"}) {
            dias.add(new JLabel(nombre, SwingConstants.CENTER));
        }
        LocalDate seleccionada = fechaElegida();
        LocalDate hoy = LocalDate.now();
        int inicio = mes.atDay(1).getDayOfWeek().getValue() - 1;
        for (int celda = 0; celda < 42; celda++) {
            int numero = celda - inicio + 1;
            if (numero < 1 || numero > mes.lengthOfMonth()) {
                dias.add(new JLabel());
                continue;
            }
            LocalDate fecha = mes.atDay(numero);
            JButton dia = new JButton(String.valueOf(numero));
            dia.setPreferredSize(new java.awt.Dimension(34, 30));
            dia.setMargin(new java.awt.Insets(0, 0, 0, 0));
            if (fecha.equals(seleccionada)) EstiloHibrido.botonesPrimarios(dia);
            else if (fecha.equals(hoy)) EstiloHibrido.botonesSecundarios(dia);
            else EstiloHibrido.botonesSutiles(dia);
            dia.addActionListener(e -> seleccionar(fecha));
            dias.add(dia);
        }
        contenido.add(dias, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout());
        JButton irHoy = new JButton("Hoy");
        JButton limpiar = new JButton("Limpiar");
        EstiloHibrido.botonesSutiles(irHoy, limpiar);
        irHoy.addActionListener(e -> seleccionar(LocalDate.now()));
        limpiar.addActionListener(e -> seleccionar(null));
        pie.add(irHoy, BorderLayout.WEST);
        pie.add(limpiar, BorderLayout.EAST);
        contenido.add(pie, BorderLayout.SOUTH);
        contenido.revalidate();
        contenido.repaint();
    }

    private void cambiarMes(int paso) {
        mes = mes.plusMonths(paso);
        dibujar();
        popup.pack();
    }

    private void seleccionar(LocalDate fecha) {
        campo.setDate(fecha == null ? null : Date.from(fecha.atStartOfDay(ZoneId.systemDefault()).toInstant()));
        popup.setVisible(false);
        campo.getCalendarButton().requestFocusInWindow();
    }
}
