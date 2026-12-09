package veterinaria.vista;

import com.toedter.calendar.JDateChooser;
import java.util.Date;
import java.time.ZoneId;
import net.miginfocom.swing.MigLayout;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.util.ui.DateChooserThemeSupport;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import veterinaria.persistencia.ReciboDAO;
import veterinaria.servicio.ComprobantePdfService;
import veterinaria.util.PaginacionTablas;

/** Consulta de recibos con el patrón visual y de selección de Pacientes. */
public class PanelRecibosVenta extends JPanel {

    private static final DecimalFormat MONEDA = new DecimalFormat(
            "#,##0.00", new DecimalFormatSymbols(new Locale("es", "AR")));
    private final ReciboDAO reciboDAO = new ReciboDAO();
    private final ComprobantePdfService pdfService = new ComprobantePdfService();
    private final JDateChooser desde = new JDateChooser();
    private final JDateChooser hasta = new JDateChooser();
    private final javax.swing.JComboBox<String> medio = new javax.swing.JComboBox<>(new String[]{"Todos"});
    private final JTextField buscar = new JTextField(25);
    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Seleccionar", "Recibo", "Fecha", "Cliente", "Importe total"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return column == 0; }
        @Override public Class<?> getColumnClass(int column) {
            return column == 0 ? Boolean.class : String.class;
        }
    };
    private final JTable tabla = new JTable(modelo);
    private final PaginacionTablas paginacion;
    private boolean ajustandoSeleccion;

    public PanelRecibosVenta() {
        super(new BorderLayout(6, 6));
        setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12));

        JPanel encabezado = new JPanel(new MigLayout("insets 0, fillx, wrap", "[grow,fill]"));
        JLabel titulo = new JLabel("Ventas y recibos");
        EstiloHibrido.tituloPrincipal(titulo);
        encabezado.add(titulo);

        JPanel filtros = new JPanel(new MigLayout("insets 8 12, fillx, wrap 2",
                "[grow,fill,sg filtro][grow,fill,sg filtro]"));
        filtros.setBackground(tabla.getBackground());
        DateChooserThemeSupport.estiloInforme(desde);
        DateChooserThemeSupport.estiloInforme(hasta);
        filtros.add(new JLabel("Desde:"));
        filtros.add(new JLabel("Hasta:"));
        filtros.add(desde, "h 34!, wmin 0");
        filtros.add(hasta, "h 34!, wmin 0");
        filtros.add(new JLabel("Medio de pago:"));
        filtros.add(new JLabel("Cliente / recibo:"));
        filtros.add(medio, "h 34!, wmin 0");
        buscar.setToolTipText("Escribí el número de recibo o el nombre del cliente");
        filtros.add(buscar, "h 34!, wmin 0");
        encabezado.add(filtros, "growx");

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        JButton btnBuscar = new JButton("Buscar");
        EstiloHibrido.botonesPrimarios(btnBuscar);
        EstiloHibrido.iconosBoton("buscar_primario.svg", btnBuscar);
        JButton btnVer = new JButton("Ver recibo");
        EstiloHibrido.estilizarAccionOperacion(btnVer, "ver_recibo.svg");
        btnVer.setEnabled(false);
        tabla.getSelectionModel().addListSelectionListener(e -> btnVer.setEnabled(tabla.getSelectedRow() >= 0));
        EstiloHibrido.alturaAcciones(btnVer, btnBuscar);
        acciones.add(btnVer);
        acciones.add(btnBuscar);
        encabezado.add(acciones, "growx");
        add(encabezado, BorderLayout.NORTH);

        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowHeight(29);
        tabla.setFillsViewportHeight(true);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(85);
        tabla.getColumnModel().getColumn(0).setMaxWidth(110);
        // Mantener el degradado horizontal original de VetPRO.
        // Un renderer compartido permite que la transición sea continua
        // desde la primera hasta la última columna, sin repetir el color.
        veterinaria.vista.table.TableGradientCell degradado =
                new veterinaria.vista.table.TableGradientCell();
        for (int columna = 1; columna < tabla.getColumnCount(); columna++) {
            tabla.getColumnModel().getColumn(columna).setCellRenderer(degradado);
        }

        JPanel listado = new JPanel(new BorderLayout(0, 6));
        listado.add(new JScrollPane(tabla,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED), BorderLayout.CENTER);
        // La búsqueda y la paginación utilizan el mismo campo: filtro inmediato.
        paginacion = new PaginacionTablas(tabla, buscar, 15, 1, 2, 3, 4);
        paginacion.activarTamanoAdaptable();
        listado.add(paginacion.getControles(), BorderLayout.SOUTH);
        add(listado, BorderLayout.CENTER);

        // La casilla y el resaltado de JTable representan una única selección.
        modelo.addTableModelListener(e -> {
            if (ajustandoSeleccion || e.getType() != javax.swing.event.TableModelEvent.UPDATE
                    || e.getColumn() != 0 || e.getFirstRow() < 0) return;
            int filaModelo = e.getFirstRow();
            if (filaModelo >= modelo.getRowCount()) return;
            if (Boolean.TRUE.equals(modelo.getValueAt(filaModelo, 0))) {
                seleccionarUnico(filaModelo);
            } else if (tabla.getSelectedRow() >= 0
                    && tabla.convertRowIndexToModel(tabla.getSelectedRow()) == filaModelo) {
                tabla.clearSelection();
            }
        });
        tabla.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || ajustandoSeleccion) return;
            int vista = tabla.getSelectedRow();
            if (vista >= 0) {
                seleccionarUnico(tabla.convertRowIndexToModel(vista));
            }
        });

        // Al modificar el filtro (incluso al vaciarlo), quitar la selección anterior.
        // Se difiere para no alterar el modelo durante la notificación del documento.
        buscar.getDocument().addDocumentListener(new DocumentListener() {
            private void limpiarSeleccion() {
                SwingUtilities.invokeLater(() -> {
                    if (tabla.isEditing()) tabla.getCellEditor().stopCellEditing();
                    ajustandoSeleccion = true;
                    try {
                        tabla.clearSelection();
                        for (int i = 0; i < modelo.getRowCount(); i++) {
                            if (Boolean.TRUE.equals(modelo.getValueAt(i, 0))) {
                                modelo.setValueAt(Boolean.FALSE, i, 0);
                            }
                        }
                    } finally {
                        ajustandoSeleccion = false;
                        tabla.repaint();
                    }
                });
            }
            @Override public void insertUpdate(DocumentEvent e) { limpiarSeleccion(); }
            @Override public void removeUpdate(DocumentEvent e) { limpiarSeleccion(); }
            @Override public void changedUpdate(DocumentEvent e) { limpiarSeleccion(); }
        });

        btnVer.addActionListener(e -> abrirRecibo());
        tabla.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    abrirRecibo();
                }
            }
        });
        btnBuscar.addActionListener(e -> cargar());
        SwingUtilities.invokeLater(() -> {
            try {
                new veterinaria.controlador.MetodoPagoControlador().obtenerTodosLosMetodosPago().stream()
                        .map(veterinaria.entidad.MetodoPago::getNombre)
                        .filter(java.util.Objects::nonNull).distinct().sorted().forEach(medio::addItem);
            } catch (Exception ex) {
                veterinaria.util.AppLog.warn(PanelRecibosVenta.class, "No se pudieron cargar los medios de pago", ex);
            }
            cargar();
        });
    }

    private void seleccionarUnico(int filaModelo) {
        if (filaModelo < 0 || filaModelo >= modelo.getRowCount() || ajustandoSeleccion) return;
        ajustandoSeleccion = true;
        try {
            for (int i = 0; i < modelo.getRowCount(); i++) {
                boolean debeMarcarse = i == filaModelo;
                if (!Boolean.valueOf(debeMarcarse).equals(modelo.getValueAt(i, 0))) {
                    modelo.setValueAt(debeMarcarse, i, 0);
                }
            }
            int vista = tabla.convertRowIndexToView(filaModelo);
            if (vista >= 0 && vista < tabla.getRowCount()) {
                tabla.getSelectionModel().setSelectionInterval(vista, vista);
            }
        } finally {
            ajustandoSeleccion = false;
            tabla.repaint();
        }
    }

    private void cargar() {
        try {
            Date inicio = inicioDia(desde.getDate(), 0);
            Date fin = inicioDia(hasta.getDate(), 1);
            if (inicio != null && fin != null && !inicio.before(fin)) {
                JOptionPane.showMessageDialog(this, "La fecha Desde debe ser anterior o igual a Hasta.");
                return;
            }
            String seleccionado = (String) medio.getSelectedItem();
            List<Object[]> filas = reciboDAO.buscarRecibos("", inicio, fin,
                    "Todos".equals(seleccionado) ? null : seleccionado);
            modelo.setRowCount(0);
            SimpleDateFormat fecha = new SimpleDateFormat("dd/MM/yyyy HH:mm");
            for (Object[] r : filas) {
                String nombre = ((r[2] == null ? "" : r[2].toString()) + " "
                        + (r[3] == null ? "" : r[3].toString())).trim();
                String numero = String.format("RC-%06d", ((Number) r[0]).longValue());
                String total = "$ " + MONEDA.format((BigDecimal) r[4]);
                modelo.addRow(new Object[]{
                    false, numero, r[1] == null ? "-" : fecha.format(r[1]),
                    nombre.isEmpty() ? "Consumidor final" : nombre, total
                });
            }
            paginacion.actualizar();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "No se pudieron consultar los recibos: " + ex.getMessage(),
                    "Recibos de venta", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static Date inicioDia(Date fecha, int dias) {
        if (fecha == null) return null;
        ZoneId zona = ZoneId.systemDefault();
        return Date.from(java.time.Instant.ofEpochMilli(fecha.getTime()).atZone(zona).toLocalDate()
                .plusDays(dias).atStartOfDay(zona).toInstant());
    }

    private void abrirRecibo() {
        int filaVista = tabla.getSelectedRow();
        if (filaVista < 0) {
            JOptionPane.showMessageDialog(this, "Seleccioná un recibo de la tabla.");
            return;
        }
        int filaModelo = tabla.convertRowIndexToModel(filaVista);
        String numero = modelo.getValueAt(filaModelo, 1).toString();
        long id = Long.parseLong(numero.substring(3));
        try {
            File archivo = pdfService.generarReciboVentaPdf(id);
            pdfService.abrirArchivo(archivo);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "No se pudo abrir el comprobante: " + ex.getMessage(),
                    "Recibos de venta", JOptionPane.ERROR_MESSAGE);
        }
    }
}
