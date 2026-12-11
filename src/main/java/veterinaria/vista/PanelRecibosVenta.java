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
import veterinaria.reportes.impl.VentasRecibosXlsReporte;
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
    private final JLabel resumen = new JLabel();
    private final JButton btnDesglose = new JButton("Desglose por medio de pago");
    private final JButton btnExportar = new JButton("Exportar informe");
    private String desglose = "";
    private int cantidadVentas;
    private BigDecimal totalVendido = BigDecimal.ZERO;
    private BigDecimal totalCobrado = BigDecimal.ZERO;
    private BigDecimal totalFinanciado = BigDecimal.ZERO;
    private String etiquetaCobrado = "Cobrado";
    private java.util.Map<String, BigDecimal> distribucionPagos = new java.util.TreeMap<>();
    private List<VentasRecibosXlsReporte.Venta> ventasExcel = List.of();
    private java.util.Map<String, BigDecimal> distribucionExcel = new java.util.TreeMap<>();
    private String filtrosExcel = "";
    private final JTextField buscar = new JTextField(25);
    private final veterinaria.vista.componentes.SelectorTitularInforme cliente = veterinaria.vista.componentes.SelectorTitularInforme.clientes();
    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Seleccionar", "Recibo", "Fecha", "Cliente", "Total venta", "Medios de pago", "Cobrado", "Cuenta corriente"}, 0) {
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

        JPanel filtros = new JPanel(new MigLayout("insets 8 12, fillx, wrap 3",
                "[0:pref,grow,fill][0:pref,grow,fill][130:180:220,fill]"));
        filtros.setBackground(tabla.getBackground());
        Date hoy = new Date();
        desde.setDate(hoy);
        hasta.setDate(hoy);
        DateChooserThemeSupport.estiloInforme(desde);
        DateChooserThemeSupport.estiloInforme(hasta);
        filtros.add(new JLabel("Desde:"));
        filtros.add(new JLabel("Hasta:"));
        filtros.add(new JLabel("Recibo:"));
        filtros.add(desde, "h 34!, wmin 0");
        filtros.add(hasta, "h 34!, wmin 0");
        buscar.setToolTipText("Escribí el número de recibo");
        buscar.putClientProperty("JTextField.placeholderText", "Ej.: RC-000028");
        filtros.add(buscar, "h 34!, wmin 0");
        filtros.add(new JLabel("Medio de pago:"));
        filtros.add(new JLabel("Cliente:"), "span 2, wrap");
        filtros.add(medio, "h 34!, wmin 0");
        filtros.add(cliente, "span 2, growx, wmin 0");
        encabezado.add(filtros, "growx");

        JPanel acciones = EstiloHibrido.filaAcciones();
        JButton btnBuscar = new JButton("Buscar");
        EstiloHibrido.botonesPrimarios(btnBuscar);
        EstiloHibrido.iconosBoton("buscar_primario.svg", btnBuscar);
        JButton btnVer = new JButton("Ver recibo");
        EstiloHibrido.estilizarAccionOperacion(btnVer, "ver_recibo.svg");
        btnVer.setEnabled(false);
        tabla.getSelectionModel().addListSelectionListener(e -> btnVer.setEnabled(tabla.getSelectedRow() >= 0));
        JButton btnPagos = new JButton("Ver pagos");
        EstiloHibrido.estilizarAccionOperacion(btnPagos, "ver_recibo.svg");
        btnPagos.setEnabled(false);
        tabla.getSelectionModel().addListSelectionListener(e -> btnPagos.setEnabled(tabla.getSelectedRow() >= 0));
        btnPagos.addActionListener(e -> verPagos());
        JButton btnDevolucion = new JButton("Registrar devolución");
        EstiloHibrido.estilizarAccionOperacion(btnDevolucion, "devolucion.svg");
        btnDevolucion.setEnabled(false);
        var rol = veterinaria.util.SesionUsuario.getInstancia().getRol();
        btnDevolucion.setVisible(rol != null && "Administrador".equalsIgnoreCase(rol.getNombreRol()));
        tabla.getSelectionModel().addListSelectionListener(
                e -> btnDevolucion.setEnabled(tabla.getSelectedRow() >= 0));
        btnDevolucion.addActionListener(e -> registrarDevolucion());
        EstiloHibrido.estilizarAccionOperacion(btnExportar, "exportar.svg");
        btnExportar.setEnabled(false);
        btnExportar.addActionListener(e -> exportarInforme());
        EstiloHibrido.estilizarAccionOperacion(btnDesglose, "ver_recibo.svg");
        btnDesglose.setEnabled(false);
        btnDesglose.addActionListener(e -> mostrarDesglose());
        EstiloHibrido.alturaAcciones(btnDesglose, btnPagos, btnVer, btnDevolucion, btnExportar, btnBuscar);
        EstiloHibrido.dimensionBuscarInforme(btnBuscar);
        acciones.add(btnPagos);
        acciones.add(btnVer);
        acciones.add(btnDevolucion);
        acciones.add(btnExportar);
        acciones.add(btnBuscar);
        JPanel barra = new JPanel(new BorderLayout(8, 0));
        JPanel accionesIzquierda = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        accionesIzquierda.setOpaque(false);
        accionesIzquierda.add(btnDesglose);
        barra.add(accionesIzquierda, BorderLayout.WEST);
        barra.add(acciones, BorderLayout.CENTER);
        encabezado.add(barra, "growx");
        add(encabezado, BorderLayout.NORTH);

        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowHeight(29);
        tabla.setFillsViewportHeight(true);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        tabla.getTableHeader().setReorderingAllowed(false);
        int[] anchos = {102, 100, 126, 206, 112, 170, 112, 145};
        for (int i = 0; i < anchos.length; i++) tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        tabla.getColumnModel().getColumn(0).setMinWidth(102);
        // Mantener el degradado horizontal original de VetPRO.
        // Un renderer compartido permite que la transición sea continua
        // desde la primera hasta la última columna, sin repetir el color.
        veterinaria.vista.table.TableGradientCell degradado =
                new veterinaria.vista.table.TableGradientCell();
        for (int columna = 1; columna < tabla.getColumnCount(); columna++) {
            tabla.getColumnModel().getColumn(columna).setCellRenderer(degradado);
        }

        var anchoImporte = tabla.getColumnModel().getColumn(6);
        anchoImporte.setMinWidth(115);
        var altoCliente = EstiloHibrido.envolverColumna(tabla, 3);
        var altoMedios = EstiloHibrido.envolverColumna(tabla, 5);
        JPanel listado = new JPanel(new BorderLayout(0, 6));
        listado.add(new JScrollPane(tabla,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED), BorderLayout.CENTER);
        paginacion = new PaginacionTablas(tabla, new JTextField(), 15);
        paginacion.activarTamanoAdaptable();
        paginacion.preservarRenderizadoresPersonalizados();
        paginacion.activarFilasMultilinea(fila -> Math.max(altoCliente.applyAsInt(fila), altoMedios.applyAsInt(fila)));
        JPanel pie = new JPanel(new BorderLayout(0, 5));
        pie.add(paginacion.getControles(), BorderLayout.NORTH);
        resumen.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 10, 8, 10));
        EstiloHibrido.titulos(resumen);
        resumen.setText("Ventas: 0   |   Total vendido: " + moneda(BigDecimal.ZERO)
                + "   |   Cobrado: " + moneda(BigDecimal.ZERO)
                + "   |   Cuenta corriente: " + moneda(BigDecimal.ZERO));
        JPanel resumenPie = new JPanel(new BorderLayout(6, 0));
        resumenPie.add(resumen, BorderLayout.CENTER);
        pie.add(resumenPie, BorderLayout.SOUTH);
        listado.add(pie, BorderLayout.SOUTH);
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
        buscar.addActionListener(e -> cargar());
        SwingUtilities.invokeLater(() -> {
            try {
                new veterinaria.controlador.MetodoPagoControlador().obtenerTodosLosMetodosPago().stream()
                        .map(veterinaria.entidad.MetodoPago::getNombre)
                        .filter(java.util.Objects::nonNull).distinct().sorted().forEach(medio::addItem);
            } catch (Exception ex) {
                veterinaria.util.AppLog.warn(PanelRecibosVenta.class, "No se pudieron cargar los medios de pago", ex);
            }
            // Los recibos se consultan únicamente cuando el usuario realiza una búsqueda.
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
            String filtroMedio = "Todos".equals(seleccionado) ? null : seleccionado;
            List<Object[]> filas = reciboDAO.buscarRecibos(buscar.getText(), inicio, fin, filtroMedio, cliente.idSeleccionado());
            List<Long> ids = filas.stream().map(fila -> ((Number) fila[0]).longValue()).toList();
            var financiacion = reciboDAO.importesFinanciadosPorRecibo(ids);
            java.util.Map<Long, java.util.Map<String, BigDecimal>> pagos = new java.util.HashMap<>();
            for (Object[] pago : reciboDAO.importesPagadosPorRecibo(ids)) {
                pagos.computeIfAbsent((Long) pago[0], id -> new java.util.TreeMap<>())
                        .put(java.util.Objects.toString(pago[1], "Sin medio"),
                                pago[2] instanceof BigDecimal importe ? importe : BigDecimal.ZERO);
            }
            java.util.Map<Long, StringBuilder> detallesExcel = new java.util.HashMap<>();
            for (Object[] pago : reciboDAO.detallesPagadosPorRecibo(ids)) {
                long idPago = ((Number) pago[0]).longValue();
                StringBuilder detallePago = detallesExcel.computeIfAbsent(idPago, id -> new StringBuilder());
                BigDecimal importePago = pago[2] instanceof BigDecimal importe ? importe : BigDecimal.ZERO;
                detallePago.append(java.util.Objects.toString(pago[1], "Sin medio"))
                        .append(": ").append(moneda(importePago));
                String referencia = java.util.Objects.toString(pago[3], "").strip();
                if (!referencia.isEmpty()) detallePago.append(" — Referencia: ").append(referencia);
                detallePago.append('\n');
            }
            var ventasConsultadas = new java.util.ArrayList<VentasRecibosXlsReporte.Venta>();
            java.util.Map<String, BigDecimal> distribucionCompleta = new java.util.TreeMap<>();
            String filtrosAplicados = "Desde " + fechaFiltro(desde.getDate())
                    + " hasta " + fechaFiltro(hasta.getDate())
                    + " | Medio: " + java.util.Objects.toString(seleccionado, "Todos")
                    + " | Cliente: " + cliente.nombreSeleccionado() + " | Recibo: " + buscar.getText().strip();
            modelo.setRowCount(0);
            SimpleDateFormat fecha = new SimpleDateFormat("dd/MM/yyyy HH:mm");
            BigDecimal vendido = BigDecimal.ZERO;
            BigDecimal cobrado = BigDecimal.ZERO;
            BigDecimal financiado = BigDecimal.ZERO;
            java.util.Map<String, BigDecimal> distribucion = new java.util.TreeMap<>();
            for (Object[] r : filas) {
                long id = ((Number) r[0]).longValue();
                String nombre = ((r[2] == null ? "" : r[2].toString()) + " "
                        + (r[3] == null ? "" : r[3].toString())).trim();
                BigDecimal totalVenta = r[4] instanceof BigDecimal importe ? importe : BigDecimal.ZERO;
                var porMedio = pagos.getOrDefault(id, java.util.Map.of());
                BigDecimal importeMedio = porMedio.entrySet().stream()
                        .filter(pago -> filtroMedio == null || filtroMedio.equals(pago.getKey()))
                        .map(java.util.Map.Entry::getValue).reduce(BigDecimal.ZERO, BigDecimal::add);
                porMedio.forEach((metodo, importe) -> {
                    if (filtroMedio == null || filtroMedio.equals(metodo)) {
                        distribucion.merge(metodo, importe, BigDecimal::add);
                    }
                });
                BigDecimal importeFinanciado = financiacion.getOrDefault(id, BigDecimal.ZERO);
                String medios = String.join(" / ", porMedio.keySet());
                if (importeFinanciado.signum() > 0) {
                    medios += (medios.isEmpty() ? "" : " / ") + "Cuenta corriente";
                }
                modelo.addRow(new Object[]{
                    false, String.format("RC-%06d", id), r[1] == null ? "-" : fecha.format(r[1]),
                    nombre.isEmpty() ? "Consumidor final" : nombre, moneda(totalVenta),
                    medios.isEmpty() ? "—" : medios, moneda(importeMedio), moneda(importeFinanciado)
                });
                porMedio.forEach((metodo, importe) -> distribucionCompleta.merge(metodo, importe, BigDecimal::add));
                StringBuilder detalleVenta = detallesExcel.getOrDefault(id, new StringBuilder());
                if (importeFinanciado.signum() != 0) {
                    detalleVenta.append("Financiación original en cuenta corriente: ")
                            .append(moneda(importeFinanciado)).append(" (no representa deuda actual).\n");
                }
                BigDecimal pagosRegistrados = porMedio.values().stream()
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (pagosRegistrados.add(importeFinanciado).compareTo(totalVenta) != 0) {
                    detalleVenta.append("El desglose histórico disponible no coincide con el total del recibo. Consultá el comprobante original.\n");
                }
                ventasConsultadas.add(new VentasRecibosXlsReporte.Venta(
                        String.format("RC-%06d", id), r[1] == null ? "-" : fecha.format(r[1]),
                        nombre.isEmpty() ? "Consumidor final" : nombre, totalVenta,
                        medios.isEmpty() ? "—" : medios, importeMedio, importeFinanciado, detalleVenta.toString()));
                vendido = vendido.add(totalVenta);
                cobrado = cobrado.add(importeMedio);
                financiado = financiado.add(importeFinanciado);
            }
            tabla.getColumnModel().getColumn(6).setHeaderValue(filtroMedio == null ? "Cobrado" : "Importe del medio");
            tabla.getTableHeader().repaint();
            resumen.setText("Ventas: " + filas.size() + "   |   Total vendido: " + moneda(vendido)
                    + (filtroMedio == null ? "   |   Cobrado: " : "   |   Cobrado por " + filtroMedio + ": ")
                    + moneda(cobrado) + "   |   Cuenta corriente: " + moneda(financiado));
            StringBuilder detalle = new StringBuilder(resumen.getText()).append("\n\n");
            distribucion.forEach((metodo, importe) ->
                    detalle.append(metodo).append(": ").append(moneda(importe)).append('\n'));
            if (financiado.signum() > 0) {
                detalle.append("\nCargado a cuenta corriente al vender: ").append(moneda(financiado));
            }
            if (filas.size() == 500) detalle.append("\n\nLa consulta muestra hasta 500 recibos. Acotá el período para consultar más.");
            desglose = detalle.toString();
            cantidadVentas = filas.size();
            totalVendido = vendido;
            totalCobrado = cobrado;
            totalFinanciado = financiado;
            etiquetaCobrado = filtroMedio == null ? "Cobrado" : "Cobrado por " + filtroMedio;
            distribucionPagos = new java.util.TreeMap<>(distribucion);
            ventasExcel = List.copyOf(ventasConsultadas);
            distribucionExcel = new java.util.TreeMap<>(distribucionCompleta);
            filtrosExcel = filtrosAplicados;
            btnDesglose.setEnabled(!filas.isEmpty());
            btnExportar.setEnabled(!filas.isEmpty());
            paginacion.actualizar();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "No se pudieron consultar los recibos: " + ex.getMessage(),
                    "Recibos de venta", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String moneda(BigDecimal importe) {
        return "$ " + MONEDA.format(importe);
    }

    private static String fechaFiltro(Date fecha) {
        return fecha == null ? "Sin fecha" : new SimpleDateFormat("yyyy-MM-dd").format(fecha);
    }

    private static Date inicioDia(Date fecha, int dias) {
        if (fecha == null) return null;
        ZoneId zona = ZoneId.systemDefault();
        return Date.from(java.time.Instant.ofEpochMilli(fecha.getTime()).atZone(zona).toLocalDate()
                .plusDays(dias).atStartOfDay(zona).toInstant());
    }

    private void verPagos() {
        int vista = tabla.getSelectedRow();
        if (vista < 0) return;
        int fila = tabla.convertRowIndexToModel(vista);
        String numero = modelo.getValueAt(fila, 1).toString();
        try {
            var recibo = reciboDAO.obtenerReciboConDetalles(Long.parseLong(numero.substring(3)));
            if (recibo == null) throw new IllegalStateException("Recibo no encontrado");
            JPanel contenido = new JPanel(new MigLayout("insets 20, fillx, wrap 1, gapy 14", "[grow,fill]"));
            JPanel cabecera = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 5", "[grow,fill]"));
            cabecera.setOpaque(false);
            cabecera.add(etiquetaSuave("Recibo   " + numero));
            cabecera.add(monto(modelo.getValueAt(fila, 4).toString(), 12f));
            cabecera.add(etiquetaSuave(modelo.getValueAt(fila, 2) + " — " + modelo.getValueAt(fila, 3)));
            contenido.add(cabecera);
            JPanel pagos = tarjeta("Medios de pago", "[0:pref,grow,fill]24[right]24[0:pref,grow,fill]");
            pagos.add(etiquetaSuave("Medio"));
            pagos.add(etiquetaSuave("Importe"), "right");
            pagos.add(etiquetaSuave("Detalle"), "wrap");
            separador(pagos, 3);
            boolean tienePagos = recibo.getMetodosPago() != null && !recibo.getMetodosPago().isEmpty();
            if (tienePagos) {
                for (var pago : recibo.getMetodosPago()) {
                    pagos.add(texto(pago.getMetodoPago() == null ? "Sin medio" : pago.getMetodoPago().getNombre()), "growx, wmin 0");
                    pagos.add(monto(moneda(pago.getMonto()), 2f), "right");
                    pagos.add(texto(pago.getReferencia() == null || pago.getReferencia().isBlank()
                            ? "—" : pago.getReferencia()), "growx, wmin 0, wrap");
                }
            }
            boolean financiado = !moneda(BigDecimal.ZERO).equals(modelo.getValueAt(fila, 7));
            if (!tienePagos && !financiado) {
                pagos.add(new JLabel("Sin cobros registrados al emitir el recibo."), "span 3, wrap");
            }
            contenido.add(pagos);
            if (financiado) {
                JPanel cuenta = tarjeta("Cuenta corriente", "[0:pref,grow,fill]24[right]");
                cuenta.add(new JLabel("Financiación original"));
                cuenta.add(monto(modelo.getValueAt(fila, 7).toString(), 5f), "right, wrap");
                cuenta.add(texto("Importe cargado al emitir el recibo. No representa la deuda actual."), "span 2, growx, wmin 0, wrap");
                contenido.add(cuenta);
            }
            mostrarDetalle("Pagos del recibo", contenido, 780);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudieron consultar los pagos del recibo.",
                    "Ventas y recibos", JOptionPane.ERROR_MESSAGE);
        }
    }

    private JPanel tarjeta(String titulo, String columnas) {
        JPanel tarjeta = new JPanel(new MigLayout("insets 18 20, fillx, gapy 12", columnas));
        tarjeta.setBackground(tabla.getBackground());
        JLabel etiqueta = new JLabel(titulo);
        EstiloHibrido.titulos(etiqueta);
        tarjeta.add(etiqueta, "span, wrap, gapbottom 4");
        return tarjeta;
    }

    private static JLabel monto(String valor, float aumento) {
        JLabel etiqueta = new JLabel(valor);
        etiqueta.setFont(etiqueta.getFont().deriveFont(java.awt.Font.BOLD,
                etiqueta.getFont().getSize2D() + aumento));
        return etiqueta;
    }

    private static JLabel etiquetaSuave(String valor) {
        JLabel etiqueta = new JLabel(valor);
        java.awt.Color color = javax.swing.UIManager.getColor("Label.disabledForeground");
        if (color != null) etiqueta.setForeground(color);
        return etiqueta;
    }

    private static void separador(JPanel panel, int columnas) {
        panel.add(new javax.swing.JSeparator(), "span " + columnas + ", growx, wrap");
    }

    private static javax.swing.JTextArea texto(String texto) {
        javax.swing.JTextArea area = new javax.swing.JTextArea(texto);
        area.setFont(javax.swing.UIManager.getFont("Label.font"));
        area.setForeground(javax.swing.UIManager.getColor("Label.foreground"));
        area.setEditable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        return area;
    }

    private static JPanel indicador(String nombre, String valor) {
        JPanel panel = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 6", "[grow,fill]"));
        panel.setOpaque(false);
        panel.add(etiquetaSuave(nombre));
        panel.add(monto(valor, 6f));
        return panel;
    }

    private void mostrarDesglose() {
        JPanel contenido = new JPanel(new MigLayout("insets 20, fillx, wrap 1, gapy 14", "[grow,fill]"));
        JPanel resumenVisual = tarjeta("Resumen de ventas", "[grow,fill]24[grow,fill]");
        resumenVisual.add(indicador("Ventas", Integer.toString(cantidadVentas)), "growx");
        resumenVisual.add(indicador("Total vendido", moneda(totalVendido)), "growx, wrap");
        separador(resumenVisual, 2);
        resumenVisual.add(indicador(etiquetaCobrado, moneda(totalCobrado)), "growx");
        resumenVisual.add(indicador("Cuenta corriente", moneda(totalFinanciado)), "growx, wrap");
        contenido.add(resumenVisual);

        JPanel medios = tarjeta("Medios de pago", "[0:pref,grow,fill]36[right]");
        medios.add(etiquetaSuave("Medio"));
        medios.add(etiquetaSuave("Importe"), "right, wrap");
        separador(medios, 2);
        if (distribucionPagos.isEmpty()) {
            medios.add(new JLabel("Sin cobros registrados para la consulta."), "span 2, wrap");
        } else {
            distribucionPagos.forEach((metodo, importe) -> {
                medios.add(new JLabel(metodo), "growx");
                medios.add(monto(moneda(importe), 3f), "right, wrap");
            });
        }
        separador(medios, 2);
        medios.add(new JLabel(etiquetaCobrado));
        medios.add(monto(moneda(totalCobrado), 6f), "right, wrap");
        contenido.add(medios);
        if (totalFinanciado.signum() > 0) {
            JPanel cuenta = tarjeta("Cuenta corriente", "[0:pref,grow,fill]24[right]");
            cuenta.add(texto("Cargado a cuenta corriente al vender"), "growx, wmin 0");
            cuenta.add(monto(moneda(totalFinanciado), 5f), "right, wrap");
            contenido.add(cuenta);
        }
        if (cantidadVentas == 500) {
            contenido.add(texto("La consulta muestra hasta 500 recibos. Acotá el período para consultar más."), "growx, wmin 0");
        }
        mostrarDetalle("Desglose por medio de pago", contenido, 760);
    }

    private void mostrarDetalle(String titulo, JPanel contenido, int anchoDeseado) {
        javax.swing.JDialog dialogo = new javax.swing.JDialog(SwingUtilities.getWindowAncestor(this),
                titulo, java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(javax.swing.JDialog.DISPOSE_ON_CLOSE);
        JScrollPane desplazamiento = new JScrollPane(contenido);
        desplazamiento.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        desplazamiento.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        desplazamiento.getVerticalScrollBar().setUnitIncrement(16);
        dialogo.add(desplazamiento, BorderLayout.CENTER);
        JButton cerrar = new JButton("Cerrar");
        EstiloHibrido.botonesPrimarios(cerrar);
        cerrar.addActionListener(e -> dialogo.dispose());
        dialogo.getRootPane().setDefaultButton(cerrar);
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 20, 12));
        acciones.add(cerrar);
        dialogo.add(acciones, BorderLayout.SOUTH);
        java.awt.GraphicsConfiguration gc = getGraphicsConfiguration();
        if (gc == null) gc = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration();
        java.awt.Rectangle pantalla = new java.awt.Rectangle(gc.getBounds());
        java.awt.Insets margenes = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc);
        pantalla.x += margenes.left;
        pantalla.y += margenes.top;
        pantalla.width -= margenes.left + margenes.right;
        pantalla.height -= margenes.top + margenes.bottom;
        int margen = 12;
        int ancho = Math.min(anchoDeseado, Math.max(1, pantalla.width - 2 * margen));
        int altoMaximo = Math.max(1, pantalla.height - 2 * margen);
        contenido.setSize(Math.max(1, ancho - 20), 0);
        desplazamiento.setPreferredSize(new java.awt.Dimension(ancho,
                Math.min(altoMaximo, Math.max(180, contenido.getPreferredSize().height + 10))));
        dialogo.pack();
        // Limitar la ventana completa, incluida la barra de título y el pie de acciones.
        // El contenido puede desplazarse; Cerrar siempre queda fuera del scroll.
        dialogo.setSize(Math.min(dialogo.getWidth(), ancho),
                Math.min(dialogo.getHeight(), altoMaximo));
        dialogo.setLocationRelativeTo(this);
        int xMin = pantalla.x + margen;
        int xMax = pantalla.x + pantalla.width - margen - dialogo.getWidth();
        int yMin = pantalla.y + margen;
        int yMax = pantalla.y + pantalla.height - margen - dialogo.getHeight();
        int x = Math.max(xMin, Math.min(dialogo.getX(), xMax));
        int yDeseado = "Desglose por medio de pago".equals(titulo)
                ? pantalla.y + 24 : dialogo.getY();
        int y = Math.max(yMin, Math.min(yDeseado, yMax));
        dialogo.setLocation(x, y);
        dialogo.setVisible(true);
    }

    private void exportarInforme() {
        if (modelo.getRowCount() == 0) return;
        var formato = veterinaria.reportes.pdf.ReporteSelectorUtil.solicitarFormato(this);
        if (formato == null) return;
        if (formato == veterinaria.reportes.pdf.ReporteSelectorUtil.Formato.PDF) {
            try {
                var solicitud = new veterinaria.reportes.core.ReporteRequest()
                        .put("columnas", columnasInforme())
                        .put("filas", filasInforme())
                        .put("resumen", desglose);
                File archivo = veterinaria.reportes.core.ReporteService.getInstance().generar(
                        veterinaria.reportes.core.ReporteTipo.VENTAS_RECIBOS, solicitud);
                pdfService.abrirArchivo(archivo);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "No se pudo generar el PDF: " + ex.getMessage(),
                        "Ventas y recibos", JOptionPane.ERROR_MESSAGE);
            }
            return;
        }
        exportarExcel();
    }

    private String[] columnasInforme() {
        String[] columnas = new String[modelo.getColumnCount() - 1];
        for (int c = 1; c < modelo.getColumnCount(); c++) {
            columnas[c - 1] = tabla.getColumnModel().getColumn(c).getHeaderValue().toString();
        }
        return columnas;
    }

    private String[][] filasInforme() {
        String[][] filas = new String[modelo.getRowCount()][modelo.getColumnCount() - 1];
        for (int f = 0; f < filas.length; f++) {
            for (int c = 0; c < filas[f].length; c++) {
                filas[f][c] = modelo.getValueAt(f, c + 1).toString();
            }
        }
        return filas;
    }

    private void exportarExcel() {
        if (modelo.getRowCount() == 0) return;
        javax.swing.JFileChooser selector = new javax.swing.JFileChooser();
        selector.setDialogTitle("Exportar ventas y recibos a Excel");
        selector.setSelectedFile(new File("Ventas_y_recibos.xls"));
        selector.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Libro de Excel (*.xls)", "xls"));
        if (selector.showSaveDialog(this) != javax.swing.JFileChooser.APPROVE_OPTION) return;
        File archivo = selector.getSelectedFile();
        if (!archivo.getName().toLowerCase(Locale.ROOT).endsWith(".xls")) {
            archivo = new File(archivo.getParentFile(), archivo.getName() + ".xls");
        }
        if (archivo.exists() && JOptionPane.showConfirmDialog(this, "¿Reemplazar el archivo existente?",
                "Exportar informe", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            VentasRecibosXlsReporte.generar(archivo, filtrosExcel, ventasExcel,
                    totalVendido, totalCobrado, totalFinanciado, distribucionExcel,
                    ventasExcel.size() == 500);
            JOptionPane.showMessageDialog(this, "Informe guardado.", "Ventas y recibos", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo exportar el informe: " + ex.getMessage(),
                    "Ventas y recibos", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void registrarDevolucion() {
        int vista = tabla.getSelectedRow();
        if (vista < 0) return;
        String numero = modelo.getValueAt(tabla.convertRowIndexToModel(vista), 1).toString();
        if (new DialogoDevolucionVenta(this, numero).mostrar()) cargar();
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
