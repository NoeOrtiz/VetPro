package veterinaria.vista;

import java.awt.Color;
import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.GestorTablas;
import veterinaria.util.ui.EstiloHibrido;
import java.awt.Component;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import veterinaria.controlador.ProveedorControlador;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteService;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.entidad.Proveedor;
import veterinaria.entidad.StockProductoInfo;
import veterinaria.entidad.util.ProveedorItem;
import veterinaria.servicio.StockProductoService;
import veterinaria.servicio.StockAjusteService;
import veterinaria.vista.componentes.StockAjusteDialog;
import veterinaria.util.PermisoUI;
import veterinaria.vista.application.Application;

public class FormStockProducto extends javax.swing.JPanel {

    private final StockProductoService stockService = new StockProductoService();
    private final ProveedorControlador proveedorControlador = new ProveedorControlador();
    private final DecimalFormat df = new DecimalFormat("#,##0.00",
            java.text.DecimalFormatSymbols.getInstance(java.util.Locale.forLanguageTag("es-AR")));
    private PaginacionTablas paginas;
    private boolean restableciendo;
    private boolean permisoFicha, permisoListado, permisoActualizar;
    private boolean pendienteConsulta;
    private boolean cargandoFiltros = true;
    private boolean actualizandoFilas;
    private SwingWorker<CargaStock, Void> consultaStock;

    private record FiltrosStock(DefaultComboBoxModel<String> rubros,
            DefaultComboBoxModel<ProveedorItem> proveedores, String advertencias) { }

    private record CargaStock(FiltrosStock filtros, List<StockProductoInfo> productos, Exception error) { }
    private final JButton btnMovimientos = new JButton("Movimientos");
    private final JButton btnActualizarStock = new JButton("Actualizar");
    private final JLabel estadoConsulta = new JLabel(" ");
    private final JButton btnAjustarStock = new JButton("Ajustar stock");
    private final javax.swing.Timer demoraBusqueda = new javax.swing.Timer(260, e -> cargarTabla());

    public FormStockProducto() {
        initComponents();
        configurarVista();
        PermisoUI.aplicar(this);
        permisoFicha = btnImprimir.isEnabled();
        permisoListado = btnImprimirLista.isEnabled();
        permisoActualizar = btnActualizarStock.isEnabled();
        inicializarTabla();
        configurarCamposSoloLectura();
        jcbCategoria.setModel(new DefaultComboBoxModel<>(new String[]{"Todos"}));
        jcbProveedor.setModel(new DefaultComboBoxModel<>(new ProveedorItem[]{new ProveedorItem(null, "Todos")}));
        initListeners();
        habilitarFiltros(false);
        cargarTabla();
        SwingUtilities.invokeLater(txtBuscar::requestFocusInWindow);
    }

    private void configurarVista() {
        lbInformeDeStockDePRoductos.setText("Informe de stock");
        EstiloHibrido.tituloPrincipal(lbInformeDeStockDePRoductos);
        lbBuscarText.setText("Buscar producto:");
        lbCategoria.setText("Rubro:");
        lbEstadoStock.setText("Estado de stock:");
        txtBuscar.putClientProperty("JTextField.placeholderText", "Código o nombre del producto");
        btnVer.setText("Ver ficha");
        btnImprimir.setText("Imprimir ficha");
        btnImprimirLista.setText("Imprimir listado");
        EstiloHibrido.botonesSutiles(btnLimpiar);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", btnLimpiar);
        EstiloHibrido.estilizarAccionOperacion(btnVer, "ver_recibo.svg");
        EstiloHibrido.estilizarAccionOperacion(btnAjustarStock, "ajustes_stock.svg");
        EstiloHibrido.estilizarAccionOperacion(btnMovimientos, "movimientos_stock.svg");
        EstiloHibrido.estilizarAccionOperacion(btnImprimir, "imprimir_recibo.svg");
        EstiloHibrido.estilizarAccionOperacion(btnImprimirLista, "imprimir_recibo.svg");
        EstiloHibrido.estilizarAccionOperacion(btnActualizarStock, "actualizar.svg");
        for (JButton b : new JButton[]{btnLimpiar, btnAjustarStock, btnVer, btnMovimientos, btnImprimir, btnImprimirLista, btnActualizarStock}) {
            b.setPreferredSize(null); b.setMinimumSize(null); b.setMaximumSize(null);
            EstiloHibrido.alturaAcciones(b);
            Dimension d = b.getUI().getPreferredSize(b);
            int icono = b.getIcon() == null ? 0 : b.getIcon().getIconWidth() + b.getIconTextGap();
            int ancho = b.getFontMetrics(b.getFont()).stringWidth(b.getText()) + icono
                    + b.getInsets().left + b.getInsets().right + com.formdev.flatlaf.util.UIScale.scale(8);
            Dimension medida = new Dimension(Math.max(d.width, ancho),
                    com.formdev.flatlaf.util.UIScale.scale(34));
            b.setPreferredSize(medida); b.setMinimumSize(medida);
        }
        jpHeader.removeAll();
        jpHeader.setOpaque(false);
        jpHeader.setLayout(new MigLayout("insets 0, fillx, wrap 1, gapy 6, hidemode 3", "[0:pref,grow,fill]"));
        jpHeader.add(lbInformeDeStockDePRoductos, "growx");
        JPanel busqueda = new JPanel(new MigLayout("insets 0 0 0 8, fillx", "[][0:pref,grow,fill][]"));
        busqueda.setOpaque(false);
        busqueda.add(lbBuscarText); busqueda.add(txtBuscar, "h 34!, growx, wmin 0"); busqueda.add(btnLimpiar);
        jpHeader.add(busqueda, "growx");
        JPanel filtros = new JPanel(new MigLayout("insets 0 0 0 8, fillx, gapx 8", "[][0:pref,grow,fill]12[][0:pref,grow,fill]12[][0:pref,grow,fill]"));
        filtros.setOpaque(false);
        filtros.add(lbCategoria); filtros.add(jcbCategoria, "h 34!, wmin 0");
        filtros.add(lbProveedor); filtros.add(jcbProveedor, "h 34!, wmin 0");
        filtros.add(lbEstadoStock); filtros.add(jcbEstadoStock, "h 34!, wmin 0");
        jpHeader.add(filtros, "growx");
        JPanel acciones = EstiloHibrido.filaAcciones();
        ((java.awt.FlowLayout) acciones.getLayout()).setAlignment(java.awt.FlowLayout.RIGHT);
        for (JButton b : new JButton[]{btnAjustarStock, btnMovimientos, btnVer, btnImprimir, btnImprimirLista, btnActualizarStock}) {
            acciones.add(b);
        }
        JPanel encabezadoStock = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][0:pref]"));
        encabezadoStock.setOpaque(false);
        lbListaDeProductosStock.setText("Productos y stock");
        lbListaDeProductosStock.setFont(lbListaDeProductosStock.getFont().deriveFont(java.awt.Font.BOLD));
        encabezadoStock.add(lbListaDeProductosStock, "aligny center");
        encabezadoStock.add(acciones, "aligny center");
        jpHeader.add(encabezadoStock, "growx");
        estadoConsulta.setVisible(false);
        jpHeader.add(estadoConsulta, "growx");

        jpListaProductos.removeAll();
        jpListaProductos.setLayout(new BorderLayout(0, 4));
        jpListaProductos.setOpaque(false);
        scroll1.setBorder(BorderFactory.createEmptyBorder());
        scroll1.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll1.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll1.setWheelScrollingEnabled(false);
        scroll1.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        scroll1.setMinimumSize(new Dimension(0,0));
        jpListaProductos.setMinimumSize(new Dimension(0,0));
        jpListaProductos.add(scroll1, BorderLayout.CENTER);

        jpTotales.removeAll();
        jpTotales.setLayout(new MigLayout("insets 0, fillx, wrap 4, gapx 8",
                "[0:pref,grow,fill,sg totales][0:pref,grow,fill,sg totales]"
                + "[0:pref,grow,fill,sg totales][0:pref,grow,fill,sg totales]"));
        jpTotales.setOpaque(false);
        agregarIndicador("Productos", txtTotalProductosListado, 0x245B83, 0xA1D5FA);
        agregarIndicador("Valor del stock", txtValorTotalInventario, 0x28643C, 0xA8E4AE);
        agregarIndicador("Stock crítico", txtCantidadProductosStockMinimo, 0x805600, 0xF2CD75);
        txtCantidadProductosStockMinimo.setToolTipText("Productos en el mínimo o por debajo, incluidos los agotados.");
        agregarIndicador("Agotados", txtCantidadProductosSinStock, 0xA03340, 0xFFAAB2);
        removeAll();
        setMinimumSize(new Dimension(0,0));
        setBorder(BorderFactory.createEmptyBorder(10,16,10,16));
        setLayout(new BorderLayout(0,6));
        add(jpHeader, BorderLayout.NORTH);
        add(jpListaProductos, BorderLayout.CENTER);
        add(jpTotales, BorderLayout.SOUTH);
    }

    private void agregarIndicador(String titulo, JTextField campo, int claro, int oscuro) {
        JPanel p = new JPanel(new MigLayout("insets 5 10, fillx, wrap 1, gapy 1", "[0:pref,grow,fill]"));
        EstiloHibrido.superficies(p);
        p.putClientProperty("FlatLaf.style", "border: 0,0,0,0");
        p.add(new JLabel(titulo) {
            @Override
            public void updateUI() {
                super.updateUI();
                campo.setForeground(new Color(com.formdev.flatlaf.FlatLaf.isLafDark() ? oscuro : claro));
            }
        });
        campo.setFont(campo.getFont().deriveFont(java.awt.Font.BOLD, 16f));
        campo.setOpaque(false);
        campo.setBorder(BorderFactory.createEmptyBorder());
        campo.putClientProperty("FlatLaf.style", "border: 0,0,0,0");
        campo.setMargin(new java.awt.Insets(0,0,0,0));
        p.add(campo, "growx, h 22!, wmin 0");
        jpTotales.add(p, "growx");
    }

    private void inicializarTabla() {
        DefaultTableModel model = new DefaultTableModel(new Object[][]{},
                new String[]{"ID", "Código", "Producto", "Rubro", "Proveedor", "Precio de costo", "Precio de venta",
                    "Stock actual", "Stock mínimo", "Estado", "Valor en stock", "Seleccionar", "Unidad", "Estado comercial", "Origen del mínimo"}) {
            @Override public void fireTableChanged(javax.swing.event.TableModelEvent evento) {
                if (!actualizandoFilas) super.fireTableChanged(evento);
            }
            @Override public Class<?> getColumnClass(int col) {
                return col == 11 ? Boolean.class : (col == 7 || col == 8 ? Integer.class : Object.class);
            }
            @Override public boolean isCellEditable(int row, int col) { return col == 11; }
            @Override public void setValueAt(Object value, int row, int col) {
                if (col != 11) { super.setValueAt(value, row, col); return; }
                if (Boolean.TRUE.equals(value)) {
                    for (int i = 0; i < getRowCount(); i++)
                        if (i != row && Boolean.TRUE.equals(getValueAt(i, col))) super.setValueAt(false, i, col);
                }
                if (!java.util.Objects.equals(value, getValueAt(row,col))) super.setValueAt(value, row, col);
            }
        };
        tableStockProducto.setModel(model);
        if (tableStockProducto instanceof veterinaria.vista.table.AutoTable t) {
            t.setAjustarAnchoAutomaticamente(false);
            t.setAjustarAlturaAutomaticamente(false);
            t.setIgnorarActualizacionesCheckbox(true);
        }
        tableStockProducto.putClientProperty("vetpro.seleccion.rapida", Boolean.TRUE);
        // Los datos de la ficha y de impresión siguen en el modelo; no ocupan ancho visible.
        for (int col : new int[]{0,5,6,10,13,14}) {
            var cm = tableStockProducto.getColumnModel();
            cm.removeColumn(cm.getColumn(tableStockProducto.convertColumnIndexToView(col)));
        }
        tableStockProducto.moveColumn(tableStockProducto.convertColumnIndexToView(11), 0);
        tableStockProducto.moveColumn(tableStockProducto.convertColumnIndexToView(12), 6);
        tableStockProducto.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        tableStockProducto.setOpaque(true);
        EstiloHibrido.tablaClientes(tableStockProducto, -1);
        int[] anchos = {85,70,165,115,220,95,95,95,115};
        for (int i = 0; i < tableStockProducto.getColumnCount(); i++) {
            var col = tableStockProducto.getColumnModel().getColumn(i);
            col.setPreferredWidth(anchos[i]);
            col.setMinWidth(i == 0 ? 68 : 48);
            col.setCellRenderer(new veterinaria.vista.table.TableGradientCell(0));
        }
        tableStockProducto.getColumnModel().getColumn(0).setCellRenderer(new veterinaria.vista.table.TableGradientCheckBoxRenderer());
        EstiloHibrido.estadoStock(tableStockProducto, 9);
        var estadoColumna = tableStockProducto.getColumnModel().getColumn(tableStockProducto.convertColumnIndexToView(9));
        int anchoEstado = tableStockProducto.getFontMetrics(tableStockProducto.getFont()).stringWidth("Stock normal")
                + com.formdev.flatlaf.util.UIScale.scale(28);
        estadoColumna.setMinWidth(anchoEstado);
        estadoColumna.setPreferredWidth(Math.max(estadoColumna.getPreferredWidth(), anchoEstado));
        // La consulta original aplica los filtros sobre todo el inventario;
        // este paginador solo divide sus resultados, nunca los totales.
        paginas = new PaginacionTablas(tableStockProducto, new JTextField(), 18, 1, 2);
        paginas.preservarRenderizadoresPersonalizados();
        paginas.activarBusquedaPorPrefijo();
        tableStockProducto.getTableHeader().setReorderingAllowed(false);
        if (tableStockProducto.getRowSorter() instanceof javax.swing.table.TableRowSorter<?> ordenador)
            ordenador.setSortable(11, false);
        paginas.activarOrdenGlobal();
        java.util.List<java.util.function.IntUnaryOperator> alturas = new java.util.ArrayList<>();
        for (int col : new int[]{1,2,3,4,7,8,12})
            alturas.add(EstiloHibrido.envolverColumnaAjustada(tableStockProducto,
                    tableStockProducto.convertColumnIndexToView(col), col == 1 || col == 2 ? txtBuscar : null));
        paginas.activarFilasMultilinea(fila -> alturas.stream().mapToInt(h -> h.applyAsInt(fila)).max().orElse(32));
        jpListaProductos.add(paginas.getControles(), BorderLayout.SOUTH);
        GestorTablas.instalarSeleccion(tableStockProducto, this::actualizarAcciones);
        actualizarAcciones();
    }

    private int filaSeleccionada() {
        var m = tableStockProducto.getModel();
        for (int i=0; i<m.getRowCount(); i++)
            if (Boolean.TRUE.equals(m.getValueAt(i,11)) && tableStockProducto.convertRowIndexToView(i)>=0) return i;
        return -1;
    }

    private void actualizarAcciones() {
        boolean sel = !pendienteConsulta && filaSeleccionada() >= 0;
        btnVer.setEnabled(sel); btnMovimientos.setEnabled(sel);
        boolean ajustar = StockAjusteService.puedeAjustar();
        btnAjustarStock.setVisible(ajustar);
        btnAjustarStock.setEnabled(sel && ajustar);
        btnImprimir.setEnabled(sel && permisoFicha);
        btnImprimirLista.setEnabled(!pendienteConsulta && permisoListado && tableStockProducto.getModel().getRowCount()>0);
    }

    private void limpiarTabla() {
        ((DefaultTableModel) tableStockProducto.getModel()).setRowCount(0);
    }

    private void abrirDetalleProductoSeleccionado() {
        int fila = filaSeleccionada();
        if (fila < 0 || pendienteConsulta) return;
        var m = tableStockProducto.getModel();
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "Ficha de stock", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        var area = EstiloHibrido.areaUtilDialogo(d);
        int ancho = Math.min(com.formdev.flatlaf.util.UIScale.scale(960), area.width - 32);
        int altoMaximo = area.height - 40;
        JPanel panel = new JPanel(new MigLayout("insets 12, fillx, wrap 1, gapy 8", "[0:pref,grow,fill]"));
        JTextArea titulo = textoFicha(nvl(m.getValueAt(fila,2)), true);
        titulo.setFont(titulo.getFont().deriveFont(java.awt.Font.BOLD, 20f));
        panel.add(titulo, "growx, wmin 0");
        JPanel tarjetas = new JPanel(new MigLayout("insets 0, fillx, wrap 2, gapx 10",
                "[0:pref,grow,fill,sg ficha][0:pref,grow,fill,sg ficha]"));
        tarjetas.setOpaque(false);

        JPanel datos = bloqueFicha("Datos del producto");
        agregarDato(datos,"Código",m.getValueAt(fila,1),false);
        agregarDato(datos,"Rubro",m.getValueAt(fila,3),false);
        agregarDato(datos,"Proveedor principal",m.getValueAt(fila,4),false);
        agregarDato(datos,"Estado comercial",m.getValueAt(fila,13),false);

        JPanel precios = bloqueFicha("Valorización");
        agregarDato(precios,"Costo vigente",m.getValueAt(fila,5),true);
        agregarDato(precios,"Precio de venta estimado",m.getValueAt(fila,6),true);
        agregarDato(precios,"Valor del inventario a costo",m.getValueAt(fila,10),true);

        JPanel izquierda = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 10", "[0:pref,grow,fill]"));
        izquierda.setOpaque(false);
        izquierda.add(datos,"growx");
        izquierda.add(precios,"growx");
        tarjetas.add(izquierda,"growx, aligny top");

        JPanel stock = bloqueFicha("Inventario");
        agregarDato(stock,"Stock actual",m.getValueAt(fila,7),true);
        agregarDato(stock,"Stock mínimo efectivo",m.getValueAt(fila,8),true);
        agregarDato(stock,"Unidad",m.getValueAt(fila,12),false);
        agregarDato(stock,"Estado",m.getValueAt(fila,9),false);
        agregarDato(stock,"Origen del mínimo",m.getValueAt(fila,14),false);
        int faltante = Math.max(0, ((Number)m.getValueAt(fila,8)).intValue()-((Number)m.getValueAt(fila,7)).intValue());
        agregarDato(stock,"Faltante hasta el mínimo",faltante,true);
        JLabel nota = new JLabel("Sin descontar pedidos pendientes.");
        stock.add(nota,"span 2, growx, wrap");
        tarjetas.add(stock,"growx, aligny top");
        panel.add(tarjetas,"growx");

        JButton cerrar = new JButton("Cerrar");
        EstiloHibrido.botonesPrimarios(cerrar);
        EstiloHibrido.alturaAcciones(cerrar);
        cerrar.addActionListener(e -> d.dispose());
        JPanel acciones = EstiloHibrido.filaAcciones(); acciones.add(cerrar);
        JPanel contenido = new JPanel(new BorderLayout());
        contenido.setOpaque(false);
        contenido.add(panel, BorderLayout.NORTH);
        JScrollPane sc = new JScrollPane(contenido);
        sc.setBorder(BorderFactory.createEmptyBorder());
        sc.setViewportBorder(null);
        sc.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sc.getVerticalScrollBar().setUnitIncrement(16);
        d.add(sc,BorderLayout.CENTER); d.add(acciones,BorderLayout.SOUTH);
        // Crear el peer y medir el contenido con el ancho definitivo antes de mostrar.
        d.pack();
        d.setSize(ancho, Math.min(com.formdev.flatlaf.util.UIScale.scale(600), altoMaximo));
        d.validate();
        panel.setSize(Math.max(1, sc.getViewport().getExtentSize().width), panel.getHeight());
        panel.doLayout();
        int altoNatural = panel.getPreferredSize().height + acciones.getPreferredSize().height
                + d.getInsets().top + d.getInsets().bottom + 12;
        d.setSize(ancho, Math.min(altoMaximo, Math.max(altoNatural, com.formdev.flatlaf.util.UIScale.scale(440))));
        EstiloHibrido.centrarDialogo(d);
        d.setVisible(true);
    }

    private JPanel bloqueFicha(String titulo) {
        JPanel p = new JPanel(new MigLayout("insets 10 12, fillx, wrap 2, gapx 10, gapy 5",
                "[0:pref,grow,fill][0:pref,grow,fill]"));
        EstiloHibrido.superficies(p);
        p.putClientProperty("FlatLaf.style", "border: 0,0,0,0");
        JLabel t = new JLabel(titulo);
        t.setFont(t.getFont().deriveFont(java.awt.Font.BOLD, 15f));
        p.add(t,"span 2, growx, wrap");
        return p;
    }

    private static JTextArea textoFicha(String texto, boolean destacado) {
        JTextArea dato = new JTextArea(texto);
        dato.setOpaque(false);
        dato.setEditable(false);
        dato.setFocusable(false);
        dato.setLineWrap(true);
        dato.setWrapStyleWord(true);
        dato.setRows(1);
        dato.setColumns(1);
        dato.setBorder(BorderFactory.createEmptyBorder());
        dato.setFont(UIManager.getFont("Label.font").deriveFont(destacado ? java.awt.Font.BOLD : java.awt.Font.PLAIN));
        return dato;
    }

    private void agregarDato(JPanel p,String nombre,Object valor,boolean metrica) {
        JTextArea rotulo = textoFicha(nombre + ":", false);
        JTextArea dato = textoFicha(nvl(valor), true);
        if (metrica) dato.setFont(dato.getFont().deriveFont(16f));
        p.add(rotulo,"growx, wmin 0, aligny top");
        p.add(dato,"growx, wmin 0, aligny top");
    }

    private void initListeners() {
        demoraBusqueda.setRepeats(false);
        btnBuscar.addActionListener(e -> cargarTabla());
        btnLimpiar.addActionListener(e -> limpiarFiltros());
        btnVer.addActionListener(e -> abrirDetalleProductoSeleccionado());
        btnAjustarStock.addActionListener(e -> {
            int fila = filaSeleccionada();
            if (fila < 0 || pendienteConsulta) return;
            var modelo = tableStockProducto.getModel();
            if (StockAjusteDialog.mostrar(this, (Integer) modelo.getValueAt(fila, 0),
                    modelo.getValueAt(fila, 1) + " — " + modelo.getValueAt(fila, 2))) {
                cargarTabla();
            }
        });
        btnMovimientos.addActionListener(e -> {
            int fila = filaSeleccionada();
            if (fila>=0 && !pendienteConsulta) veterinaria.vista.componentes.DetalleStockProductoDialog.mostrar(
                    SwingUtilities.getWindowAncestor(this), (Integer)tableStockProducto.getModel().getValueAt(fila,0));
        });
        btnActualizarStock.addActionListener(e -> cargarTabla());
        txtBuscar.addActionListener(e -> cargarTabla());
        txtBuscar.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void cambio() {
                if (restableciendo) return;
                if (consultaStock != null) {
                    var anterior = consultaStock;
                    consultaStock = null;
                    anterior.cancel(true);
                }
                pendienteConsulta = true; actualizarAcciones(); demoraBusqueda.restart();
            }
            public void insertUpdate(javax.swing.event.DocumentEvent e) { cambio(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { cambio(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { cambio(); }
        });
        jcbCategoria.addActionListener(e -> cargarTabla());
        jcbProveedor.addActionListener(e -> cargarTabla());
        jcbEstadoStock.addActionListener(e -> cargarTabla());
    }

    private void configurarCamposSoloLectura() {
        txtTotalProductosListado.setEditable(false);
        txtTotalProductosListado.setFocusable(false);
        txtTotalUnidadesEnStock.setEditable(false);
        txtTotalUnidadesEnStock.setFocusable(false);
        txtValorTotalInventario.setEditable(false);
        txtValorTotalInventario.setFocusable(false);
        txtCantidadProductosStockMinimo.setEditable(false);
        txtCantidadProductosStockMinimo.setFocusable(false);
        txtCantidadProductosSinStock.setEditable(false);
        txtCantidadProductosSinStock.setFocusable(false);
    }

    private ReporteRequest construirRequestProductoSeleccionado() {
        int row = filaSeleccionada();
        if (row < 0 || pendienteConsulta) return null;

        DefaultTableModel m = (DefaultTableModel) tableStockProducto.getModel();

        return new ReporteRequest()
                .put("idProducto", m.getValueAt(row, 0))
                .put("codigo", nvl(m.getValueAt(row, 1)))
                .put("producto", nvl(m.getValueAt(row, 2)))
                .put("categoria", nvl(m.getValueAt(row, 3)))
                .put("proveedor", nvl(m.getValueAt(row, 4)))
                .put("precioCompra", nvl(m.getValueAt(row, 5)))
                .put("precioVenta", nvl(m.getValueAt(row, 6)))
                .put("stockActual", nvl(m.getValueAt(row, 7)))
                .put("stockMinimo", nvl(m.getValueAt(row, 8)))
                .put("estado", nvl(m.getValueAt(row, 9)))
                .put("valorEnStock", nvl(m.getValueAt(row, 10)))
                .put("emisor", Application.getNombreApellidoUsuarioLogeado());
    }

    private String construirResumenFiltros() {
        StringBuilder sb = new StringBuilder();

        String texto = txtBuscar.getText() != null ? txtBuscar.getText().trim() : "";
        String categoria = (jcbCategoria.getSelectedItem() != null) ? String.valueOf(jcbCategoria.getSelectedItem()).trim() : "Todos";
        Object provSel = jcbProveedor.getSelectedItem();
        String proveedor = (provSel != null) ? String.valueOf(provSel).trim() : "Todos";
        String estado = (jcbEstadoStock.getSelectedItem() != null) ? String.valueOf(jcbEstadoStock.getSelectedItem()).trim() : "Todos";

        sb.append("Búsqueda: ").append(texto.isEmpty() ? "(sin filtro)" : texto);
        sb.append("\nCategoría: ").append((categoria.isEmpty() || "Todos".equalsIgnoreCase(categoria)) ? "Todas" : categoria);
        sb.append("\nProveedor: ").append((proveedor.isEmpty() || proveedor.startsWith("Todos")) ? "Todos" : proveedor);
        sb.append("\nEstado: ").append((estado.isEmpty() || "Todos".equalsIgnoreCase(estado)) ? "Todos" : estado);

        return sb.toString();
    }

    private void imprimirDetalleProductoSeleccionado() {
        ReporteRequest req = construirRequestProductoSeleccionado();
        if (req == null) {
            JOptionPane.showMessageDialog(this, "Seleccione un producto para imprimir.", "Impresión", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // 🚀 AL EJECUTOR: Corre en segundo plano y muestra la barra animada de carga
        veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(this,
                "Configurar informe de stock de producto", ReporteTipo.STOCK_PRODUCTO_REGISTRO, req);
    }

    private void imprimirTablaStock() {
        if (pendienteConsulta || tableStockProducto.getModel().getRowCount() <= 0) {
            JOptionPane.showMessageDialog(this, "No hay datos en la tabla para imprimir.", "Impresión", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // 1. Armamos los parámetros con toda la info de los totales del stock
        ReporteRequest req = new ReporteRequest()
                .put("tabla", new JTable(new DefaultTableModel(copiarFilasInforme(), new String[]{"ID","Código","Producto","Rubro","Proveedor","Precio de costo","Precio de venta","Stock actual","Stock mínimo","Estado","Valor en stock"})))
                .put("filtros", construirResumenFiltros())
                .put("totalProductos", txtTotalProductosListado.getText())
                .put("totalUnidades", txtTotalUnidadesEnStock.getText())
                .put("valorInventario", txtValorTotalInventario.getText().replace("$", "").strip())
                .put("cantidadStockMinimo", txtCantidadProductosStockMinimo.getText())
                .put("cantidadSinStock", txtCantidadProductosSinStock.getText())
                .put("emisor", Application.getNombreApellidoUsuarioLogeado());

        // 2. 🚀 AL EJECUTOR: Limpio, seguro y asíncrono
        veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(this,
                "Configurar informe de stock", ReporteTipo.STOCK_PRODUCTO_LISTADO, req);
    }

    private Object[][] copiarFilasInforme() {
        var modelo = tableStockProducto.getModel();
        Object[][] filas = new Object[modelo.getRowCount()][11];
        for (int i=0;i<filas.length;i++) for (int j=0;j<11;j++) filas[i][j]=modelo.getValueAt(i,j);
        return filas;
    }

    private FiltrosStock consultarFiltros() {
        StringBuilder advertencias = new StringBuilder();

        // Categorías (Rubros)
        DefaultComboBoxModel<String> catModel = new DefaultComboBoxModel<>();
        catModel.addElement("Todos");
        try {
            List<String> rubros = stockService.listarRubros();
            if (rubros != null) {
                for (String r : rubros) {
                    if (r != null && !r.trim().isEmpty()) {
                        catModel.addElement(r.trim());
                    }
                }
            }
        } catch (Exception ex) {
            System.err.println("Error cargando rubros en FormStockProducto: " + ex.getMessage());
            advertencias.append("- No se pudieron cargar las categorías.\n");
        }

        // Proveedores
        DefaultComboBoxModel<ProveedorItem> provModel = new DefaultComboBoxModel<>();
        provModel.addElement(new ProveedorItem(null, "Todos"));
        try {
            List<Proveedor> proveedores = proveedorControlador.buscarTodosLosProveedores();
            if (proveedores != null) {
                for (Proveedor p : proveedores) {
                    String nombre = (p.getRazonSocial() != null && !p.getRazonSocial().trim().isEmpty())
                            ? p.getRazonSocial()
                            : (p.getPersona() != null
                            ? (safe(p.getPersona().getNombre()) + " " + safe(p.getPersona().getApellido())).trim()
                            : "Proveedor #" + p.getIdProveedor());
                    provModel.addElement(new ProveedorItem(p.getIdProveedor(), nombre));
                }
            }
        } catch (Exception ex) {
            System.err.println("Error cargando proveedores en FormStockProducto: " + ex.getMessage());
            advertencias.append("- No se pudieron cargar los proveedores.\n");
        }

        return new FiltrosStock(catModel, provModel, advertencias.toString());
    }

    private void habilitarFiltros(boolean habilitado) {
        txtBuscar.setEnabled(habilitado);
        jcbCategoria.setEnabled(habilitado);
        jcbProveedor.setEnabled(habilitado);
        jcbEstadoStock.setEnabled(habilitado);
        btnActualizarStock.setEnabled(habilitado && permisoActualizar);
        btnLimpiar.setEnabled(habilitado);
    }

    private void cargarTabla() {
        if (restableciendo) return;
        demoraBusqueda.stop();
        pendienteConsulta = true;
        paginas.limpiarSeleccion();
        actualizarAcciones();
        estadoConsulta.setText("Cargando inventario…");
        estadoConsulta.setVisible(true);
        if (consultaStock != null) consultaStock.cancel(true);

        String q = txtBuscar.getText();
        String rubro = (String) jcbCategoria.getSelectedItem();
        ProveedorItem provItem = (ProveedorItem) jcbProveedor.getSelectedItem();
        Integer idProveedor = (provItem != null) ? provItem.getIdProveedor() : null;

        StockProductoInfo.EstadoStock estado = null;
        String est = (String) jcbEstadoStock.getSelectedItem();
        if (est != null) {
            if ("Sin Stock".equalsIgnoreCase(est) || "Sin stock".equalsIgnoreCase(est)) {
                estado = StockProductoInfo.EstadoStock.SIN_STOCK;
            } else if ("Stock normal".equalsIgnoreCase(est) || "Con stock normal".equalsIgnoreCase(est)
                    || "Con Stock".equalsIgnoreCase(est) || "Con stock".equalsIgnoreCase(est)) {
                estado = StockProductoInfo.EstadoStock.NORMAL;
            } else if ("Bajo mínimo".equalsIgnoreCase(est) || "Bajo minimo".equalsIgnoreCase(est)) {
                estado = StockProductoInfo.EstadoStock.BAJO;
            }
        }

        if (rubro != null && "Todos".equalsIgnoreCase(rubro.trim())) {
            rubro = null;
        }
        if (idProveedor != null && idProveedor <= 0) {
            idProveedor = null;
        }

        String rubroConsulta = rubro;
        Integer proveedorConsulta = idProveedor;
        StockProductoInfo.EstadoStock estadoFiltro = estado;
        boolean incluirFiltros = cargandoFiltros;
        consultaStock = new SwingWorker<>() {
            @Override
            protected CargaStock doInBackground() {
                FiltrosStock filtros = incluirFiltros ? consultarFiltros() : null;
                try {
                    List<StockProductoInfo> productos = stockService.buscar(null, rubroConsulta,
                            proveedorConsulta, estadoFiltro);
                    if (productos != null && q != null && !q.isBlank()) {
                        productos = productos.stream().filter(s ->
                                veterinaria.util.ManejoTablas.coincideBusqueda(s.getCodigo(), q, true)
                                || veterinaria.util.ManejoTablas.coincideBusqueda(s.getProducto(), q, true)).toList();
                    }
                    return new CargaStock(filtros, productos, null);
                } catch (Exception ex) {
                    return new CargaStock(filtros, null, ex);
                }
            }

            @Override
            protected void done() {
                if (this != consultaStock || isCancelled()) return;
                consultaStock = null;
                try {
                    aplicarCarga(get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    informarErrorCarga(ex);
                } catch (java.util.concurrent.ExecutionException ex) {
                    informarErrorCarga(ex);
                }
            }
        };
        consultaStock.execute();
    }

    private void aplicarCarga(CargaStock carga) {
        if (carga.filtros() != null) {
            restableciendo = true;
            try {
                jcbCategoria.setModel(carga.filtros().rubros());
                jcbProveedor.setModel(carga.filtros().proveedores());
            } finally {
                restableciendo = false;
            }
            cargandoFiltros = false;
            habilitarFiltros(true);
            if (isShowing()) txtBuscar.requestFocusInWindow();
        }
        if (carga.error() != null) {
            informarErrorCarga(carga.error());
        } else {
            mostrarProductos(carga.productos());
        }
        if (isShowing() && carga.filtros() != null && !carga.filtros().advertencias().isEmpty()) {
            JOptionPane.showMessageDialog(this, "El formulario se abrió con filtros parciales.\n\n"
                    + carga.filtros().advertencias(), "Advertencia de carga", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void informarErrorCarga(Exception ex) {
        cargandoFiltros = false;
        pendienteConsulta = false;
        habilitarFiltros(true);
        limpiarTabla();
        estadoConsulta.setText("No se pudo actualizar el inventario.");
        estadoConsulta.setVisible(true);
        txtTotalProductosListado.setText("—");
        txtTotalUnidadesEnStock.setText("");
        txtValorTotalInventario.setText("—");
        txtCantidadProductosStockMinimo.setText("—");
        txtCantidadProductosSinStock.setText("—");
        paginas.actualizar();
        actualizarAcciones();
        if (isShowing()) {
            JOptionPane.showMessageDialog(this, "Error al cargar stock: " + ex.getMessage(),
                    "Stock", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void mostrarProductos(List<StockProductoInfo> lista) {
        if (lista == null) {
            lista = java.util.Collections.emptyList();
        }

        int totalProductos = 0;
        java.util.Map<String,Long> unidades = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        int sinStock = 0;
        int bajoMinimo = 0;
        BigDecimal valorInventario = BigDecimal.ZERO;

        DefaultTableModel m = (DefaultTableModel) tableStockProducto.getModel();
        actualizandoFilas = true;
        try {
            m.setRowCount(0);
            for (StockProductoInfo s : lista) {
                totalProductos++;
                int stockActual = (s.getStockActual() == null) ? 0 : s.getStockActual();
                int stockMinimo = (s.getStockMinimo() == null) ? 0 : s.getStockMinimo();
                String unidad = nvl(s.getUnidad()).strip();
                if (unidad.isEmpty() || "Seleccionar".equalsIgnoreCase(unidad)) unidad = "Sin unidad definida";
                if ("Unidad".equalsIgnoreCase(unidad)) unidad = "Unidades";
                unidades.merge(unidad, (long)stockActual, Long::sum);
                StockProductoInfo.EstadoStock estCalc = s.getEstado();
                if (estCalc == StockProductoInfo.EstadoStock.SIN_STOCK) {
                    sinStock++;
                } else if (estCalc == StockProductoInfo.EstadoStock.BAJO) {
                    bajoMinimo++;
                }
                valorInventario = valorInventario.add(s.getValorEnStock());

                m.addRow(new Object[]{
                    s.getIdProducto(),
                    nvl(s.getCodigo()),
                    nvl(s.getProducto()),
                    nvl(s.getRubro()),
                    nvl(s.getProveedor()),
                    money(s.getPrecioCompra()),
                    money(s.getPrecioVenta()),
                    stockActual,
                    stockMinimo,
                    estadoAmigable(estCalc),
                    money(s.getValorEnStock()), false, unidad, s.getEstadoComercial(), s.getOrigenMinimo()
                });
            }
        } finally {
            actualizandoFilas = false;
            m.fireTableDataChanged();
        }

        txtTotalProductosListado.setText(String.valueOf(totalProductos));
        String desglose = unidades.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).collect(java.util.stream.Collectors.joining("  |  "));
        txtTotalUnidadesEnStock.setText(desglose);
        txtValorTotalInventario.setText("$ " + df.format(valorInventario));
        txtCantidadProductosSinStock.setText(String.valueOf(sinStock));
        txtCantidadProductosStockMinimo.setText(String.valueOf(bajoMinimo + sinStock));
        estadoConsulta.setVisible(false);
        btnActualizarStock.setToolTipText("Última consulta — " + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")));
        pendienteConsulta = false;
        paginas.establecerFiltroAdicional(null);
        actualizarAcciones();
    }

    private void limpiarFiltros() {
        restableciendo = true;
        try {
        txtBuscar.setText("");
        if (jcbCategoria.getItemCount() > 0) {
            jcbCategoria.setSelectedIndex(0);
        }
        if (jcbProveedor.getItemCount() > 0) {
            jcbProveedor.setSelectedIndex(0);
        }
        if (jcbEstadoStock.getItemCount() > 0) {
            jcbEstadoStock.setSelectedIndex(0);
        }
        } finally { restableciendo = false; }
        cargarTabla();
        txtBuscar.requestFocusInWindow();
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }

    private String nvl(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private String money(BigDecimal v) {
        if (v == null) {
            return "$ 0,00";
        }
        return "$ " + df.format(v);
    }

    private String estadoAmigable(StockProductoInfo.EstadoStock estado) {
        if (estado == null) {
            return "";
        }
        switch (estado) {
            case SIN_STOCK:
                return "Agotado";
            case BAJO:
                return "Stock bajo";
            case NORMAL:
            default:
                return "Stock normal";
        }
    }

    /**
     * Render de estado para resaltar SIN_STOCK/BAJO/NORMAL.
     */
    private static class EstadoRenderer extends DefaultTableCellRenderer {

        @Override
        public Component getTableCellRendererComponent(javax.swing.JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            // Asegura que se pinten background/foreground
            if (c instanceof javax.swing.JComponent) {
                ((javax.swing.JComponent) c).setOpaque(true);
            }

            if (isSelected) {
                // Respetar colores del Look&Feel en selección
                c.setBackground(table.getSelectionBackground());
                c.setForeground(table.getSelectionForeground());
                return c;
            }

            String v = value != null ? value.toString().trim() : "";
            if ("SIN_STOCK".equalsIgnoreCase(v) || "SIN STOCK".equalsIgnoreCase(v)) {
                c.setBackground(new Color(255, 230, 230));
                c.setForeground(new Color(120, 0, 0)); // rojo oscuro para contraste
            } else if ("BAJO".equalsIgnoreCase(v) || "STOCK BAJO".equalsIgnoreCase(v)) {
                c.setBackground(new Color(255, 250, 210));
                c.setForeground(Color.BLACK);
            } else {
                c.setBackground(new Color(230, 255, 230));
                c.setForeground(new Color(0, 90, 0)); // verde oscuro para contraste
            }
            return c;
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jpHeader = new javax.swing.JPanel();
        lbInformeDeStockDePRoductos = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        lbBuscarText = new javax.swing.JLabel();
        lbBuscar = new javax.swing.JLabel();
        txtBuscar = new javax.swing.JTextField();
        lbCategoria = new javax.swing.JLabel();
        jcbCategoria = new javax.swing.JComboBox<>();
        lbProveedor = new javax.swing.JLabel();
        jcbProveedor = new javax.swing.JComboBox();
        lbEstadoStock = new javax.swing.JLabel();
        jcbEstadoStock = new javax.swing.JComboBox<>();
        btnImprimir = new javax.swing.JButton();
        btnVer = new javax.swing.JButton();
        btnBuscar = new javax.swing.JButton();
        btnLimpiar = new javax.swing.JButton();
        jpListaProductos = new javax.swing.JPanel();
        jSeparator2 = new javax.swing.JSeparator();
        lbListaDeProductosStock = new javax.swing.JLabel();
        jSeparator3 = new javax.swing.JSeparator();
        scroll1 = new javax.swing.JScrollPane();
        tableStockProducto = new veterinaria.vista.table.AutoTable();
        btnImprimirLista = new javax.swing.JButton();
        jpTotales = new javax.swing.JPanel();
        lbTotalProductosListado = new javax.swing.JLabel();
        txtTotalProductosListado = new javax.swing.JTextField();
        lbTotalUnidadesEnStock = new javax.swing.JLabel();
        txtTotalUnidadesEnStock = new javax.swing.JTextField();
        lbValorTotalInventario = new javax.swing.JLabel();
        txtValorTotalInventario = new javax.swing.JTextField();
        lbCantidadProductosStockMinimo = new javax.swing.JLabel();
        txtCantidadProductosStockMinimo = new javax.swing.JTextField();
        lbCantidadProductosSinStock = new javax.swing.JLabel();
        txtCantidadProductosSinStock = new javax.swing.JTextField();

        lbInformeDeStockDePRoductos.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbInformeDeStockDePRoductos.setText("Informe de Stock de Productos");

        lbBuscarText.setText("BUSCAR:");

        lbBuscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/veterinaria/icon/png/search.png"))); // NOI18N

        lbCategoria.setText("Categoría:");

        jcbCategoria.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Categoría" }));

        lbProveedor.setText("Proveedor:");

        jcbProveedor.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Seleccionar Proveedor" }));

        lbEstadoStock.setText("Estado Stock:");

        jcbEstadoStock.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Todos", "Stock normal", "Sin Stock", "Bajo mínimo" }));

        btnImprimir.setText("Imprimir");
        btnImprimir.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnImprimirActionPerformed(evt);
            }
        });

        btnVer.setText("Ver ");

        btnBuscar.setText("Buscar");

        btnLimpiar.setText("Limpiar");

        javax.swing.GroupLayout jpHeaderLayout = new javax.swing.GroupLayout(jpHeader);
        jpHeader.setLayout(jpHeaderLayout);
        jpHeaderLayout.setHorizontalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGap(23, 23, 23)
                        .addComponent(lbInformeDeStockDePRoductos)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addGap(6, 6, 6)
                                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lbBuscarText)
                                    .addGroup(jpHeaderLayout.createSequentialGroup()
                                        .addComponent(lbBuscar)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(txtBuscar, javax.swing.GroupLayout.PREFERRED_SIZE, 210, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jcbCategoria, javax.swing.GroupLayout.PREFERRED_SIZE, 178, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(lbCategoria))
                                .addGap(18, 18, 18)
                                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lbProveedor)
                                    .addComponent(jcbProveedor, javax.swing.GroupLayout.PREFERRED_SIZE, 178, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGap(18, 18, 18)
                                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lbEstadoStock)
                                    .addGroup(jpHeaderLayout.createSequentialGroup()
                                        .addComponent(jcbEstadoStock, javax.swing.GroupLayout.PREFERRED_SIZE, 150, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                        .addComponent(btnBuscar)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(btnLimpiar)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(btnVer)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(btnImprimir))))
                            .addComponent(jSeparator1))))
                .addContainerGap())
        );
        jpHeaderLayout.setVerticalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addComponent(lbInformeDeStockDePRoductos)
                .addGap(18, 18, 18)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addComponent(lbBuscarText)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addComponent(txtBuscar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(3, 3, 3))
                            .addComponent(lbBuscar, javax.swing.GroupLayout.Alignment.TRAILING))
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpHeaderLayout.createSequentialGroup()
                        .addGap(1, 1, 1)
                        .addComponent(lbCategoria)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbCategoria, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpHeaderLayout.createSequentialGroup()
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(lbProveedor, javax.swing.GroupLayout.PREFERRED_SIZE, 16, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbEstadoStock))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(btnImprimir)
                                .addComponent(btnVer))
                            .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(jcbProveedor, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jcbEstadoStock, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(btnBuscar)
                                .addComponent(btnLimpiar)))))
                .addContainerGap())
        );

        lbListaDeProductosStock.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbListaDeProductosStock.setText("Lista de Productos & Stock");

        scroll1.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableStockProducto.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID", "Código", "Producto", "Categoría", "Proveedor", "Precio Compra", "Precio Venta", "Stock Actual", "Stock Mínimo", "Estado", "Valor Potencial Stock"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableStockProducto.setMaximumSize(null);
        tableStockProducto.setMinimumSize(new java.awt.Dimension(0, 0));
        tableStockProducto.getTableHeader().setReorderingAllowed(false);
        scroll1.setViewportView(tableStockProducto);

        btnImprimirLista.setText("Imprimir Lista");
        btnImprimirLista.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnImprimirListaActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpListaProductosLayout = new javax.swing.GroupLayout(jpListaProductos);
        jpListaProductos.setLayout(jpListaProductosLayout);
        jpListaProductosLayout.setHorizontalGroup(
            jpListaProductosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaProductosLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpListaProductosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpListaProductosLayout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addComponent(lbListaDeProductosStock)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnImprimirLista))
                    .addComponent(jSeparator3)
                    .addComponent(jSeparator2, javax.swing.GroupLayout.Alignment.TRAILING))
                .addContainerGap())
            .addComponent(scroll1, javax.swing.GroupLayout.Alignment.TRAILING)
        );
        jpListaProductosLayout.setVerticalGroup(
            jpListaProductosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaProductosLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpListaProductosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbListaDeProductosStock)
                    .addComponent(btnImprimirLista))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator3, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll1, javax.swing.GroupLayout.DEFAULT_SIZE, 253, Short.MAX_VALUE))
        );

        lbTotalProductosListado.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbTotalProductosListado.setText("Total Productos Listados:");

        lbTotalUnidadesEnStock.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbTotalUnidadesEnStock.setText("Total Unidades en Stock:");

        lbValorTotalInventario.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbValorTotalInventario.setText("Valor Inventario Total: $");

        lbCantidadProductosStockMinimo.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbCantidadProductosStockMinimo.setText("Cantidad de Productos Stock Mínimo:");

        lbCantidadProductosSinStock.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbCantidadProductosSinStock.setText("Cantidad de Productos Sin Stock:");

        javax.swing.GroupLayout jpTotalesLayout = new javax.swing.GroupLayout(jpTotales);
        jpTotales.setLayout(jpTotalesLayout);
        jpTotalesLayout.setHorizontalGroup(
            jpTotalesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpTotalesLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpTotalesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpTotalesLayout.createSequentialGroup()
                        .addComponent(lbTotalProductosListado)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtTotalProductosListado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(lbTotalUnidadesEnStock)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtTotalUnidadesEnStock, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(lbValorTotalInventario)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtValorTotalInventario, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jpTotalesLayout.createSequentialGroup()
                        .addComponent(lbCantidadProductosStockMinimo)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtCantidadProductosStockMinimo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(lbCantidadProductosSinStock)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtCantidadProductosSinStock, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jpTotalesLayout.setVerticalGroup(
            jpTotalesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpTotalesLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jpTotalesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbTotalProductosListado)
                    .addComponent(txtTotalProductosListado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbTotalUnidadesEnStock)
                    .addComponent(txtTotalUnidadesEnStock, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbValorTotalInventario)
                    .addComponent(txtValorTotalInventario, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jpTotalesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbCantidadProductosStockMinimo)
                    .addComponent(txtCantidadProductosStockMinimo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbCantidadProductosSinStock)
                    .addComponent(txtCantidadProductosSinStock, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jpHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpListaProductos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpTotales, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jpHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpListaProductos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpTotales, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnImprimirActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnImprimirActionPerformed
        imprimirDetalleProductoSeleccionado();
    }//GEN-LAST:event_btnImprimirActionPerformed

    private void btnImprimirListaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnImprimirListaActionPerformed
        imprimirTablaStock();
    }//GEN-LAST:event_btnImprimirListaActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnBuscar;
    private javax.swing.JButton btnImprimir;
    private javax.swing.JButton btnImprimirLista;
    private javax.swing.JButton btnLimpiar;
    private javax.swing.JButton btnVer;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator3;
    private javax.swing.JComboBox<String> jcbCategoria;
    private javax.swing.JComboBox<String> jcbEstadoStock;
    private javax.swing.JComboBox jcbProveedor;
    private javax.swing.JPanel jpHeader;
    private javax.swing.JPanel jpListaProductos;
    private javax.swing.JPanel jpTotales;
    private javax.swing.JLabel lbBuscar;
    private javax.swing.JLabel lbBuscarText;
    private javax.swing.JLabel lbCantidadProductosSinStock;
    private javax.swing.JLabel lbCantidadProductosStockMinimo;
    private javax.swing.JLabel lbCategoria;
    private javax.swing.JLabel lbEstadoStock;
    private javax.swing.JLabel lbInformeDeStockDePRoductos;
    private javax.swing.JLabel lbListaDeProductosStock;
    private javax.swing.JLabel lbProveedor;
    private javax.swing.JLabel lbTotalProductosListado;
    private javax.swing.JLabel lbTotalUnidadesEnStock;
    private javax.swing.JLabel lbValorTotalInventario;
    private javax.swing.JScrollPane scroll1;
    private javax.swing.JTable tableStockProducto;
    private javax.swing.JTextField txtBuscar;
    private javax.swing.JTextField txtCantidadProductosSinStock;
    private javax.swing.JTextField txtCantidadProductosStockMinimo;
    private javax.swing.JTextField txtTotalProductosListado;
    private javax.swing.JTextField txtTotalUnidadesEnStock;
    private javax.swing.JTextField txtValorTotalInventario;
    // End of variables declaration//GEN-END:variables
}
