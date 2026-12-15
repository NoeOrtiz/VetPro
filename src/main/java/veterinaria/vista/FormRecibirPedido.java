package veterinaria.vista;

import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.controlador.CompraOrdenControlador;
import veterinaria.controlador.CompraRecepcionControlador;
import veterinaria.entidad.*;
import veterinaria.util.PermisoUI;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.SesionUsuario;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.application.Application;
import veterinaria.vista.componentes.AnularRecepcionDialog;
import veterinaria.vista.table.TableGradientCell;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.ReporteEjecutor;

public class FormRecibirPedido extends JPanel implements veterinaria.util.ui.ConfiguracionEditable {
    @Override public boolean confirmarSalidaBorrador(){return !(ordenSeleccionada!=null&&(hayCantidad()||!remitoBorrador.isBlank()||!facturaBorrador.isBlank()))||veterinaria.util.ui.ConfiguracionEditable.confirmar(this);}

    private final CompraOrdenControlador ordenCtrl = new CompraOrdenControlador();
    private final CompraRecepcionControlador recepCtrl = new CompraRecepcionControlador();
    private final NumberFormat moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-AR"));
    private final SimpleDateFormat fecha = new SimpleDateFormat("dd/MM/yyyy");
    private final SimpleDateFormat fechaHora = new SimpleDateFormat("dd/MM/yyyy HH:mm");
    private final CardLayout tarjetas = new CardLayout();
    private final JPanel vistas = new JPanel(tarjetas);
    private final JComboBox<String> filtroEstado = new JComboBox<>(new String[]{"Para recibir", "Recepción parcial", "Cerradas", "Todas"});
    private final JButton recibir = new JButton("Recibir pedido");
    private final JButton historial = new JButton("Historial");
    private final JButton todo = new JButton("Cargar todo lo pendiente");
    private final JButton cargarCantidad = new JButton("Cargar cantidad");
    private final JButton usarCosto = new JButton("Usar costo de la orden");
    private final JButton registrarFactura = new JButton("Registrar factura");
    private final JLabel resumen = new JLabel();
    private final JLabel datosOrden = new JLabel();
    private final JLabel datosHistorial = new JLabel();
    private DefaultTableModel modelOrdenes, modelPendientes, modelRecepciones;
    private PaginacionTablas paginasOrdenes, paginasPendientes, paginasHistorial;
    private CompraOrden ordenSeleccionada;
    private boolean permisoGuardar, permisoAnular, permisoImprimir;
    private boolean cargando;
    private String remitoBorrador = "", facturaBorrador = "";

    public FormRecibirPedido() {
        initComponents();
        configurarTablas();
        configurarPresentacion();
        PermisoUI.aplicar(this);
        permisoGuardar = btnRegistrarRecepcion.isEnabled();
        permisoAnular = btnAnular.isVisible();
        var sesion = Application.getSesionUsuario();
        permisoImprimir = sesion == null || sesion.getUsuario() == null || sesion.puede("FormRecibirPedido.IMPRIMIR");
        initListeners();
        cargarOrdenes();
        SwingUtilities.invokeLater(txtBusqueda::requestFocusInWindow);
    }

    private static DefaultTableModel lectura(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override public boolean isCellEditable(int f, int c) { return false; }
        };
    }

    private void configurarTablas() {
        modelOrdenes = new DefaultTableModel(new String[]{"Seleccionar", "N.º de orden", "Fecha", "Proveedor", "CUIT", "Estado", "ID"}, 0) {
            @Override public Class<?> getColumnClass(int c) { return c == 0 ? Boolean.class : c == 6 ? Integer.class : String.class; }
            @Override public boolean isCellEditable(int f, int c) { return c == 0; }
        };
        modelPendientes = lectura("ID", "Código", "Producto", "Unidad", "Pedido", "Recibido", "Pendiente", "A recibir", "Costo orden", "Costo entrega");
        modelRecepciones = lectura("ID", "Fecha", "Remito", "Factura", "Estado", "Facturación");
        tableOrdenesConfirmadas.setModel(modelOrdenes);
        tablePendientePorProducto.setModel(modelPendientes);
        tableHistorialDeRecepciones.setModel(modelRecepciones);
        prepararTabla(tableOrdenesConfirmadas, new int[]{90, 110, 100, 330, 140, 150, 0}, false);
        tableOrdenesConfirmadas.removeColumn(tableOrdenesConfirmadas.getColumnModel().getColumn(6));
        var seleccion = tableOrdenesConfirmadas.getColumnModel().getColumn(0);
        seleccion.setMinWidth(85);
        seleccion.setMaxWidth(105);
        seleccion.setCellRenderer(new veterinaria.vista.table.TableGradientCheckBoxRenderer());
        for (int i = 1; i < tableOrdenesConfirmadas.getColumnCount(); i++)
            tableOrdenesConfirmadas.getColumnModel().getColumn(i).setCellRenderer(new TableGradientCell(0));
        new veterinaria.util.ManejoTablas().asegurarSeleccionUnica(tableOrdenesConfirmadas);
        tableOrdenesConfirmadas.putClientProperty("vetpro.seleccion.rapida", Boolean.TRUE);
        if (tableOrdenesConfirmadas instanceof veterinaria.vista.table.AutoTable auto)
            auto.setIgnorarActualizacionesCheckbox(true);
        prepararTabla(tablePendientePorProducto, new int[]{0, 72, 215, 95, 75, 82, 88, 100, 112, 120}, true);
        for (int i = 0; i < tablePendientePorProducto.getColumnCount(); i++) {
            var columna = tablePendientePorProducto.getColumnModel().getColumn(i);
            var header = tablePendientePorProducto.getTableHeader();
            int minimo = header.getFontMetrics(header.getFont().deriveFont(Font.BOLD))
                    .stringWidth(String.valueOf(columna.getHeaderValue())) + 18;
            columna.setMinWidth(minimo);
            columna.setPreferredWidth(Math.max(columna.getPreferredWidth(), minimo));
        }
        prepararTabla(tableHistorialDeRecepciones, new int[]{0, 155, 145, 160, 125, 140}, true);
        tablePendientePorProducto.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
    }

    private void prepararTabla(JTable tabla, int[] anchos, boolean ocultarId) {
        if (tabla instanceof veterinaria.vista.table.AutoTable auto) {
            auto.setAjustarAnchoAutomaticamente(false);
            auto.setAjustarAlturaAutomaticamente(false);
        }
        tabla.setMinimumSize(null);
        tabla.setPreferredSize(null);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowSelectionAllowed(true);
        tabla.setColumnSelectionAllowed(false);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        EstiloHibrido.tablaClientes(tabla, -1);
        for (int i = 0; i < anchos.length; i++) {
            var col = tabla.getColumnModel().getColumn(i);
            col.setCellRenderer(new TableGradientCell(-1) {
                @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean foco, int f, int c) {
                    Object valor = v instanceof BigDecimal n ? moneda.format(n) : v;
                    return super.getTableCellRendererComponent(t, valor, s, foco, f, c);
                }
            });
            col.setPreferredWidth(anchos[i]);
            col.setMinWidth(0);
        }
        if (ocultarId) tabla.removeColumn(tabla.getColumnModel().getColumn(0));
    }

    private JPanel pantalla(String titulo) {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        JLabel l = new JLabel(titulo);
        EstiloHibrido.tituloPrincipal(l);
        p.add(l, BorderLayout.NORTH);
        return p;
    }

    private JPanel tablaConPaginas(JScrollPane scroll, PaginacionTablas paginas) {
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        scroll.setPreferredSize(new Dimension(0, 180));
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.add(EstiloHibrido.tablaRedondeada(scroll), BorderLayout.CENTER);
        p.add(paginas.getControles(), BorderLayout.SOUTH);
        paginas.activarTamanoAdaptable();
        return p;
    }

    private void configurarPresentacion() {
        removeAll();
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        EstiloHibrido.botonesPrimarios(btnBuscar, recibir, btnRegistrarRecepcion, cargarCantidad);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", cargarCantidad);
        EstiloHibrido.alturaAcciones(cargarCantidad);
        cargarCantidad.setEnabled(false);
        EstiloHibrido.iconosBoton("buscar_primario.svg", btnBuscar);
        EstiloHibrido.iconosBoton("revisar_aprobacion.svg", btnRegistrarRecepcion);
        EstiloHibrido.estilizarAccionOperacion(historial, "movimientos_stock.svg");
        EstiloHibrido.estilizarAccionOperacion(todo, "revisar_aprobacion.svg");
        EstiloHibrido.estilizarAccionOperacion(usarCosto, "guardar_disquete.svg");
        EstiloHibrido.estilizarAccionOperacion(btnVer, "ver_recibo.svg");
        EstiloHibrido.botonesPeligro(btnAnular);
        btnAnular.setText("Anular recepción");
        btnVer.setText("Ver comprobante");
        btnRegistrarRecepcion.setText("Revisar recepción");
        EstiloHibrido.alturaAcciones(btnBuscar, recibir, historial, todo, usarCosto, btnVer, btnAnular, btnRegistrarRecepcion);

        JPanel lista = pantalla("Recepción de pedidos");
        JPanel contenido = new JPanel(new BorderLayout(0, 8));
        JPanel filtros = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill][][150,fill][]"));
        txtBusqueda.putClientProperty("JTextField.placeholderText", "Número de orden, proveedor o CUIT");
        filtros.add(new JLabel("Buscar orden:"));
        filtros.add(txtBusqueda, "h 34!");
        filtros.add(new JLabel("Estado:"));
        filtros.add(filtroEstado, "h 34!");
        filtros.add(btnBuscar);
        contenido.add(filtros, BorderLayout.NORTH);
        paginasOrdenes = new PaginacionTablas(tableOrdenesConfirmadas, txtBusqueda, 15, 1, 3, 4);
        paginasOrdenes.preservarRenderizadoresPersonalizados();
        paginasOrdenes.activarBusquedaPorPrefijo();
        txtBusqueda.setLayout(new BorderLayout());
        txtBusqueda.add(paginasOrdenes.getBotonLimpiar(), BorderLayout.EAST);
        var altoProv = EstiloHibrido.envolverColumnaAjustada(tableOrdenesConfirmadas, 3, txtBusqueda);
        EstiloHibrido.envolverColumnaAjustada(tableOrdenesConfirmadas, 1, txtBusqueda);
        EstiloHibrido.envolverColumnaAjustada(tableOrdenesConfirmadas, 4, txtBusqueda);
        paginasOrdenes.activarFilasMultilinea(altoProv);
        tableOrdenesConfirmadas.getColumnModel().getColumn(5).setCellRenderer(new TableGradientCell(0) {
            private String estado;
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int col) {
                super.getTableCellRendererComponent(t, "", s, f, r, col);
                estado = Objects.toString(v, ""); return this;
            }
            @Override protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                if (estado == null || estado.isBlank()) return;
                Graphics2D g = (Graphics2D) g0.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    Color fondo = FormOrdenesCompra.colorEstado(estado, true);
                    Color texto = FormOrdenesCompra.colorEstado(estado, false);
                    g.setFont(getFont()); FontMetrics fm = g.getFontMetrics(); int w = fm.stringWidth(estado) + 16, h = fm.getHeight() + 6;
                    int x = (getWidth() - w)/2, y = (getHeight() - h)/2;
                    g.setColor(fondo); g.fillRoundRect(x,y,w,h,h,h); g.setColor(texto); g.drawString(estado,x+8,y+3+fm.getAscent());
                } finally { g.dispose(); }
            }
        });
        contenido.add(tablaConPaginas(jspOrdenesConfirmadas, paginasOrdenes), BorderLayout.CENTER);
        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(historial); acciones.add(recibir);
        contenido.add(acciones, BorderLayout.SOUTH);
        lista.add(contenido, BorderLayout.CENTER);
        vistas.add(lista, "lista");

        JPanel editor = pantalla("Registrar recepción");
        JPanel ed = new JPanel(new BorderLayout(0, 8));
        JPanel cab = new JPanel(new MigLayout("insets 10, fillx, wrap 1", "[grow,fill]"));
        cab.putClientProperty("FlatLaf.styleClass", "tarjeta");
        datosOrden.setFont(datosOrden.getFont().deriveFont(Font.BOLD));
        cab.add(datosOrden);
        cab.add(new JLabel("Seleccioná un producto y presioná Cargar cantidad. Si llegó todo, usá Cargar todo lo pendiente."));
        ed.add(cab, BorderLayout.NORTH);
        paginasPendientes = new PaginacionTablas(tablePendientePorProducto, new JTextField(), 12, 1, 2);
        paginasPendientes.preservarRenderizadoresPersonalizados();
        ed.add(tablaConPaginas(jspPendientePorProducto, paginasPendientes), BorderLayout.CENTER);
        JPanel pie = new JPanel(new BorderLayout(0, 5));
        pie.add(resumen, BorderLayout.NORTH);
        JButton cancelar = new JButton("Cancelar");
        EstiloHibrido.estilizarAccionOperacion(cancelar, "cancelar_usuario.svg");
        cancelar.addActionListener(e -> {
            if (hayCantidad() && JOptionPane.showConfirmDialog(this, "¿Descartar la recepción sin confirmar?", "Cancelar", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            volverListado();
        });
        JPanel op = EstiloHibrido.filaAcciones();
        op.add(cargarCantidad); op.add(todo); op.add(usarCosto); op.add(cancelar); op.add(btnRegistrarRecepcion);
        pie.add(op, BorderLayout.SOUTH);
        ed.add(pie, BorderLayout.SOUTH);
        editor.add(ed, BorderLayout.CENTER);
        vistas.add(editor, "recibir");

        JPanel his = pantalla("Historial de recepciones");
        JPanel hc = new JPanel(new BorderLayout(0, 8));
        hc.add(datosHistorial, BorderLayout.NORTH);
        paginasHistorial = new PaginacionTablas(tableHistorialDeRecepciones, new JTextField(), 15, 1, 2, 3, 4, 5);
        paginasHistorial.preservarRenderizadoresPersonalizados();
        hc.add(tablaConPaginas(jspHistorialDeRecepciones, paginasHistorial), BorderLayout.CENTER);
        JButton volver = new JButton("Volver");
        EstiloHibrido.estilizarAccionOperacion(volver, "cancelar_usuario.svg");
        volver.addActionListener(e -> volverListado());
        JPanel ah = EstiloHibrido.filaAcciones();
        EstiloHibrido.botonesPrimarios(registrarFactura);
        EstiloHibrido.iconosBoton("guardar_disquete.svg",registrarFactura);
        EstiloHibrido.alturaAcciones(registrarFactura);
        ah.add(btnAnular); ah.add(btnVer); ah.add(registrarFactura); ah.add(volver);
        hc.add(ah, BorderLayout.SOUTH);
        his.add(hc, BorderLayout.CENTER);
        vistas.add(his, "historial");
        add(vistas, BorderLayout.CENTER);
    }

    private void initListeners() {
        btnBuscar.addActionListener(e -> paginasOrdenes.actualizar());
        filtroEstado.addActionListener(e -> cargarOrdenes());
        veterinaria.util.GestorTablas.instalarSeleccion(tableOrdenesConfirmadas, this::actualizarAcciones);
        tableOrdenesConfirmadas.getRowSorter().addRowSorterListener(e -> SwingUtilities.invokeLater(this::actualizarAcciones));
        tableOrdenesConfirmadas.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int col = tableOrdenesConfirmadas.columnAtPoint(e.getPoint());
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && col > 0 && tableOrdenesConfirmadas.rowAtPoint(e.getPoint()) >= 0) {
                    if (recibir.isEnabled()) recibir.doClick(); else if (historial.isEnabled()) historial.doClick();
                }
            }
        });
        recibir.addActionListener(e -> abrirRecepcion());
        cargarCantidad.addActionListener(e -> cargarCantidadProducto());
        tablePendientePorProducto.getSelectionModel().addListSelectionListener(e -> actualizarAccionCantidad());
        tablePendientePorProducto.getRowSorter().addRowSorterListener(e -> SwingUtilities.invokeLater(this::actualizarAccionCantidad));
        tablePendientePorProducto.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)
                        && tablePendientePorProducto.rowAtPoint(e.getPoint()) >= 0 && cargarCantidad.isEnabled()) cargarCantidad.doClick();
            }
        });
        historial.addActionListener(e -> abrirHistorial());
        todo.addActionListener(e -> {
            if (!terminarEdicion()) return;
            for (int i = 0; i < modelPendientes.getRowCount(); i++) modelPendientes.setValueAt(modelPendientes.getValueAt(i, 6), i, 7);
        });
        usarCosto.addActionListener(e -> {
            if (!terminarEdicion()) return;
            for (int i = 0; i < modelPendientes.getRowCount(); i++)
                if (entero(modelPendientes.getValueAt(i, 7)) > 0) modelPendientes.setValueAt(modelPendientes.getValueAt(i, 8), i, 9);
        });
        modelPendientes.addTableModelListener(e -> actualizarResumen());
        btnRegistrarRecepcion.addActionListener(e -> revisarRecepcion());
        tableHistorialDeRecepciones.getSelectionModel().addListSelectionListener(e -> actualizarHistorial());
        btnVer.addActionListener(e -> { CompraRecepcion r = recepcionElegida(); if (r != null) mostrarComprobante(r); });
        btnAnular.addActionListener(e -> anularRecepcion());
        registrarFactura.addActionListener(e -> abrirFacturaRecepcion());
    }

    private void cargarOrdenes() {
        cargando = true;
        try {
            modelOrdenes.setRowCount(0);
            for (CompraOrden o : ordenCtrl.listarOrdenes(null)) {
                CompraOrdenEstado s = o.getEstado();
                if (s == null) continue;
                boolean cerrada = s == CompraOrdenEstado.CERRADA || s == CompraOrdenEstado.CERRADA_PARCIAL;
                int f = filtroEstado.getSelectedIndex();
                if (f == 0 && !s.admiteRecepcion() || f == 1 && s != CompraOrdenEstado.REC_PARCIAL
                        || f == 2 && !cerrada || f == 3 && !s.admiteRecepcion() && !cerrada && s != CompraOrdenEstado.ANULADA) continue;
                modelOrdenes.addRow(new Object[]{Boolean.FALSE, o.getNumeroOrden(),
                    o.getFechaPedido() == null ? "" : fecha.format(o.getFechaPedido()), proveedor(o),
                    o.getProveedor() == null ? "" : o.getProveedor().getCuit(), s.etiqueta(), o.getIdCompraOrden()});
            }
        } finally { cargando = false; }
        paginasOrdenes.actualizar();
        actualizarAcciones();
    }

    private int filaElegida() {
        return new veterinaria.util.ManejoTablas().comprobarElementoSeleccionado(tableOrdenesConfirmadas);
    }
    private Integer idElegido() {
        int fila = filaElegida();
        return fila < 0 ? null : (Integer) modelOrdenes.getValueAt(tableOrdenesConfirmadas.convertRowIndexToModel(fila), 6);
    }
    private void actualizarAcciones() {
        int fila = filaElegida();
        String s = fila < 0 ? "" : Objects.toString(modelOrdenes.getValueAt(tableOrdenesConfirmadas.convertRowIndexToModel(fila), 5), "");
        recibir.setEnabled(!cargando && permisoGuardar && (s.equals("Enviada") || s.equals("Recepción parcial")));
        historial.setEnabled(!cargando && fila >= 0);
    }
    private String proveedor(CompraOrden o) { return o.getProveedor() == null ? "" : safe(o.getProveedor().getRazonSocial()); }
    private String descripcionOrden(CompraOrden o) { return o.getNumeroOrden() + "  |  " + proveedor(o) + "  |  " + o.getEstado().etiqueta(); }

    private void abrirRecepcion() {
        Integer id = idElegido();
        if (!permisoGuardar || id == null) return;
        CompraOrden o = ordenCtrl.buscarPorId(id);
        if (o == null || o.getEstado() == null || !o.getEstado().admiteRecepcion()) {
            JOptionPane.showMessageDialog(this, "La orden ya no está disponible para recibir."); cargarOrdenes(); return;
        }
        ordenSeleccionada = o;
        remitoBorrador = ""; facturaBorrador = "";
        modelPendientes.setRowCount(0);
        Map<Integer, Integer> recibidas = recepCtrl.sumarRecibidoPorOrden(id);
        for (CompraOrdenItem it : o.getItems()) {
            Producto p = it.getProducto();
            if (p == null) continue;
            int pedido = Objects.requireNonNullElse(it.getCantidad(), 0);
            int recibido = recibidas.getOrDefault(p.getIdProducto(), 0);
            modelPendientes.addRow(new Object[]{p.getIdProducto(), p.getCodigo(), p.getNombre(), p.getUmedida(),
                pedido, recibido, Math.max(0, pedido - recibido), 0, it.getCostoUnitario(), null});
        }
        datosOrden.setText(descripcionOrden(o));
        paginasPendientes.actualizar();
        actualizarResumen();
        tarjetas.show(vistas, "recibir");
    }

    private int filaProductoElegido() {
        int vista = tablePendientePorProducto.getSelectedRow();
        return vista < 0 || vista >= tablePendientePorProducto.getRowCount() ? -1
                : tablePendientePorProducto.convertRowIndexToModel(vista);
    }

    private void actualizarAccionCantidad() {
        int fila = filaProductoElegido();
        cargarCantidad.setEnabled(permisoGuardar && fila >= 0
                && fila < modelPendientes.getRowCount() && entero(modelPendientes.getValueAt(fila, 6)) > 0);
    }

    private void cargarCantidadProducto() {
        int fila = filaProductoElegido();
        if (!permisoGuardar || fila < 0 || fila >= modelPendientes.getRowCount()) return;
        int maximo = entero(modelPendientes.getValueAt(fila, 6));
        if (maximo <= 0) return;
        int actual = Math.max(0, Math.min(maximo, entero(modelPendientes.getValueAt(fila, 7))));
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(this), "Cargar cantidad recibida", Dialog.ModalityType.APPLICATION_MODAL);
        JPanel panel = new JPanel(new MigLayout("insets 16, fillx, wrap 1, gapy 10", "[grow,fill]"));
        JLabel producto = new JLabel(Objects.toString(modelPendientes.getValueAt(fila, 2), ""));
        EstiloHibrido.tituloPrincipal(producto);
        panel.add(producto);
        panel.add(new JLabel("Pedido: " + modelPendientes.getValueAt(fila, 4)
                + "  |  Recibido anteriormente: " + modelPendientes.getValueAt(fila, 5)));
        JLabel pendiente = new JLabel("Pendiente de recibir: " + maximo + " " + Objects.toString(modelPendientes.getValueAt(fila, 3), ""));
        pendiente.setFont(pendiente.getFont().deriveFont(Font.BOLD));
        panel.add(pendiente);
        panel.add(new JLabel("Cantidad recibida en esta entrega"));
        JSpinner cantidad = new JSpinner(new SpinnerNumberModel(actual, 0, maximo, 1));
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(cantidad, "0");
        cantidad.setEditor(editor);
        JButton completo = new JButton("Recibir todo");
        EstiloHibrido.botonesSecundarios(completo);
        EstiloHibrido.alturaAcciones(completo);
        completo.addActionListener(e -> cantidad.setValue(maximo));
        JPanel control = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][]"));
        control.add(cantidad, "h 34!"); control.add(completo, "h 34!");
        panel.add(control);
        BigDecimal costoOrden = costo(modelPendientes.getValueAt(fila, 8));
        panel.add(new JLabel("Costo unitario de la orden: " + (costoOrden == null ? "No registrado" : moneda.format(costoOrden))));
        panel.add(new JLabel("Costo unitario real de la entrega (opcional)"));
        BigDecimal costoPrevio = costo(modelPendientes.getValueAt(fila, 9));
        JTextField costoEntrega = new JTextField(costoPrevio == null ? "" : moneda.format(costoPrevio));
        costoEntrega.putClientProperty("JTextField.placeholderText", "Sin informar");
        JButton copiar = new JButton("Usar costo de la orden");
        EstiloHibrido.botonesSecundarios(copiar);
        EstiloHibrido.alturaAcciones(copiar);
        copiar.setEnabled(costoOrden != null);
        copiar.addActionListener(e -> costoEntrega.setText(moneda.format(costoOrden)));
        JPanel costos = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][]"));
        costos.add(costoEntrega, "h 34!"); costos.add(copiar, "h 34!");
        panel.add(costos);
        panel.add(new JLabel("El costo informado no modifica el precio de la ficha."));
        JLabel restante = new JLabel("Quedarán pendientes: " + (maximo - actual));
        cantidad.addChangeListener(e -> restante.setText("Quedarán pendientes: " + (maximo - (Integer) cantidad.getValue())));
        panel.add(restante);
        JButton cancelar = new JButton("Cancelar"), aplicar = new JButton("Aplicar");
        EstiloHibrido.estilizarAccionOperacion(cancelar, "cancelar_usuario.svg");
        EstiloHibrido.botonesPrimarios(aplicar);
        EstiloHibrido.iconosBoton("guardar_disquete.svg", aplicar);
        JPanel acciones = EstiloHibrido.filaAcciones(); acciones.add(cancelar); acciones.add(aplicar);
        panel.add(acciones);
        cancelar.addActionListener(e -> dialogo.dispose());
        aplicar.addActionListener(e -> {
            try {
                cantidad.commitEdit();
                int n = (Integer) cantidad.getValue();
                BigDecimal importe = costo(costoEntrega.getText());
                if (n < 0 || n > maximo || importe != null && (importe.signum() < 0 || importe.scale() > 2 || importe.precision() - importe.scale() > 10))
                    throw new IllegalArgumentException();
                modelPendientes.setValueAt(n, fila, 7);
                modelPendientes.setValueAt(n == 0 ? null : importe, fila, 9);
                dialogo.dispose();
            } catch (java.text.ParseException | RuntimeException ex) {
                JOptionPane.showMessageDialog(dialogo, "Ingresá una cantidad entre 0 y " + maximo + " y un costo válido.", "Validación", JOptionPane.WARNING_MESSAGE);
            }
        });
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialogo.setContentPane(panel);
        dialogo.getRootPane().setDefaultButton(aplicar);
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialogo.pack();
        dialogo.setSize(Math.max(540, dialogo.getWidth()), dialogo.getHeight());
        EstiloHibrido.centrarDialogo(dialogo);
        SwingUtilities.invokeLater(() -> { editor.getTextField().requestFocusInWindow(); editor.getTextField().selectAll(); });
        dialogo.setVisible(true);
    }

    private boolean terminarEdicion() {
        return !tablePendientePorProducto.isEditing() || tablePendientePorProducto.getCellEditor().stopCellEditing();
    }
    private boolean hayCantidad() {
        for (int i = 0; i < modelPendientes.getRowCount(); i++) if (entero(modelPendientes.getValueAt(i, 7)) > 0) return true;
        return false;
    }
    private int entero(Object v) {
        try { return Integer.parseInt(Objects.toString(v, "").trim()); } catch (RuntimeException ex) { return -1; }
    }
    private BigDecimal costo(Object v) {
        if (v == null || v.toString().isBlank()) return null;
        if (v instanceof BigDecimal b) return b;
        String s = v.toString().replace("$", "").replaceAll("[\\s\\u00a0\\u202f]", "");
        if (s.contains(",")) s = s.replace(".", "").replace(",", ".");
        return new BigDecimal(s);
    }
    private void actualizarResumen() {
        int recibirAhora = 0, pendiente = 0;
        boolean valido = true;
        for (int i = 0; i < modelPendientes.getRowCount(); i++) {
            int p = entero(modelPendientes.getValueAt(i, 6)), n = entero(modelPendientes.getValueAt(i, 7));
            if (n < 0 || n > p) valido = false;
            recibirAhora += Math.max(0, n); pendiente += Math.max(0, p - n);
            try { BigDecimal c = costo(modelPendientes.getValueAt(i, 9)); if (c != null && (c.signum() < 0 || c.scale() > 2 || c.precision() - c.scale() > 10)) valido = false; }
            catch (RuntimeException ex) { valido = false; }
        }
        resumen.setText(valido ? recibirAhora + " unidades a recibir  |  " + pendiente + " quedarán pendientes" : "Revisá las cantidades y los costos ingresados.");
        btnRegistrarRecepcion.setEnabled(permisoGuardar && valido && recibirAhora > 0);
        todo.setEnabled(permisoGuardar && modelPendientes.getRowCount() > 0);
        usarCosto.setEnabled(permisoGuardar && recibirAhora > 0);
        actualizarAccionCantidad();
    }

    private void revisarRecepcion() {
        if (!permisoGuardar || ordenSeleccionada == null || !terminarEdicion()) return;
        actualizarResumen();
        if (!btnRegistrarRecepcion.isEnabled()) return;
        CompraRecepcion rec = new CompraRecepcion();
        rec.setOrden(ordenSeleccionada);
        DefaultTableModel m = lectura("Producto", "A recibir", "Pendiente", "Costo entrega", "Subtotal");
        BigDecimal total = BigDecimal.ZERO;
        int unidades = 0, faltantes = 0, sinCosto = 0;
        for (int i = 0; i < modelPendientes.getRowCount(); i++) {
            int n = entero(modelPendientes.getValueAt(i, 7)), p = entero(modelPendientes.getValueAt(i, 6));
            faltantes += p - n;
            if (n == 0) continue;
            BigDecimal c = costo(modelPendientes.getValueAt(i, 9));
            CompraRecepcionItem item = new CompraRecepcionItem();
            Producto prod = new Producto();
            prod.setIdProducto((Integer) modelPendientes.getValueAt(i, 0));
            item.setProducto(prod); item.setCantidadRecibida(n); item.setPrecioCostoUnitario(c);
            rec.getItems().add(item);
            unidades += n;
            BigDecimal sub = c == null ? null : c.multiply(BigDecimal.valueOf(n));
            if (sub == null) sinCosto++; else total = total.add(sub);
            m.addRow(new Object[]{modelPendientes.getValueAt(i, 2), n, p - n, c == null ? "Sin informar" : c, sub == null ? "Sin informar" : sub});
        }
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "Revisar recepción", Dialog.ModalityType.APPLICATION_MODAL);
        JPanel panel = new JPanel(new MigLayout("insets 16, fill, wrap 1, gapy 10", "[grow,fill]", "[][][grow,fill][][]"));
        panel.add(new JLabel(descripcionOrden(ordenSeleccionada)));
        JTextField remito = new JTextField(remitoBorrador), factura = new JTextField(facturaBorrador);
        JPanel docs = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill][][grow,fill]"));
        docs.add(new JLabel("N.º de remito:")); docs.add(remito, "h 34!");
        docs.add(new JLabel("N.º de factura:")); docs.add(factura, "h 34!");
        panel.add(docs, "growx");
        JTable t = new JTable(m);
        prepararTabla(t, new int[]{260, 90, 100, 130, 130}, false);
        JScrollPane sc = new JScrollPane(t);
        PaginacionTablas pags = new PaginacionTablas(t, new JTextField(), 8, 0);
        pags.preservarRenderizadoresPersonalizados();
        panel.add(tablaConPaginas(sc, pags), "grow, hmin 110, wmin 650");
        JPanel info = new JPanel(new MigLayout("insets 0, wrap 1", "[grow,fill]"));
        info.add(new JLabel(unidades + " unidades a ingresar  |  " + (faltantes == 0 ? "Recepción completa" : faltantes + " unidades quedarán pendientes")));
        info.add(new JLabel("Total de costos informados: " + moneda.format(total) + "  |  Productos sin costo: " + sinCosto));
        info.add(new JLabel("Al confirmar se actualizará el stock. No se modifica el precio de ficha."));
        info.add(new JLabel("El número de factura es una referencia; no genera deuda ni registra pagos."));
        panel.add(info);
        JButton volver = new JButton("Volver a la carga"), confirmar = new JButton("Confirmar ingreso");
        EstiloHibrido.estilizarAccionOperacion(volver, "cancelar_usuario.svg");
        EstiloHibrido.botonesPrimarios(confirmar);
        JPanel acciones = EstiloHibrido.filaAcciones(); acciones.add(volver); acciones.add(confirmar); panel.add(acciones);
        volver.addActionListener(e -> d.dispose());
        d.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) { remitoBorrador = remito.getText(); facturaBorrador = factura.getText(); }
        });
        confirmar.addActionListener(e -> {
            if (remito.getText().trim().length() > 64 || factura.getText().trim().length() > 64) {
                JOptionPane.showMessageDialog(d, "Remito y factura admiten hasta 64 caracteres."); return;
            }
            Usuario usuario = usuarioSesion();
            if (usuario == null || !permisoGuardar) return;
            rec.setFecha(new Date()); rec.setNumeroRemito(remito.getText().trim()); rec.setNumeroFactura(factura.getText().trim());
            confirmar.setEnabled(false);
            if (!recepCtrl.crear(rec, usuario)) {
                confirmar.setEnabled(true);
                JOptionPane.showMessageDialog(d, "No se pudo registrar. Verificá que las cantidades pendientes no hayan cambiado.", "Recepción", JOptionPane.ERROR_MESSAGE);
                return;
            }
            d.dispose();
            ordenSeleccionada = ordenCtrl.buscarPorId(rec.getOrden().getIdCompraOrden());
            cargarHistorial();
            JOptionPane.showMessageDialog(this, "Recepción registrada correctamente.\nEl stock fue actualizado.\nSi recibiste la factura, registrala en Proveedores > Facturas de proveedores.");
        });
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        d.setContentPane(panel); d.pack();
        Rectangle area = EstiloHibrido.areaUtilDialogo(d);
        d.setSize(Math.min(Math.max(790, d.getWidth()), area.width - 32), Math.min(Math.max(420, d.getHeight()), area.height - 40));
        EstiloHibrido.centrarDialogo(d);
        SwingUtilities.invokeLater(remito::requestFocusInWindow);
        d.setVisible(true);
    }

    private void abrirHistorial() {
        Integer id = idElegido(); if (id == null) return;
        ordenSeleccionada = ordenCtrl.buscarPorId(id);
        if (ordenSeleccionada != null) cargarHistorial();
    }
    private void cargarHistorial() {
        if (ordenSeleccionada == null) { volverListado(); return; }
        datosHistorial.setText(descripcionOrden(ordenSeleccionada));
        modelRecepciones.setRowCount(0);
        java.util.Map<Long,String> facturas=null;
        try{facturas=new veterinaria.persistencia.CompraProveedorDAO().facturasPorOrden(ordenSeleccionada.getIdCompraOrden());}
        catch(RuntimeException ex){JOptionPane.showMessageDialog(this,"No se pudo consultar la vinculación de facturas: "+ex.getMessage(),"Recepciones",JOptionPane.WARNING_MESSAGE);}
        for (CompraRecepcion r : recepCtrl.buscarPorOrden(ordenSeleccionada.getIdCompraOrden())) {
            String vinculada=facturas==null?null:facturas.get(r.getIdCompraRecepcion());
            boolean anulada=r.getEstado()==CompraRecepcionEstado.ANULADA;
            modelRecepciones.addRow(new Object[]{r.getIdCompraRecepcion(), r.getFecha() == null ? "" : fechaHora.format(r.getFecha()),
                r.getNumeroRemito(), vinculada==null?r.getNumeroFactura():vinculada, anulada?"Anulada":"Confirmada",
                anulada?"—":facturas==null?"No verificada":vinculada==null?"Pendiente":"Facturada"});
        }
        paginasHistorial.actualizar();
        actualizarHistorial();
        tarjetas.show(vistas, "historial");
    }
    private Long idRecepcion() {
        int f = tableHistorialDeRecepciones.getSelectedRow();
        return f < 0 ? null : (Long) modelRecepciones.getValueAt(tableHistorialDeRecepciones.convertRowIndexToModel(f), 0);
    }
    private CompraRecepcion recepcionElegida() { Long id = idRecepcion(); return id == null ? null : recepCtrl.buscarPorId(id); }
    private boolean permisoFacturar(){
        var sesion=Application.getSesionUsuario();
        return sesion!=null&&sesion.getUsuario()!=null&&sesion.puede("FormProveedores")
            &&sesion.puede("FormCajaRegistradora")&&sesion.puede("FormCajaRegistradora.GUARDAR");
    }
    private void abrirFacturaRecepcion(){
        if(!permisoFacturar())return;
        CompraRecepcion r=recepcionElegida();
        if(r==null||r.getEstado()!=CompraRecepcionEstado.CONFIRMADA)return;
        try{
            var dao=new veterinaria.persistencia.CompraProveedorDAO();
            if(dao.recepcionFacturada(r.getIdCompraRecepcion())){
                JOptionPane.showMessageDialog(this,"Esta recepción ya está vinculada a una factura activa.");return;
            }
            Long existente=dao.facturaActivaPorNumero(r.getOrden().getProveedor().getIdProveedor(),r.getNumeroFactura());
            if(existente!=null){
                if(JOptionPane.showConfirmDialog(this,"La factura "+r.getNumeroFactura()+" ya está registrada. ¿Vincular esta entrega sin generar otra deuda ni modificar stock?",
                        "Vincular factura",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){
                    dao.vincularRecepcionExistente(existente,r.getIdCompraRecepcion());
                    cargarHistorial();
                    JOptionPane.showMessageDialog(this,"Recepción vinculada correctamente.");
                }
                return;
            }
            FormCajaRegistradora form=new FormCajaRegistradora(true);
            form.prepararFacturaDesdeRecepcion(r);
            Application.mostrarFormularioEnMenu(form,7,4);
        }catch(RuntimeException ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"Factura",JOptionPane.ERROR_MESSAGE);}
    }
    private void actualizarHistorial() {
        int f = tableHistorialDeRecepciones.getSelectedRow();
        btnVer.setEnabled(f >= 0);
        boolean pendiente=f>=0 && "Pendiente".equals(modelRecepciones.getValueAt(tableHistorialDeRecepciones.convertRowIndexToModel(f),5));
        registrarFactura.setEnabled(permisoFacturar() && pendiente);
        btnAnular.setEnabled(permisoAnular && pendiente);
    }
    private void anularRecepcion() {
        if (!permisoAnular) return;
        CompraRecepcion r = recepcionElegida(); if (r == null || r.getEstado() != CompraRecepcionEstado.CONFIRMADA) return;
        String motivo = AnularRecepcionDialog.pedirMotivo(SwingUtilities.getWindowAncestor(this),
                "Recepción " + r.getIdCompraRecepcion() + " | OC " + r.getOrden().getNumeroOrden(),
                "Usuario: " + safe(SesionUsuario.getInstancia().getNombreApellido()));
        if (motivo == null || motivo.isBlank()) return;
        if (JOptionPane.showConfirmDialog(this, "Se revertirá el ingreso de stock. ¿Confirmar anulación?", "Anular recepción", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        if (!recepCtrl.anular(r.getIdCompraRecepcion(), usuarioSesion(), motivo)) {
            JOptionPane.showMessageDialog(this, "No se pudo anular la recepción.", "Error", JOptionPane.ERROR_MESSAGE); return;
        }
        ordenSeleccionada = ordenCtrl.buscarPorId(r.getOrden().getIdCompraOrden());
        cargarHistorial();
    }
    private void mostrarComprobante(CompraRecepcion r) {
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "Comprobante de recepción", Dialog.ModalityType.APPLICATION_MODAL);
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBorder(BorderFactory.createEmptyBorder(16,16,16,16));
        JPanel datos = new JPanel(new MigLayout("insets 8, fillx, wrap 2", "[grow,fill][grow,fill]"));
        datos.putClientProperty("FlatLaf.styleClass", "tarjeta");
        datos.add(new JLabel("Recepción N.º " + r.getIdCompraRecepcion() + " | " + r.getEstado()), "span 2");
        datos.add(new JLabel("Orden: " + r.getOrden().getNumeroOrden()));
        datos.add(new JLabel("Fecha: " + fechaHora.format(r.getFecha())));
        datos.add(new JLabel("Proveedor: " + proveedor(r.getOrden())), "span 2");
        datos.add(new JLabel("Remito: " + safe(r.getNumeroRemito())));
        datos.add(new JLabel("Factura: " + safe(r.getNumeroFactura())));
        if (r.getEstado() == CompraRecepcionEstado.ANULADA) datos.add(new JLabel("Motivo: " + safe(r.getMotivoAnulacion())), "span 2");
        p.add(datos, BorderLayout.NORTH);
        DefaultTableModel m = lectura("Rubro", "Producto", "Cantidad", "Costo unitario");
        for (CompraRecepcionItem it : r.getItems()) {
            Producto pr = it.getProducto();
            m.addRow(new Object[]{pr.getRubro(), pr.getNombre(), it.getCantidadRecibida(), it.getPrecioCostoUnitario() == null ? "No registrado" : it.getPrecioCostoUnitario()});
        }
        JTable t = new JTable(m); prepararTabla(t, new int[]{160, 320, 100, 140}, false);
        JScrollPane sc = new JScrollPane(t);
        PaginacionTablas pags = new PaginacionTablas(t, new JTextField(), 10, 0, 1); pags.preservarRenderizadoresPersonalizados();
        p.add(tablaConPaginas(sc, pags), BorderLayout.CENTER);
        JButton pdf = new JButton("Imprimir comprobante"), cerrar = new JButton("Cerrar");
        EstiloHibrido.botonesPrimarios(pdf); EstiloHibrido.iconosBoton("imprimir_recibo.svg", pdf);
        EstiloHibrido.estilizarAccionOperacion(cerrar, "cancelar_usuario.svg");
        pdf.setEnabled(permisoImprimir);
        pdf.addActionListener(e -> ReporteEjecutor.ejecutarConAviso(d, ReporteTipo.COMPRA_RECEPCION,
                new ReporteRequest().put("recepcion", r).put("recibidoPor", recepCtrl.nombreReceptor(r.getIdCompraRecepcion()))));
        cerrar.addActionListener(e -> d.dispose());
        JPanel acciones = EstiloHibrido.filaAcciones(); acciones.add(cerrar); acciones.add(pdf); p.add(acciones, BorderLayout.SOUTH);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE); d.setContentPane(p);
        Rectangle area = EstiloHibrido.areaUtilDialogo(d);
        d.setSize(Math.min(900, area.width - 32), Math.min(490, area.height - 40));
        EstiloHibrido.centrarDialogo(d); d.setVisible(true);
    }
    private void volverListado() {
        ordenSeleccionada = null; cargarOrdenes(); tarjetas.show(vistas, "lista");
        SwingUtilities.invokeLater(txtBusqueda::requestFocusInWindow);
    }
    private Usuario usuarioSesion() { var s = Application.getSesionUsuario(); return s == null ? null : s.getUsuario(); }
    private String safe(String s) { return s == null ? "" : s; }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jpHeader = new javax.swing.JPanel();
        lbVisitas = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        lbUsuarioBusqueda = new javax.swing.JLabel();
        lbBuscar = new javax.swing.JLabel();
        txtBusqueda = new javax.swing.JTextField();
        btnBuscar = new javax.swing.JButton();
        jpOrdenesConfirmadas = new javax.swing.JPanel();
        jspOrdenesConfirmadas = new javax.swing.JScrollPane();
        tableOrdenesConfirmadas = new veterinaria.vista.table.AutoTable();
        jpPendientePorProducto = new javax.swing.JPanel();
        jspPendientePorProducto = new javax.swing.JScrollPane();
        tablePendientePorProducto = new veterinaria.vista.table.AutoTable();
        jpHistorialDeRecepciones = new javax.swing.JPanel();
        jspHistorialDeRecepciones = new javax.swing.JScrollPane();
        tableHistorialDeRecepciones = new veterinaria.vista.table.AutoTable();
        jpDetalleRecepcion = new javax.swing.JPanel();
        jspDetalleRecepcion = new javax.swing.JScrollPane();
        tableDetalleRecepcion = new javax.swing.JTable();
        jpFooter = new javax.swing.JPanel();
        btnVer = new javax.swing.JButton();
        btnRegistrarRecepcion = new javax.swing.JButton();
        btnAnular = new javax.swing.JButton();

        lbVisitas.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbVisitas.setText("Visitas");

        lbUsuarioBusqueda.setText("Filtro");

        lbBuscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/veterinaria/icon/png/search.png"))); // NOI18N

        btnBuscar.setText("Buscar");

        javax.swing.GroupLayout jpHeaderLayout = new javax.swing.GroupLayout(jpHeader);
        jpHeader.setLayout(jpHeaderLayout);
        jpHeaderLayout.setHorizontalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGap(22, 22, 22)
                        .addComponent(lbVisitas)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator1)
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addGap(6, 6, 6)
                                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lbUsuarioBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, 39, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addGroup(jpHeaderLayout.createSequentialGroup()
                                        .addGap(6, 6, 6)
                                        .addComponent(lbBuscar)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, 190, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(18, 18, 18)
                                        .addComponent(btnBuscar)))
                                .addGap(0, 0, Short.MAX_VALUE)))))
                .addContainerGap())
        );
        jpHeaderLayout.setVerticalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addComponent(lbVisitas)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(lbUsuarioBusqueda)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(btnBuscar))
                    .addComponent(lbBuscar))
                .addContainerGap(18, Short.MAX_VALUE))
        );

        jspOrdenesConfirmadas.setToolTipText("");

        tableOrdenesConfirmadas.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4"
            }
        ));
        jspOrdenesConfirmadas.setViewportView(tableOrdenesConfirmadas);
        tableOrdenesConfirmadas.getAccessibleContext().setAccessibleName("");
        tableOrdenesConfirmadas.getAccessibleContext().setAccessibleDescription("");

        javax.swing.GroupLayout jpOrdenesConfirmadasLayout = new javax.swing.GroupLayout(jpOrdenesConfirmadas);
        jpOrdenesConfirmadas.setLayout(jpOrdenesConfirmadasLayout);
        jpOrdenesConfirmadasLayout.setHorizontalGroup(
            jpOrdenesConfirmadasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jspOrdenesConfirmadas, javax.swing.GroupLayout.DEFAULT_SIZE, 409, Short.MAX_VALUE)
        );
        jpOrdenesConfirmadasLayout.setVerticalGroup(
            jpOrdenesConfirmadasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jspOrdenesConfirmadas)
        );

        tablePendientePorProducto.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4"
            }
        ));
        jspPendientePorProducto.setViewportView(tablePendientePorProducto);

        javax.swing.GroupLayout jpPendientePorProductoLayout = new javax.swing.GroupLayout(jpPendientePorProducto);
        jpPendientePorProducto.setLayout(jpPendientePorProductoLayout);
        jpPendientePorProductoLayout.setHorizontalGroup(
            jpPendientePorProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jspPendientePorProducto, javax.swing.GroupLayout.DEFAULT_SIZE, 611, Short.MAX_VALUE)
        );
        jpPendientePorProductoLayout.setVerticalGroup(
            jpPendientePorProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jspPendientePorProducto, javax.swing.GroupLayout.DEFAULT_SIZE, 220, Short.MAX_VALUE)
        );

        tableHistorialDeRecepciones.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4"
            }
        ));
        jspHistorialDeRecepciones.setViewportView(tableHistorialDeRecepciones);

        javax.swing.GroupLayout jpHistorialDeRecepcionesLayout = new javax.swing.GroupLayout(jpHistorialDeRecepciones);
        jpHistorialDeRecepciones.setLayout(jpHistorialDeRecepcionesLayout);
        jpHistorialDeRecepcionesLayout.setHorizontalGroup(
            jpHistorialDeRecepcionesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jspHistorialDeRecepciones)
        );
        jpHistorialDeRecepcionesLayout.setVerticalGroup(
            jpHistorialDeRecepcionesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jspHistorialDeRecepciones, javax.swing.GroupLayout.DEFAULT_SIZE, 225, Short.MAX_VALUE)
        );

        tableDetalleRecepcion.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null},
                {null, null, null, null}
            },
            new String [] {
                "Title 1", "Title 2", "Title 3", "Title 4"
            }
        ));
        jspDetalleRecepcion.setViewportView(tableDetalleRecepcion);

        javax.swing.GroupLayout jpDetalleRecepcionLayout = new javax.swing.GroupLayout(jpDetalleRecepcion);
        jpDetalleRecepcion.setLayout(jpDetalleRecepcionLayout);
        jpDetalleRecepcionLayout.setHorizontalGroup(
            jpDetalleRecepcionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jspDetalleRecepcion)
        );
        jpDetalleRecepcionLayout.setVerticalGroup(
            jpDetalleRecepcionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jspDetalleRecepcion, javax.swing.GroupLayout.DEFAULT_SIZE, 225, Short.MAX_VALUE)
        );

        btnVer.setText("Ver");

        btnRegistrarRecepcion.setText("Registrar Recepción");

        btnAnular.setText("Anular");

        javax.swing.GroupLayout jpFooterLayout = new javax.swing.GroupLayout(jpFooter);
        jpFooter.setLayout(jpFooterLayout);
        jpFooterLayout.setHorizontalGroup(
            jpFooterLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpFooterLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(btnAnular)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(btnVer)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(btnRegistrarRecepcion)
                .addContainerGap())
        );
        jpFooterLayout.setVerticalGroup(
            jpFooterLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpFooterLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jpFooterLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnVer)
                    .addComponent(btnRegistrarRecepcion)
                    .addComponent(btnAnular))
                .addContainerGap())
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jpHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jpFooter, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jpOrdenesConfirmadas, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jpPendientePorProducto, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jpHistorialDeRecepciones, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(jpDetalleRecepcion, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jpHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jpPendientePorProducto, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jpHistorialDeRecepciones, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jpDetalleRecepcion, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(jpOrdenesConfirmadas, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpFooter, javax.swing.GroupLayout.PREFERRED_SIZE, 34, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(7, 7, 7))
        );
    }// </editor-fold>//GEN-END:initComponents


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnAnular;
    private javax.swing.JButton btnBuscar;
    private javax.swing.JButton btnRegistrarRecepcion;
    private javax.swing.JButton btnVer;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JPanel jpDetalleRecepcion;
    private javax.swing.JPanel jpFooter;
    private javax.swing.JPanel jpHeader;
    private javax.swing.JPanel jpHistorialDeRecepciones;
    private javax.swing.JPanel jpOrdenesConfirmadas;
    private javax.swing.JPanel jpPendientePorProducto;
    private javax.swing.JScrollPane jspDetalleRecepcion;
    private javax.swing.JScrollPane jspHistorialDeRecepciones;
    private javax.swing.JScrollPane jspOrdenesConfirmadas;
    private javax.swing.JScrollPane jspPendientePorProducto;
    private javax.swing.JLabel lbBuscar;
    private javax.swing.JLabel lbUsuarioBusqueda;
    private javax.swing.JLabel lbVisitas;
    private javax.swing.JTable tableDetalleRecepcion;
    private javax.swing.JTable tableHistorialDeRecepciones;
    private javax.swing.JTable tableOrdenesConfirmadas;
    private javax.swing.JTable tablePendientePorProducto;
    private javax.swing.JTextField txtBusqueda;
    // End of variables declaration//GEN-END:variables
}
