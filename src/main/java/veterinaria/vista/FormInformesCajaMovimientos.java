package veterinaria.vista;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.DefaultTableModel;

import veterinaria.controlador.CajaMovimientoControlador;
import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.CajaMovimiento.TipoMovimiento;
import veterinaria.entidad.CajaSesion;
import veterinaria.entidad.CuentaCorrienteMovimiento;
import veterinaria.persistencia.JPAUtil;
import javax.persistence.EntityManager;
import java.time.LocalDate;
import java.util.Calendar;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Persona;
import veterinaria.entidad.Recibo;
import veterinaria.entidad.ReciboMetodoPago;
import veterinaria.entidad.ReciboProductos;
import veterinaria.entidad.Usuario;
import veterinaria.persistencia.ReciboDAO;
import veterinaria.persistencia.CuentaCorrienteDAO;
import veterinaria.entidad.CuentaCorriente;
import veterinaria.servicio.CajaSesionService;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteService;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.util.AppLog;
import veterinaria.util.PermisoUI;

public class FormInformesCajaMovimientos extends javax.swing.JPanel {

    private final CajaMovimientoControlador cajaMovimientoControlador = new CajaMovimientoControlador();
    // 🚀 REEMPLAZÁ TU LÍNEA POR ESTA:
    private final ReporteService reporteService = ReporteService.getInstance();
    private final ReciboDAO reciboDAO = new ReciboDAO();
    private final CuentaCorrienteDAO cuentaCorrienteDAO = new CuentaCorrienteDAO();
    private final CajaSesionService cajaSesionService = new CajaSesionService();

    private final DateTimeFormatter dtfFecha = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private List<CajaMovimiento> movimientosActuales = new ArrayList<>();
    // Reutiliza el mismo paginador de Pacientes, sin duplicar controles.
    private veterinaria.util.PaginacionTablas paginacionMovimientos;
    private final javax.swing.JTextField busquedaPaginador = new javax.swing.JTextField();
    private boolean ajustandoSeleccionMovimientos;
    private boolean ajusteAlturasPendiente;
    private final javax.swing.JComboBox<String> filtroMedio = new javax.swing.JComboBox<>(new String[]{"Todos"});
    private final javax.swing.JComboBox<String> filtroAlcance = new javax.swing.JComboBox<>(
            new String[]{"Todos", "Afecta efectivo", "No afecta efectivo"});
    private final javax.swing.JComboBox<String> filtroOrigen = new javax.swing.JComboBox<>(
            new String[]{"Todos", "Con recibo", "Sin recibo", "Ventas financiadas"});
    private String filtrosConsultados = "";
    private final javax.swing.JTextField txtNeto = new javax.swing.JTextField(11);


    public FormInformesCajaMovimientos() {
        initComponents();
        PermisoUI.aplicar(this);

        // textos más claros
        btnImprimir.setText("Imprimir movimiento");
        btnVer.setText("Ver detalle");
        btnImprimirLista.setText("Imprimir listado");
        btnBuscarMovimientos.setText("Buscar");
        lbInformeDeCreditosyDebitos.setText("Movimientos y cobros");

        // Distribución adaptable: evita que los botones se recorten y elimina
        // el desplazamiento horizontal cuando la ventana es angosta.
        javax.swing.SwingUtilities.invokeLater(() -> {
            tableCajaMovimientos.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
            tableCajaMovimientos.setFillsViewportHeight(true);
            if (tableCajaMovimientos.getParent() instanceof javax.swing.JViewport) {
                javax.swing.JScrollPane panel = (javax.swing.JScrollPane) tableCajaMovimientos.getParent().getParent();
                panel.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
            }
        });

        organizarPantalla();
        inicializarComboTipos();
        inicializarTabla();
        paginacionMovimientos = new veterinaria.util.PaginacionTablas(
                tableCajaMovimientos, busquedaPaginador, 15, 2, 3, 4, 5, 6, 7, 8);
        jpListaOperaciones.add(paginacionMovimientos.getControles(), java.awt.BorderLayout.SOUTH);
        // Caja mantiene el límite acordado de 15 movimientos por página.
        // La altura variable de Descripción no debe alterar la cantidad de páginas.
        paginacionMovimientos.preservarRenderizadoresPersonalizados();
        // Limpiar la selección solo al navegar entre páginas de este informe.
        // El modelo mantiene los 15 registros por página y el degradado intactos.
        for (java.awt.Component componente : paginacionMovimientos.getControles().getComponents()) {
            if (componente instanceof javax.swing.JButton) {
                javax.swing.JButton boton = (javax.swing.JButton) componente;
                String accion = boton.getToolTipText();
                if (accion != null && (accion.equals("Primera página")
                        || accion.equals("Página anterior")
                        || accion.equals("Página siguiente")
                        || accion.equals("Última página"))) {
                    boton.addActionListener(e -> limpiarSeleccionAlPaginar());
                }
            }
        }
        // Solo esta tabla recalcula sus filas al paginar o cambiar anchos.
        tableCajaMovimientos.getRowSorter().addRowSorterListener(e -> programarAjusteAlturas());
        tableCajaMovimientos.getColumnModel().addColumnModelListener(new javax.swing.event.TableColumnModelListener() {
            @Override public void columnMarginChanged(javax.swing.event.ChangeEvent e) { programarAjusteAlturas(); }
            @Override public void columnAdded(javax.swing.event.TableColumnModelEvent e) { programarAjusteAlturas(); }
            @Override public void columnRemoved(javax.swing.event.TableColumnModelEvent e) { programarAjusteAlturas(); }
            @Override public void columnMoved(javax.swing.event.TableColumnModelEvent e) { programarAjusteAlturas(); }
            @Override public void columnSelectionChanged(javax.swing.event.ListSelectionEvent e) { }
        });
        initListeners();

        // defaults: hoy
        Date hoy = new Date();
        jdcFechaDesdeFiltro.setDate(hoy);
        jdcFechaHastaFiltro.setDate(hoy);

        // totales
        resetTotales();

        // Dos consultas dentro de Informes de Caja, sin crear un nuevo menú
        // ni alterar los controles existentes de Movimientos.
        javax.swing.JPanel panelMovimientos = new javax.swing.JPanel(
                new java.awt.BorderLayout(0, 4));
        panelMovimientos.add(jpHeader, java.awt.BorderLayout.NORTH);
        panelMovimientos.add(jpListaOperaciones, java.awt.BorderLayout.CENTER);
        panelMovimientos.add(jpBotonesTotalesInferior, java.awt.BorderLayout.SOUTH);
        javax.swing.JTabbedPane secciones = new javax.swing.JTabbedPane();
        secciones.addTab("Movimientos y cobros", panelMovimientos);
        secciones.addTab("Ventas y recibos", new PanelRecibosVenta());
        secciones.addTab("Pagos a proveedores", new PanelInformePagosProveedores());
        // Al salir de Movimientos, no conservar una operación marcada al regresar.
        secciones.addChangeListener(e -> {
            if (secciones.getSelectedIndex() != 0) {
                if (tableCajaMovimientos.isEditing()) {
                    tableCajaMovimientos.getCellEditor().stopCellEditing();
                }
                limpiarSeleccionAlPaginar();
            }
        });
        removeAll();
        setLayout(new java.awt.BorderLayout());
        add(secciones, java.awt.BorderLayout.CENTER);
    }

    /** Sustituye las restricciones fijas del diseñador por una composición adaptable. */
    /** Layout flexible sin perder las fechas completas ni los separadores. */
    private void organizarPantalla() {
        jdcFechaDesdeFiltro.setDateFormatString("dd/MM/yyyy");
        jdcFechaHastaFiltro.setDateFormatString("dd/MM/yyyy");
        veterinaria.util.ui.EstiloHibrido.tituloPrincipal(lbInformeDeCreditosyDebitos);
        veterinaria.util.ui.EstiloHibrido.titulos(lbListaDeOperaciones);
        lbListaDeOperaciones.setText("Operaciones");
        veterinaria.util.ui.EstiloHibrido.botonesPrimarios(btnBuscarMovimientos);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("buscar_primario.svg", btnBuscarMovimientos);
        for (javax.swing.JButton boton : new javax.swing.JButton[]{btnVer, btnImprimir, btnImprimirLista}) {
            boton.putClientProperty("FlatLaf.styleClass", "hibridoCancelar");
        }
        veterinaria.util.ui.EstiloHibrido.iconosBoton("ver_recibo.svg", btnVer);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("imprimir_recibo.svg", btnImprimir, btnImprimirLista);

        jpHeader.removeAll();
        jpHeader.setLayout(new net.miginfocom.swing.MigLayout(
                "insets 10 12 5 12, fillx, wrap", "[grow,fill]"));
        jpHeader.add(lbInformeDeCreditosyDebitos);
        javax.swing.JPanel periodo = panelFiltrosCaja();
        periodo.add(lbTipoMovimiento, "split 2, flowy");
        periodo.add(jcbTipoMovimiento, "h 32!, growx");
        periodo.add(lbFechaDesde, "split 2, flowy");
        periodo.add(jdcFechaDesdeFiltro, "h 32!, growx");
        periodo.add(lbFechaHasta, "split 2, flowy");
        periodo.add(jdcFechaHastaFiltro, "h 32!, growx");
        jpHeader.add(periodo, "growx");

        javax.swing.JPanel filtros = panelFiltrosCaja();
        filtros.add(new javax.swing.JLabel("Medio de pago:"), "split 2, flowy");
        filtros.add(filtroMedio, "h 32!, growx");
        filtros.add(new javax.swing.JLabel("Alcance:"), "split 2, flowy");
        filtros.add(filtroAlcance, "h 32!, growx");
        filtros.add(new javax.swing.JLabel("Origen:"), "split 2, flowy");
        filtros.add(filtroOrigen, "h 32!, growx");
        jpHeader.add(filtros, "growx");
        javax.swing.JButton limpiar = new javax.swing.JButton("Limpiar");
        veterinaria.util.ui.EstiloHibrido.botonesSutiles(limpiar);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiar);
        limpiar.addActionListener(e -> limpiarFiltrosCaja());
        javax.swing.JPanel accionesFiltro = new javax.swing.JPanel(
                new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 6, 0));
        accionesFiltro.setOpaque(false);
        accionesFiltro.add(limpiar);
        accionesFiltro.add(btnBuscarMovimientos);
        veterinaria.util.ui.EstiloHibrido.alturaAcciones(limpiar, btnBuscarMovimientos);
        jpHeader.add(accionesFiltro, "growx");

        jpListaOperaciones.removeAll();
        jpListaOperaciones.setLayout(new java.awt.BorderLayout(0, 6));
        jpListaOperaciones.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 12, 4, 12));
        javax.swing.JPanel operaciones = new javax.swing.JPanel(new net.miginfocom.swing.MigLayout(
                "insets 0, fillx", "[grow,fill][][][]"));
        operaciones.add(lbListaDeOperaciones);
        operaciones.add(btnVer, "h 32!");
        operaciones.add(btnImprimir, "h 32!");
        operaciones.add(btnImprimirLista, "h 32!");
        jpListaOperaciones.add(operaciones, java.awt.BorderLayout.NORTH);
        jpListaOperaciones.add(veterinaria.util.ui.EstiloHibrido.tablaRedondeada(scroll1), java.awt.BorderLayout.CENTER);

        jpBotonesTotalesInferior.removeAll();
        jpBotonesTotalesInferior.setLayout(new net.miginfocom.swing.MigLayout(
                "insets 4 12 8 12", "[][][][][][]"));
        lbTotalVentas.setText("Ingresos:");
        lbTotalCompras.setText("Egresos:");
        jpBotonesTotalesInferior.add(lbTotalVentas);
        jpBotonesTotalesInferior.add(txtVentas, "w 105:125");
        jpBotonesTotalesInferior.add(lbTotalCompras);
        jpBotonesTotalesInferior.add(txtCompras, "w 105:125");
        jpBotonesTotalesInferior.add(new javax.swing.JLabel("Neto:"));
        txtNeto.setEditable(false);
        txtNeto.setFocusable(false);
        jpBotonesTotalesInferior.add(txtNeto, "w 105:125");
    }

    private javax.swing.JPanel panelFiltrosCaja() {
        javax.swing.JPanel panel = new javax.swing.JPanel(new net.miginfocom.swing.MigLayout(
                "insets 8 12, fillx, wrap 3", "[grow 1,fill][grow 1,fill][grow 1,fill]"));
        panel.setBackground(tableCajaMovimientos.getBackground());
        return panel;
    }

    private void limpiarFiltrosCaja() {
        Date hoy = new Date();
        jdcFechaDesdeFiltro.setDate(hoy);
        jdcFechaHastaFiltro.setDate(hoy);
        jcbTipoMovimiento.setSelectedIndex(0);
        filtroMedio.setSelectedIndex(0);
        filtroAlcance.setSelectedIndex(0);
        filtroOrigen.setSelectedIndex(0);
        filtrosConsultados = "";
        movimientosActuales.clear();
        busquedaPaginador.setText("");
        limpiarSeleccionAlPaginar();
        limpiarTabla();
        paginacionMovimientos.actualizar();
    }

    private void initListeners() {
        btnVer.setEnabled(false);
        btnImprimir.setEnabled(false);
        btnImprimirLista.setEnabled(false);
        tableCajaMovimientos.getSelectionModel().addListSelectionListener(e -> {
            CajaMovimiento movimiento = getMovimientoSeleccionado();
            btnVer.setEnabled(tableCajaMovimientos.getSelectedRow() >= 0 && movimiento != null);
            btnImprimir.setEnabled(btnVer.isEnabled() && !esVentaFinanciada(movimiento));
        });
        tableCajaMovimientos.getModel().addTableModelListener(
                e -> btnImprimirLista.setEnabled(tableCajaMovimientos.getModel().getRowCount() > 0));
        btnBuscarMovimientos.addActionListener(e -> buscarMovimientos());
        tableCajaMovimientos.getModel().addTableModelListener(e -> {
            if (ajustandoSeleccionMovimientos
                    || e.getType() != javax.swing.event.TableModelEvent.UPDATE
                    || e.getColumn() != 1 || e.getFirstRow() < 0) return;
            int fila = e.getFirstRow();
            javax.swing.table.TableModel modelo = tableCajaMovimientos.getModel();
            if (fila >= modelo.getRowCount()) return;
            if (Boolean.TRUE.equals(modelo.getValueAt(fila, 1))) {
                seleccionarMovimientoUnico(fila);
            } else {
                int vista = tableCajaMovimientos.getSelectedRow();
                if (vista >= 0 && tableCajaMovimientos.convertRowIndexToModel(vista) == fila) {
                    tableCajaMovimientos.clearSelection();
                }
            }
        });
        tableCajaMovimientos.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || ajustandoSeleccionMovimientos) return;
            int vista = tableCajaMovimientos.getSelectedRow();
            if (vista >= 0) seleccionarMovimientoUnico(tableCajaMovimientos.convertRowIndexToModel(vista));
        });

        // Botón "Ver" para detalle
        btnVer.addActionListener(e -> verDetalleMovimientoSeleccionado());

        // Doble click para ver detalle
        tableCajaMovimientos.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    verDetalleMovimientoSeleccionado();
                }
            }
        });
    }

    private void limpiarSeleccionAlPaginar() {
        ajustandoSeleccionMovimientos = true;
        try {
            javax.swing.table.TableModel modelo = tableCajaMovimientos.getModel();
            for (int fila = 0; fila < modelo.getRowCount(); fila++) {
                if (Boolean.TRUE.equals(modelo.getValueAt(fila, 1))) {
                    modelo.setValueAt(Boolean.FALSE, fila, 1);
                }
            }
            tableCajaMovimientos.clearSelection();
        } finally {
            ajustandoSeleccionMovimientos = false;
            tableCajaMovimientos.repaint();
        }
    }

    private void seleccionarMovimientoUnico(int filaModelo) {
        javax.swing.table.TableModel modelo = tableCajaMovimientos.getModel();
        if (ajustandoSeleccionMovimientos || filaModelo < 0 || filaModelo >= modelo.getRowCount()) return;
        ajustandoSeleccionMovimientos = true;
        try {
            for (int i = 0; i < modelo.getRowCount(); i++) {
                boolean marcar = i == filaModelo;
                if (!Boolean.valueOf(marcar).equals(modelo.getValueAt(i, 1))) {
                    modelo.setValueAt(marcar, i, 1);
                }
            }
            int vista = tableCajaMovimientos.convertRowIndexToView(filaModelo);
            if (vista >= 0 && vista < tableCajaMovimientos.getRowCount()) {
                tableCajaMovimientos.getSelectionModel().setSelectionInterval(vista, vista);
            }
        } finally {
            ajustandoSeleccionMovimientos = false;
            tableCajaMovimientos.repaint();
        }
    }

    private static String formatoTipo(TipoMovimiento tipo) {
        if (tipo == null) return "-";
        switch (tipo) {
            case APERTURA: return "Apertura";
            case CIERRE: return "Cierre";
            case CREDITO: return "Crédito";
            case DEBITO: return "Débito";
            default: return tipo.name();
        }
    }

    private void inicializarComboTipos() {
        jcbTipoMovimiento.removeAllItems();
        jcbTipoMovimiento.addItem("Todos");
        for (TipoMovimiento t : TipoMovimiento.values()) {
            jcbTipoMovimiento.addItem(formatoTipo(t));
        }
        jcbTipoMovimiento.setSelectedIndex(0);
    }

    private void inicializarTabla() {
        DefaultTableModel model = new DefaultTableModel(
                new Object[][]{},
                new String[]{"ID", "Seleccionar", "Fecha", "Tipo", "Monto", "Usuario", "Método", "Recibo", "Descripción"}
        ) {
            @Override
            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return columnIndex == 1;
            }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return columnIndex == 1 ? Boolean.class : Object.class;
            }
        };
        tableCajaMovimientos.setModel(model);
        tableCajaMovimientos.getTableHeader().setReorderingAllowed(false);
        // El informe debe adaptarse al ancho disponible. La descripción ocupa
        // el espacio restante y se envuelve en varias líneas cuando es extensa.
        tableCajaMovimientos.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        // El ID sigue en el modelo para selección interna, pero no se muestra al usuario.
        tableCajaMovimientos.removeColumn(tableCajaMovimientos.getColumnModel().getColumn(0));
        tableCajaMovimientos.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        // La selección visual sigue el checkbox, no un rango antiguo de JTable.
        // Usamos el mismo degradado horizontal que Recibos de Venta.
        veterinaria.vista.table.TableGradientCell rendererSeleccion =
                new veterinaria.vista.table.TableGradientCell(0);
        for (int columna = 1; columna < tableCajaMovimientos.getColumnCount() - 1; columna++) {
            tableCajaMovimientos.getColumnModel().getColumn(columna)
                    .setCellRenderer(rendererSeleccion);
        }
        configurarColumnasInforme();
        // Altura base; las filas con textos extensos se expanden individualmente.
        tableCajaMovimientos.setRowHeight(25);
        tableCajaMovimientos.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                int fila = tableCajaMovimientos.rowAtPoint(e.getPoint());
                int columna = tableCajaMovimientos.columnAtPoint(e.getPoint());
                if (fila >= 0 && columna == tableCajaMovimientos.getColumnCount() - 1) {
                    Object valor = tableCajaMovimientos.getValueAt(fila, columna);
                    tableCajaMovimientos.setToolTipText(valor == null ? null
                            : "<html><div style='width:360px'>"
                            + valor.toString().replace("&", "&amp;")
                                    .replace("<", "&lt;").replace(">", "&gt;")
                            + "</div></html>");
                } else {
                    tableCajaMovimientos.setToolTipText(null);
                }
            }
        });
        limpiarTabla();
    }

    private void configurarColumnasInforme() {
        // Priorizar la lectura completa de Tipo y dejar el espacio flexible
        // para Descripción. Método no necesita 190 px en todos los casos.
        var seleccionar = tableCajaMovimientos.getColumnModel().getColumn(0);
        var cabecera = tableCajaMovimientos.getTableHeader();
        int anchoSeleccionar = cabecera.getDefaultRenderer().getTableCellRendererComponent(
                tableCajaMovimientos, seleccionar.getHeaderValue(), false, false, -1, 0)
                .getPreferredSize().width + 16;
        seleccionar.setMinWidth(anchoSeleccionar);
        int[] anchos = {Math.max(102, anchoSeleccionar), 116, 230, 125, 145, 165, 140};
        for (int i = 0; i < anchos.length && i < tableCajaMovimientos.getColumnCount() - 1; i++) {
            tableCajaMovimientos.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        // Tipo (p. ej. Cuenta Corriente informativa) y Descripción admiten varias líneas.
        tableCajaMovimientos.getColumnModel().getColumn(2)
                .setCellRenderer(new RendererMovimientoMultilinea());
        int descripcion = tableCajaMovimientos.getColumnCount() - 1;
        tableCajaMovimientos.getColumnModel().getColumn(descripcion)
                .setCellRenderer(new RendererMovimientoMultilinea());
        tableCajaMovimientos.getColumnModel().getColumn(descripcion).setPreferredWidth(480);
    }


    /**
     * Renderizador de texto multilínea recuperado del historial del proyecto.
     * No modifica la altura durante el pintado: se calcula por separado.
     */
    private static final class RendererMovimientoMultilinea extends javax.swing.JPanel implements TableCellRenderer {
        private final JTextArea texto = new JTextArea();
        private boolean resaltada;
        private int desplazamientoX;
        private int anchoTabla;
        private java.awt.Color inicio;
        private java.awt.Color fin;

        RendererMovimientoMultilinea() {
            super(new java.awt.BorderLayout());
            setOpaque(false);
            texto.setLineWrap(true);
            texto.setWrapStyleWord(true);
            texto.setEditable(false);
            texto.setOpaque(false);
            texto.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 5, 3, 5));
            add(texto, java.awt.BorderLayout.CENTER);
        }

        @Override
        public java.awt.Component getTableCellRendererComponent(JTable tabla, Object valor,
                boolean seleccionado, boolean foco, int fila, int columna) {
            texto.setText(valor == null ? "" : valor.toString());
            texto.setFont(tabla.getFont());
            resaltada = Boolean.TRUE.equals(tabla.getValueAt(fila, 0));
            java.awt.Color fondo = javax.swing.UIManager.getColor("Panel.background");
            boolean oscuro = fondo != null
                    && (fondo.getRed() * 299 + fondo.getGreen() * 587
                    + fondo.getBlue() * 114) / 1000 < 128;
            inicio = oscuro ? new java.awt.Color(169, 65, 44) : new java.awt.Color(255, 210, 157);
            fin = oscuro ? new java.awt.Color(44, 105, 177) : new java.awt.Color(174, 207, 245);
            texto.setForeground(resaltada
                    ? (oscuro ? java.awt.Color.WHITE : new java.awt.Color(35, 39, 45))
                    : tabla.getForeground());
            setBackground(tabla.getBackground());
            java.awt.Rectangle celda = tabla.getCellRect(fila, columna, true);
            desplazamientoX = -celda.x;
            anchoTabla = Math.max(1, tabla.getWidth());
            int ancho = Math.max(1, tabla.getColumnModel().getColumn(columna).getWidth());
            texto.setSize(Math.max(1, ancho - 10), Short.MAX_VALUE);
            setSize(ancho, texto.getPreferredSize().height);
            return this;
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            if (resaltada) {
                g2.setPaint(new java.awt.GradientPaint(desplazamientoX, 0, inicio,
                        desplazamientoX + anchoTabla, 0, fin));
            } else {
                g2.setColor(getBackground());
            }
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Ajusta únicamente las filas visibles; no altera el paginador compartido. */
    private void programarAjusteAlturas() {
        if (ajusteAlturasPendiente) return;
        ajusteAlturasPendiente = true;
        javax.swing.SwingUtilities.invokeLater(() -> {
            ajusteAlturasPendiente = false;
            for (int fila = 0; fila < tableCajaMovimientos.getRowCount(); fila++) {
                int alto = 25;
                for (int columna : new int[]{2, tableCajaMovimientos.getColumnCount() - 1}) {
                    java.awt.Component comp = tableCajaMovimientos.prepareRenderer(
                            tableCajaMovimientos.getCellRenderer(fila, columna), fila, columna);
                    alto = Math.max(alto, comp.getPreferredSize().height + 6);
                }
                if (tableCajaMovimientos.getRowHeight(fila) != alto) {
                    tableCajaMovimientos.setRowHeight(fila, alto);
                }
            }
        });
    }

    private void limpiarTabla() {
        DefaultTableModel model = (DefaultTableModel) tableCajaMovimientos.getModel();
        model.setRowCount(0);
        resetTotales();
    }

    /**
     * Resetea los totales mostrados en pantalla. En este formulario los totales
     * se visualizan en los campos txtVentas (Créditos) y txtCompras (Débitos).
     */
    private void resetTotales() {
        txtNeto.setText("$ " + formatMoney(BigDecimal.ZERO));
        if (txtVentas != null) {
            txtVentas.setText("$ " + formatMoney(BigDecimal.ZERO));
        }
        if (txtCompras != null) {
            txtCompras.setText("$ " + formatMoney(BigDecimal.ZERO));
        }
    }

    private void buscarMovimientos() {
        try {
            TipoMovimiento tipo = getTipoSeleccionado();
            Date desde = jdcFechaDesdeFiltro.getDate();
            Date hasta = jdcFechaHastaFiltro.getDate();

            if (desde != null && hasta != null && desde.after(hasta)) {
                JOptionPane.showMessageDialog(this, "La fecha 'Desde' no puede ser mayor que 'Hasta'.", "Filtro", JOptionPane.WARNING_MESSAGE);
                return;
            }

            movimientosActuales = new ArrayList<>(cajaMovimientoControlador.obtenerMovimientosFiltrados(tipo, desde, hasta));
            agregarEventosSesion(movimientosActuales, tipo, desde, hasta);
            agregarVentasCuentaCorrienteInformativas(movimientosActuales, tipo, desde, hasta);
            aplicarFiltrosComplementarios(movimientosActuales);
            movimientosActuales.sort((a, b) -> {
                Date fa = a.getFechaHora() != null ? a.getFechaHora() : a.getFecha();
                Date fb = b.getFechaHora() != null ? b.getFechaHora() : b.getFecha();
                if (fa == null && fb == null) return 0;
                if (fa == null) return 1;
                if (fb == null) return -1;
                return fb.compareTo(fa);
            });
            busquedaPaginador.setText("");
            cargarEnTabla(movimientosActuales);
            filtrosConsultados = buildFiltroTexto();

            if (movimientosActuales.isEmpty()) {
                JOptionPane.showMessageDialog(this, "No se encontraron movimientos con los filtros seleccionados.", "Resultados", JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (Exception ex) {
            showException("Error al buscar movimientos", ex);
        }
    }

    private void aplicarFiltrosComplementarios(List<CajaMovimiento> movimientos) {
        String medioElegido = (String) filtroMedio.getSelectedItem();
        java.util.Set<String> medios = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (CajaMovimiento movimiento : movimientos) {
            String medio = medioInforme(movimiento);
            if (!medio.isBlank()) medios.add(medio);
        }
        if (medioElegido != null && !"Todos".equals(medioElegido)) medios.add(medioElegido);
        filtroMedio.removeAllItems();
        filtroMedio.addItem("Todos");
        medios.forEach(filtroMedio::addItem);
        filtroMedio.setSelectedItem(medioElegido == null ? "Todos" : medioElegido);

        int alcance = filtroAlcance.getSelectedIndex();
        int origen = filtroOrigen.getSelectedIndex();
        movimientos.removeIf(movimiento -> (medioElegido != null && !"Todos".equals(medioElegido)
                        && !medioElegido.equalsIgnoreCase(medioInforme(movimiento)))
                || (alcance == 1 && !movimiento.isAfectaEfectivo())
                || (alcance == 2 && movimiento.isAfectaEfectivo())
                || (origen == 1 && movimiento.getRecibo() == null)
                || (origen == 2 && movimiento.getRecibo() != null)
                || (origen == 3 && !esVentaFinanciada(movimiento)));
    }

    private static boolean esVentaFinanciada(CajaMovimiento movimiento) {
        return movimiento.getIdMovimiento() != null && movimiento.getIdMovimiento() <= -1000000000L;
    }

    private static String medioInforme(CajaMovimiento movimiento) {
        if (esVentaFinanciada(movimiento)) return "Cuenta Corriente";
        MetodoPago medio = movimiento.getMetodoPago();
        return medio == null ? "" : safe(medio.getNombre());
    }

    /**
     * Operaciones informativas: ventas financiadas sin entrada de dinero.
     * Se consultan del libro de cuenta corriente, nunca se persisten en Caja.
     */
    private void agregarVentasCuentaCorrienteInformativas(List<CajaMovimiento> destino,
            TipoMovimiento filtro, Date desde, Date hasta) {
        // La categoría informativa solo corresponde a la vista Todos.
        if (filtro != null) {
            return;
        }
        EntityManager em = JPAUtil.getEntityManager();
        try {
            String jpql = "SELECT m FROM CuentaCorrienteMovimiento m "
                    + "WHERE m.tipoMovimiento = :tipo AND m.recibo IS NOT NULL";
            if (desde != null) jpql += " AND m.fechaMovimiento >= :desde";
            if (hasta != null) jpql += " AND m.fechaMovimiento <= :hasta";
            javax.persistence.TypedQuery<CuentaCorrienteMovimiento> q =
                    em.createQuery(jpql, CuentaCorrienteMovimiento.class);
            q.setParameter("tipo", CuentaCorrienteMovimiento.TipoMovimiento.DEBITO);
            if (desde != null) {
                q.setParameter("desde", desde.toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
            }
            if (hasta != null) {
                q.setParameter("hasta", hasta.toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
            }
            for (CuentaCorrienteMovimiento m : q.getResultList()) {
                if (m.getIdMovimiento() == null || m.getFechaMovimiento() == null) continue;
                Date fecha = Date.from(m.getFechaMovimiento().atStartOfDay(ZoneId.systemDefault()).toInstant());
                CajaMovimiento informativo = new CajaMovimiento(
                        -1000000000L - m.getIdMovimiento(), m.getMonto(),
                        TipoMovimiento.CREDITO, fecha, null,
                        "INFORMATIVO - Venta a Cuenta Corriente (sin ingreso de dinero)",
                        false);
                informativo.setFechaHora(fecha);
                informativo.setRecibo(m.getRecibo());
                // Resolver Usuario y Persona antes de cerrar EntityManager:
                // de lo contrario el informe dispara LazyInitializationException.
                Usuario usuarioVenta = m.getRecibo().getUsuario();
                if (usuarioVenta != null) {
                    org.hibernate.Hibernate.initialize(usuarioVenta);
                    org.hibernate.Hibernate.initialize(usuarioVenta.getPersona());
                }
                informativo.setUsuario(usuarioVenta);
                informativo.setAfectaEfectivo(false);
                destino.add(informativo);
            }
        } finally {
            em.close();
        }
    }

    private void agregarEventosSesion(List<CajaMovimiento> destino, TipoMovimiento filtro, Date desde, Date hasta) {
        if (filtro != null && filtro != TipoMovimiento.APERTURA && filtro != TipoMovimiento.CIERRE) return;
        for (CajaSesion s : cajaSesionService.listarSesiones(desde, hasta)) {
            long base = s.getIdCajaSesion() != null ? s.getIdCajaSesion() : 0L;
            if ((filtro == null || filtro == TipoMovimiento.APERTURA) && enRango(s.getFechaApertura(), desde, hasta)) {
                CajaMovimiento m = new CajaMovimiento(-(base * 2L + 1L), s.getMontoInicial(), TipoMovimiento.APERTURA,
                        s.getFechaApertura(), s.getUsuarioApertura(), "Apertura de caja", false);
                m.setFechaHora(s.getFechaApertura());
                destino.add(m);
            }
            if ((filtro == null || filtro == TipoMovimiento.CIERRE) && s.getFechaCierre() != null && enRango(s.getFechaCierre(), desde, hasta)) {
                String desc = "Cierre de caja - Esperado: $ " + formatMoney(s.getEfectivoEsperado())
                        + " - Contado: $ " + formatMoney(s.getEfectivoContado())
                        + " - Diferencia: $ " + formatMoney(s.getDiferencia());
                if (s.getMotivoDiferencia() != null && !s.getMotivoDiferencia().trim().isEmpty()) {
                    desc += " - Motivo: " + s.getMotivoDiferencia().trim();
                }
                CajaMovimiento m = new CajaMovimiento(-(base * 2L + 2L), s.getEfectivoContado(), TipoMovimiento.CIERRE,
                        s.getFechaCierre(), s.getUsuarioCierre(), desc, false);
                m.setFechaHora(s.getFechaCierre());
                destino.add(m);
            }
        }
    }

    private boolean enRango(Date fecha, Date desde, Date hasta) {
        if (fecha == null) return false;
        java.util.Calendar ini = java.util.Calendar.getInstance();
        java.util.Calendar fin = java.util.Calendar.getInstance();
        if (desde != null) {
            ini.setTime(desde); ini.set(java.util.Calendar.HOUR_OF_DAY, 0); ini.set(java.util.Calendar.MINUTE, 0); ini.set(java.util.Calendar.SECOND, 0); ini.set(java.util.Calendar.MILLISECOND, 0);
            if (fecha.before(ini.getTime())) return false;
        }
        if (hasta != null) {
            fin.setTime(hasta); fin.set(java.util.Calendar.HOUR_OF_DAY, 23); fin.set(java.util.Calendar.MINUTE, 59); fin.set(java.util.Calendar.SECOND, 59); fin.set(java.util.Calendar.MILLISECOND, 999);
            if (fecha.after(fin.getTime())) return false;
        }
        return true;
    }

    private TipoMovimiento getTipoSeleccionado() {
        Object sel = jcbTipoMovimiento.getSelectedItem();
        if (sel == null) {
            return null;
        }
        String s = sel.toString();
        if (s.equalsIgnoreCase("TODOS")) {
            return null;
        }
        try {
            return TipoMovimiento.valueOf(s.toUpperCase(java.util.Locale.ROOT).replace("É", "E"));
        } catch (Exception e) {
            return null;
        }
    }

    private void cargarEnTabla(List<CajaMovimiento> movimientos) {
        tableCajaMovimientos.clearSelection();
        limpiarTabla();
        DefaultTableModel model = (DefaultTableModel) tableCajaMovimientos.getModel();
        if (movimientos == null) {
            return;
        }

        BigDecimal totalCreditos = BigDecimal.ZERO;
        BigDecimal totalDebitos = BigDecimal.ZERO;
        // Los totales corresponden a TODO el período filtrado, no solo a la página.
        for (CajaMovimiento m : movimientos) {
            boolean informativo = m.getIdMovimiento() != null && m.getIdMovimiento() <= -1000000000L;
            if (informativo || m.getTipoMovimiento() == null || m.getMonto() == null) continue;
            if (m.getTipoMovimiento() == TipoMovimiento.CREDITO) totalCreditos = totalCreditos.add(m.getMonto());
            if (m.getTipoMovimiento() == TipoMovimiento.DEBITO) totalDebitos = totalDebitos.add(m.getMonto());
        }
        for (CajaMovimiento m : movimientos) {
            String fecha = "-";
            fecha = formatFecha(m.getFecha());
            boolean informativoCC = m.getIdMovimiento() != null && m.getIdMovimiento() <= -1000000000L;
            String tipo = informativoCC ? "Cuenta Corriente (informativo)"
                    : (m.getTipoMovimiento() != null ? formatoTipo(m.getTipoMovimiento()) : "-");
            String monto = "$ " + formatMoney(m.getMonto());

            Usuario u = m.getUsuario();
            String usuario = nombreUsuario(u);

            MetodoPago mp = m.getMetodoPago();
            String metodo = informativoCC ? "Cuenta Corriente"
                    : (mp != null ? safe(mp.getNombre()) : "N/A");

            Recibo r = m.getRecibo();
            String recibo = (r != null && r.getIdRecibo() != null) ? ("Recibo N.º " + r.getIdRecibo()) : "-";

            Recibo detalle = null;
            if (r != null && r.getIdRecibo() != null) {
                try {
                    detalle = reciboDAO.obtenerReciboConDetalles(r.getIdRecibo());
                } catch (Exception ex) {
                    AppLog.warn(FormInformesCajaMovimientos.class, "No se pudo recuperar el cliente del recibo para el informe de caja", ex);
                }
            }
            String desc = descripcionMovimiento(m, detalle, informativoCC);

            desc = agregarClienteCuentaCorriente(desc);

            model.addRow(new Object[]{m.getIdMovimiento(), Boolean.FALSE, fecha, tipo, monto, usuario, metodo, recibo, desc});

        }

        setTotales(totalCreditos, totalDebitos);
        if (paginacionMovimientos != null) paginacionMovimientos.actualizar();
        // El renderer multilínea ajusta la altura según el ancho real disponible.
        javax.swing.SwingUtilities.invokeLater(() -> {
            configurarColumnasInforme();
            programarAjusteAlturas();
            tableCajaMovimientos.revalidate();
            tableCajaMovimientos.repaint();
        });
    }

    /**
     * Setea totales calculados a partir de la lista actual.
     *
     * @param totalCreditos suma de movimientos tipo *CREDITO
     *
     * @param totalDebitos suma de movimientos tipo *DEBITO*
     */
    private void setTotales(BigDecimal totalCreditos, BigDecimal totalDebitos) {
        BigDecimal ingresos = totalCreditos == null ? BigDecimal.ZERO : totalCreditos;
        BigDecimal egresos = totalDebitos == null ? BigDecimal.ZERO : totalDebitos;
        txtNeto.setText("$ " + formatMoney(ingresos.subtract(egresos)));
        if (txtVentas != null) {
            txtVentas.setText("$ " + formatMoney(totalCreditos != null ? totalCreditos : BigDecimal.ZERO));
        }
        if (txtCompras != null) {
            txtCompras.setText("$ " + formatMoney(totalDebitos != null ? totalDebitos : BigDecimal.ZERO));
        }
    }

    private void verDetalleMovimientoSeleccionado() {
        CajaMovimiento mov = getMovimientoSeleccionado();
        if (mov == null) {
            JOptionPane.showMessageDialog(this, "Seleccione un movimiento en la tabla.", "Detalle", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        try {
            String detalle = buildDetalleMovimiento(mov);
            JOptionPane.showMessageDialog(this, detalle, "Detalle de operación", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            showException("Error al mostrar el detalle", ex);
        }
    }

    /**
     * Arma un texto de detalle enriquecido. - Si el movimiento referencia un
     * Recibo, trae el recibo con sus productos y métodos de pago. - Si es
     * apertura/cierre, enfatiza usuario + monto + descripción.
     */
    private String buildDetalleMovimiento(CajaMovimiento mov) {
        if (mov.getIdMovimiento() != null && mov.getIdMovimiento() <= -1000000000L) {
            return "Venta a Cuenta Corriente (informativa)\\n"
                    + "Fecha: " + formatFecha(mov.getFecha()) + "\\n"
                    + "Importe financiado: $ " + formatMoney(mov.getMonto()) + "\\n"
                    + "Recibo: " + (mov.getRecibo() != null ? mov.getRecibo().getIdRecibo() : "-") + "\\n"
                    + "No representa un ingreso de dinero en Caja.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Movimiento ID: ").append(mov.getIdMovimiento()).append("\n");
        sb.append("Fecha: ").append(formatFecha(mov.getFecha())).append("\n");
        sb.append("Tipo de movimiento: ").append(mov.getTipoMovimiento() != null ? mov.getTipoMovimiento().name() : "-").append("\n");
        sb.append("Monto: $ ").append(formatMoney(mov.getMonto())).append("\n");
        sb.append("Usuario (movimiento): ").append(nombreUsuario(mov.getUsuario())).append("\n");
        sb.append("Método (movimiento): ").append(mov.getMetodoPago() != null ? safe(mov.getMetodoPago().getNombre()) : "N/A").append("\n");
        Recibo recibo = mov.getRecibo();
        Long idRecibo = recibo == null ? null : recibo.getIdRecibo();
        Recibo reciboDet = idRecibo == null ? null : reciboDAO.obtenerReciboConDetalles(idRecibo);
        sb.append("Descripción: ").append(descripcionMovimiento(mov, reciboDet, false)).append("\n");

        // Si hay recibo asociado, mostrar detalle de la operación (venta/devolución)
        if (idRecibo != null) {
            sb.append("\n");
            sb.append("==============================\n");
            sb.append("Detalle de Recibo #").append(idRecibo).append("\n");

            if (reciboDet == null) {
                sb.append("No fue posible cargar el detalle completo del recibo.\n");
                return sb.toString();
            }

            sb.append("Operación: ").append(safe(reciboDet.getTipo())).append("\n");
            sb.append("Fecha recibo: ").append(formatFecha(reciboDet.getFecha())).append("\n");

            // Cliente
            sb.append("Cliente: ").append(nombreCliente(reciboDet)).append("\n");

            // Usuario que registró el recibo
            sb.append("Usuario (recibo): ").append(nombreUsuario(reciboDet.getUsuario())).append("\n");

            // Totales
            sb.append("Subtotal: $ ").append(formatMoney(reciboDet.getSubtotalRecibo())).append("\n");
            sb.append("Descuento: $ ").append(formatMoney(reciboDet.getTotalDescuento())).append("\n");
            sb.append("IVA: $ ").append(formatMoney(reciboDet.getTotalIva())).append("\n");
            sb.append("TOTAL: $ ").append(formatMoney(reciboDet.getTotalRecibo())).append("\n");

            // Productos
            sb.append("\nProductos:\n");
            List<ReciboProductos> items = reciboDet.getProductos();
            if (items == null || items.isEmpty()) {
                sb.append("  (sin ítems)\n");
            } else {
                for (ReciboProductos rp : items) {
                    if (rp == null) {
                        continue;
                    }
                    String prodNombre = (rp.getProducto() != null ? safe(rp.getProducto().getNombre()) : "(producto)");
                    String prodCodigo = (rp.getProducto() != null ? safe(rp.getProducto().getCodigo()) : "");
                    if (!prodCodigo.isEmpty()) {
                        prodCodigo = " [" + prodCodigo + "]";
                    }
                    sb.append("  - ")
                            .append(rp.getCantidad() != null ? rp.getCantidad() : 0)
                            .append(" x ")
                            .append(prodNombre)
                            .append(prodCodigo)
                            .append(" | Unit: $").append(formatMoney(rp.getTotalUnitario()))
                            .append(" | Total: $").append(formatMoney(rp.getTotalCantidad()))
                            .append("\n");
                }
            }

            // Métodos de pago
            sb.append("\nMétodos de pago:\n");
            List<ReciboMetodoPago> mps = reciboDet.getMetodosPago();
            if (mps == null || mps.isEmpty()) {
                sb.append("  (sin métodos)\n");
            } else {
                for (ReciboMetodoPago mp : mps) {
                    if (mp == null) {
                        continue;
                    }
                    String mpNombre = (mp.getMetodoPago() != null ? safe(mp.getMetodoPago().getNombre()) : "(método)");
                    sb.append("  - ").append(mpNombre)
                            .append(" | $").append(formatMoney(mp.getMonto()));
                    if (mp.getReferencia() != null && !mp.getReferencia().trim().isEmpty()) {
                        sb.append(" | Ref: ").append(mp.getReferencia().trim());
                    }
                    sb.append("\n");
                }
            }
        } else {
            // Apertura/Cierre sin recibo: mostrar lo importante
            if (mov.getTipoMovimiento() == TipoMovimiento.APERTURA || mov.getTipoMovimiento() == TipoMovimiento.CIERRE) {
                sb.append("\nNota: Movimiento interno de ")
                        .append(mov.getTipoMovimiento() != null ? mov.getTipoMovimiento().name() : "-")
                        .append(".\n");
            }
        }

        return sb.toString();
    }

    private static String nombreCliente(Recibo r) {
        if (r == null || r.getCliente() == null) {
            return "-";
        }
        String razon = safe(r.getCliente().getRazonSocial());
        if (!razon.trim().isEmpty()) {
            String cuit = safe(r.getCliente().getCuit());
            if (!cuit.trim().isEmpty()) {
                return razon.trim() + " (CUIT " + cuit.trim() + ")";
            }
            return razon.trim();
        }
        Persona p = r.getCliente().getPersona();
        if (p == null) {
            return "-";
        }
        String nombre = (p.getNombre() != null ? p.getNombre() : "") + (p.getApellido() != null ? " " + p.getApellido() : "");
        return nombre.trim().isEmpty() ? "-" : nombre.trim();
    }

    private String formatFecha(Date d) {
        if (d == null) {
            return "-";
        }
        try {
            // java.sql.Date no soporta toInstant()
            if (d instanceof java.sql.Date) {
                java.sql.Date sd = (java.sql.Date) d;
                return sd.toLocalDate().format(dtfFecha);
            }
            if (d instanceof java.sql.Timestamp) {
                java.sql.Timestamp ts = (java.sql.Timestamp) d;
                return ts.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().format(dtfFecha);
            }
            return java.time.Instant.ofEpochMilli(d.getTime()).atZone(ZoneId.systemDefault()).toLocalDate().format(dtfFecha);
        } catch (Exception e) {
            return String.valueOf(d);
        }
    }

    private void showException(String titulo, Exception ex) {
        AppLog.error(FormInformesCajaMovimientos.class, "Error en informe de caja", ex);

        String msg = ex.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            msg = ex.toString();
        }

        Throwable root = ex;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        if (root != null && root != ex) {
            String r = root.getMessage();
            if (r == null || r.trim().isEmpty()) {
                r = root.toString();
            }
            msg = msg + "\n\nCausa: " + r;
        }

        JOptionPane.showMessageDialog(this, msg, titulo, JOptionPane.ERROR_MESSAGE);
    }

    private CajaMovimiento getMovimientoSeleccionado() {
        int filaModelo = -1;
        javax.swing.table.TableModel model = tableCajaMovimientos.getModel();
        for (int i = 0; i < model.getRowCount(); i++) {
            if (Boolean.TRUE.equals(model.getValueAt(i, 1))) {
                filaModelo = i;
                break;
            }
        }
        if (filaModelo < 0) {
            int filaVista = tableCajaMovimientos.getSelectedRow();
            if (filaVista >= 0) filaModelo = tableCajaMovimientos.convertRowIndexToModel(filaVista);
        }
        if (filaModelo < 0) return null;
        Object idObj = model.getValueAt(filaModelo, 0);
        if (idObj == null) return null;
        try {
            Long id = idObj instanceof Number ? ((Number) idObj).longValue() : Long.valueOf(idObj.toString());
            for (CajaMovimiento movimiento : movimientosActuales) {
                if (movimiento != null && id.equals(movimiento.getIdMovimiento())) return movimiento;
            }
        } catch (NumberFormatException ex) {
            AppLog.warn(FormInformesCajaMovimientos.class, "Identificador de movimiento inválido", ex);
        }
        return null;
    }

    private void imprimirMovimientoSeleccionado() {
        CajaMovimiento mov = getMovimientoSeleccionado();
        if (mov == null) {
            JOptionPane.showMessageDialog(this, "Seleccione un movimiento en la tabla.",
                    "Imprimir", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (mov.getIdMovimiento() != null && mov.getIdMovimiento() <= -1000000000L) {
            JOptionPane.showMessageDialog(this, "Esta venta es informativa. Consulte el recibo o los movimientos de Cuenta Corriente para imprimir su comprobante.", "Cuenta Corriente", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        ReporteRequest req = new ReporteRequest().put("movimiento", mov);
        veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(this,
                "Configurar informe de movimiento de caja", ReporteTipo.CAJA_MOVIMIENTO, req);
    }

    private void imprimirListaMovimientos() {
        if (tableCajaMovimientos.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "No hay movimientos para imprimir.",
                    "Imprimir", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String[] etiquetas = {"Todos los movimientos", "Solo créditos", "Solo débitos", "Aperturas", "Cierres"};
        String[] filtros = {"TODOS", "CREDITO", "DEBITO", "APERTURA", "CIERRE"};
        var configuracion = veterinaria.reportes.pdf.ReporteSelectorUtil.configurar(
                this, "Configurar informe de movimientos de caja", "Movimientos a incluir:",
                new javax.swing.JComboBox<>(etiquetas), true);
        if (configuracion == null) return;
        String filtro = filtros[configuracion.indiceAlcance()];
        var formato = configuracion.formato();
        javax.swing.table.DefaultTableModel copia = new javax.swing.table.DefaultTableModel(
                new String[]{"ID", "Fecha", "Tipo", "Monto", "Usuario", "Método", "Recibo", "Descripción"}, 0);
        javax.swing.table.TableModel original = tableCajaMovimientos.getModel();
        for (int fila = 0; fila < original.getRowCount(); fila++) {
            String tipo = String.valueOf(original.getValueAt(fila, 3));
            String normalizado = java.text.Normalizer.normalize(tipo, java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "").toUpperCase(java.util.Locale.ROOT);
            if (!"TODOS".equals(filtro) && !filtro.equals(normalizado)) continue;
            copia.addRow(new Object[]{
                original.getValueAt(fila, 0), original.getValueAt(fila, 2),
                original.getValueAt(fila, 3), original.getValueAt(fila, 4),
                original.getValueAt(fila, 5), original.getValueAt(fila, 6),
                original.getValueAt(fila, 7), original.getValueAt(fila, 8)
            });
        }
        if (copia.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "No hay movimientos para el tipo seleccionado.",
                    "Imprimir", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        ReporteRequest req = new ReporteRequest()
                .put("tabla", new JTable(copia))
                .put("filtros", filtrosConsultados + " | Reporte=" + filtro)
                .put("FORMATO_REPORTE", formato);
        veterinaria.reportes.pdf.ReporteEjecutor.ejecutarConAviso(
                this, ReporteTipo.CAJA_MOVIMIENTOS_LISTADO, req);
    }

    private String buildFiltroTexto() {
        String tipo = (jcbTipoMovimiento.getSelectedItem() != null ? jcbTipoMovimiento.getSelectedItem().toString() : "TODOS");
        String desde = formatFecha(jdcFechaDesdeFiltro.getDate());
        String hasta = formatFecha(jdcFechaHastaFiltro.getDate());
        return "Tipo: " + tipo + " | Desde: " + desde + " | Hasta: " + hasta
                + " | Medio: " + filtroMedio.getSelectedItem() + " | Alcance: " + filtroAlcance.getSelectedItem()
                + " | Origen: " + filtroOrigen.getSelectedItem();
    }

    /**
     * Enriquece cobros de cuenta corriente que no tienen recibo asociado.
     * El número indicado en "Cobro cuenta corriente N.º X" identifica la cuenta.
     * Ante una cuenta inexistente se conserva la descripción original.
     */
    private String agregarClienteCuentaCorriente(String descripcion) {
        if (descripcion == null || !descripcion.toLowerCase(java.util.Locale.ROOT)
                .contains("cobro cuenta corriente")) {
            return descripcion;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile(
                "(?i)cobro\\s+cuenta\\s+corriente\\s+(?:n\\s*[.º°o]*\\s*)?(\\d+)")
                .matcher(descripcion);
        if (!matcher.find()) return descripcion;
        try {
            CuentaCorriente cuenta = cuentaCorrienteDAO.buscarPorId(Integer.valueOf(matcher.group(1)));
            if (cuenta == null || cuenta.getCliente() == null || cuenta.getCliente().getPersona() == null) {
                return descripcion;
            }
            Persona persona = cuenta.getCliente().getPersona();
            String nombre = (safe(persona.getNombre()) + " " + safe(persona.getApellido())).trim();
            return nombre.isEmpty() || descripcion.contains(nombre)
                    ? descripcion : descripcion + " - Cliente: " + nombre;
        } catch (Exception ex) {
            AppLog.warn(FormInformesCajaMovimientos.class,
                    "No se pudo identificar el cliente del cobro de cuenta corriente", ex);
            return descripcion;
        }
    }

    private static String descripcionMovimiento(CajaMovimiento movimiento, Recibo detalle,
            boolean informativoCC) {
        String descripcion = safe(movimiento.getDescripcion());
        Recibo recibo = movimiento.getRecibo();
        if (recibo == null || recibo.getIdRecibo() == null) {
            return descripcion;
        }

        String comprobante = "Recibo N.º " + recibo.getIdRecibo();
        String cliente = detalle == null || detalle.getCliente() == null ? "" : nombreCliente(detalle);
        boolean clienteIdentificado = !cliente.isBlank() && !"-".equals(cliente);
        if (informativoCC) {
            return "Venta a Cuenta Corriente - " + comprobante
                    + (clienteIdentificado ? " - Cliente: " + cliente : "");
        }
        if ((detalle != null && "Venta".equalsIgnoreCase(detalle.getTipo()))
                || (detalle == null && descripcion.toLowerCase(java.util.Locale.ROOT).startsWith("venta"))) {
            if (clienteIdentificado) return "Venta a " + cliente + " - " + comprobante;
            if (detalle != null && detalle.getCliente() == null) {
                return "Venta a Consumidor Final - " + comprobante;
            }
            return "Venta - " + comprobante;
        }
        return clienteIdentificado && !descripcion.contains(cliente)
                ? descripcion + " - Cliente: " + cliente : descripcion;
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }

    private static String nombreUsuario(Usuario u) {
        if (u == null) {
            return "-";
        }
        Persona p = u.getPersona();
        if (p == null) {
            return u.getNombreUsuario() != null ? u.getNombreUsuario() : "-";
        }
        String nombre = (p.getNombre() != null ? p.getNombre() : "")
                + (p.getApellido() != null ? " " + p.getApellido() : "");
        nombre = nombre.trim();
        if (nombre.isEmpty()) {
            return u.getNombreUsuario() != null ? u.getNombreUsuario() : "-";
        }
        return nombre;
    }

    private static String formatMoney(BigDecimal v) {
        try {
            java.text.NumberFormat nf = java.text.NumberFormat.getNumberInstance(new java.util.Locale("es", "AR"));
            nf.setMinimumFractionDigits(2);
            nf.setMaximumFractionDigits(2);
            return nf.format(v != null ? v : BigDecimal.ZERO);
        } catch (Exception e) {
            return String.valueOf(v != null ? v : BigDecimal.ZERO);
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jpHeader = new javax.swing.JPanel();
        lbInformeDeCreditosyDebitos = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        btnImprimir = new javax.swing.JButton();
        btnVer = new javax.swing.JButton();
        lbTipoMovimiento = new javax.swing.JLabel();
        jcbTipoMovimiento = new javax.swing.JComboBox();
        lbFechaDesde = new javax.swing.JLabel();
        jdcFechaDesdeFiltro = new com.toedter.calendar.JDateChooser();
        lbFechaHasta = new javax.swing.JLabel();
        jdcFechaHastaFiltro = new com.toedter.calendar.JDateChooser();
        btnBuscarMovimientos = new javax.swing.JButton();
        jpListaOperaciones = new javax.swing.JPanel();
        jSeparator2 = new javax.swing.JSeparator();
        lbListaDeOperaciones = new javax.swing.JLabel();
        jSeparator3 = new javax.swing.JSeparator();
        scroll1 = new javax.swing.JScrollPane();
        tableCajaMovimientos = new veterinaria.vista.table.AutoTable();
        btnImprimirLista = new javax.swing.JButton();
        jpBotonesTotalesInferior = new javax.swing.JPanel();
        lbTotalVentas = new javax.swing.JLabel();
        txtVentas = new javax.swing.JTextField();
        lbTotalCompras = new javax.swing.JLabel();
        txtCompras = new javax.swing.JTextField();

        lbInformeDeCreditosyDebitos.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbInformeDeCreditosyDebitos.setText("Informes de Creditos y Debitos");

        btnImprimir.setText("Imprimir");
        btnImprimir.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnImprimirActionPerformed(evt);
            }
        });

        btnVer.setText("Ver ");

        lbTipoMovimiento.setText("Tipo Movimiento:");

        lbFechaDesde.setText("Desde:");

        lbFechaHasta.setText("Hasta:");

        btnBuscarMovimientos.setText("Buscar Movimientos");

        javax.swing.GroupLayout jpHeaderLayout = new javax.swing.GroupLayout(jpHeader);
        jpHeader.setLayout(jpHeaderLayout);
        jpHeaderLayout.setHorizontalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGap(23, 23, 23)
                .addComponent(lbInformeDeCreditosyDebitos)
                .addContainerGap(880, Short.MAX_VALUE))
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGap(12, 12, 12)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jcbTipoMovimiento, javax.swing.GroupLayout.PREFERRED_SIZE, 158, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbTipoMovimiento))
                        .addGap(12, 12, 12)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jdcFechaDesdeFiltro, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbFechaDesde))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addComponent(lbFechaHasta)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(btnVer)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(btnImprimir))
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addComponent(jdcFechaHastaFiltro, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(btnBuscarMovimientos)
                                .addGap(0, 0, Short.MAX_VALUE))))
                    .addComponent(jSeparator1))
                .addContainerGap())
        );
        jpHeaderLayout.setVerticalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addComponent(lbInformeDeCreditosyDebitos)
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addGap(4, 4, 4)
                                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(lbFechaHasta)
                                    .addComponent(btnImprimir)
                                    .addComponent(btnVer))
                                .addGap(2, 2, 2)
                                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jdcFechaHastaFiltro, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jdcFechaDesdeFiltro, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(btnBuscarMovimientos)))
                        .addGap(0, 27, Short.MAX_VALUE))
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGap(16, 16, 16)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(lbTipoMovimiento)
                            .addComponent(lbFechaDesde))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbTipoMovimiento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE))))
        );

        lbListaDeOperaciones.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbListaDeOperaciones.setText("Lista de operaciones");

        scroll1.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableCajaMovimientos.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID", "Fecha", "Tipo", "Monto", "Usuario", "Método", "Recibo", "Descripción"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableCajaMovimientos.setMinimumSize(new java.awt.Dimension(848, 220));
        tableCajaMovimientos.setPreferredSize(new java.awt.Dimension(848, 220));
        tableCajaMovimientos.getTableHeader().setReorderingAllowed(false);
        scroll1.setViewportView(tableCajaMovimientos);

        btnImprimirLista.setText("Imprimir Lista");
        btnImprimirLista.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnImprimirListaActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpListaOperacionesLayout = new javax.swing.GroupLayout(jpListaOperaciones);
        jpListaOperaciones.setLayout(jpListaOperacionesLayout);
        jpListaOperacionesLayout.setHorizontalGroup(
            jpListaOperacionesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(scroll1, javax.swing.GroupLayout.DEFAULT_SIZE, 1110, Short.MAX_VALUE)
            .addGroup(jpListaOperacionesLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpListaOperacionesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpListaOperacionesLayout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addComponent(lbListaDeOperaciones)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnImprimirLista))
                    .addComponent(jSeparator3)
                    .addComponent(jSeparator2, javax.swing.GroupLayout.Alignment.TRAILING))
                .addContainerGap())
        );
        jpListaOperacionesLayout.setVerticalGroup(
            jpListaOperacionesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaOperacionesLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpListaOperacionesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbListaDeOperaciones)
                    .addComponent(btnImprimirLista))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator3, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll1, javax.swing.GroupLayout.DEFAULT_SIZE, 239, Short.MAX_VALUE))
        );

        lbTotalVentas.setText("Total Ventas:");

        lbTotalCompras.setText("Total Compras:");

        javax.swing.GroupLayout jpBotonesTotalesInferiorLayout = new javax.swing.GroupLayout(jpBotonesTotalesInferior);
        jpBotonesTotalesInferior.setLayout(jpBotonesTotalesInferiorLayout);
        jpBotonesTotalesInferiorLayout.setHorizontalGroup(
            jpBotonesTotalesInferiorLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpBotonesTotalesInferiorLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbTotalVentas)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(txtVentas, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lbTotalCompras)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(txtCompras, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jpBotonesTotalesInferiorLayout.setVerticalGroup(
            jpBotonesTotalesInferiorLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpBotonesTotalesInferiorLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jpBotonesTotalesInferiorLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(txtCompras, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbTotalCompras)
                    .addComponent(txtVentas, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbTotalVentas))
                .addContainerGap())
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jpHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpListaOperaciones, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpBotonesTotalesInferior, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jpHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpListaOperaciones, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpBotonesTotalesInferior, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnImprimirActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnImprimirActionPerformed
        imprimirMovimientoSeleccionado();
    }//GEN-LAST:event_btnImprimirActionPerformed

    private void btnImprimirListaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnImprimirListaActionPerformed
        imprimirListaMovimientos();
    }//GEN-LAST:event_btnImprimirListaActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnBuscarMovimientos;
    private javax.swing.JButton btnImprimir;
    private javax.swing.JButton btnImprimirLista;
    private javax.swing.JButton btnVer;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator3;
    private javax.swing.JComboBox jcbTipoMovimiento;
    private com.toedter.calendar.JDateChooser jdcFechaDesdeFiltro;
    private com.toedter.calendar.JDateChooser jdcFechaHastaFiltro;
    private javax.swing.JPanel jpBotonesTotalesInferior;
    private javax.swing.JPanel jpHeader;
    private javax.swing.JPanel jpListaOperaciones;
    private javax.swing.JLabel lbFechaDesde;
    private javax.swing.JLabel lbFechaHasta;
    private javax.swing.JLabel lbInformeDeCreditosyDebitos;
    private javax.swing.JLabel lbListaDeOperaciones;
    private javax.swing.JLabel lbTipoMovimiento;
    private javax.swing.JLabel lbTotalCompras;
    private javax.swing.JLabel lbTotalVentas;
    private javax.swing.JScrollPane scroll1;
    private javax.swing.JTable tableCajaMovimientos;
    private javax.swing.JTextField txtCompras;
    private javax.swing.JTextField txtVentas;
    // End of variables declaration//GEN-END:variables
}
