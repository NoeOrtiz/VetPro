package veterinaria.vista;

import java.util.Arrays;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;
import veterinaria.controlador.ProductoControlador;
import veterinaria.controlador.ProveedorControlador;
import veterinaria.entidad.Producto;
import veterinaria.entidad.Proveedor;
import veterinaria.entidad.util.ProveedorItem;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.ReporteSelectorUtil;
import static veterinaria.util.Constantes.*;
import veterinaria.util.ManejoTablas;
import veterinaria.util.SesionUsuario;
import veterinaria.util.Validaciones;
import veterinaria.vista.application.Application;
import veterinaria.util.PermisoUI;
import veterinaria.servicio.RubroService;
import veterinaria.util.ModeloTablaGenerico;
import veterinaria.util.ui.EstiloHibrido;
import net.miginfocom.swing.MigLayout;
import javax.swing.*;
import java.awt.BorderLayout;

public class FormProducto extends javax.swing.JPanel {

    private final ProductoControlador operandoProducto = new ProductoControlador();
    private final ProveedorControlador operandoProveedor = new ProveedorControlador();
    private final ManejoTablas operarTablas = new ManejoTablas();
    private ModeloTablaGenerico<Producto> modeloProductos;
    private veterinaria.util.PaginacionTablas paginacionProductos;
    private final javax.swing.JPanel panelPaginacionProductos =
            new javax.swing.JPanel(new java.awt.BorderLayout());
    private final Validaciones validar = new Validaciones();
    private Proveedor proveedor = new Proveedor();
    private Producto producto = new Producto();
    private SesionUsuario sesion = Application.getSesionUsuario();
    private final RubroService rubroService = new RubroService();
    private final javax.swing.JButton btnPromocion = new javax.swing.JButton("Promoción");
    private final JComboBox<String> filtroRubro = new JComboBox<>();
    private final JComboBox<ProveedorItem> filtroProveedor = new JComboBox<>();
    private final JButton btnLimpiarBusqueda = new JButton("Limpiar");
    private final JButton btnVerFicha = new JButton("Ver ficha");
    private final JButton btnPromocionar = new JButton("Promocionar");
    private boolean restableciendoFiltros;
    private boolean cargandoProductos;
    private boolean catalogosPendientes = true;
    private boolean permisoImprimirListado;
    private SwingWorker<List<Producto>, Void> consultaProductos;
    private SwingWorker<CatalogosProducto, Void> consultaCatalogos;
    private final java.awt.CardLayout tarjetasPaginacion = new java.awt.CardLayout();
    private final JLabel mensajeCarga = new JLabel("Cargando productos…", SwingConstants.CENTER);

    private record CatalogosProducto(List<String> rubros, List<Proveedor> proveedores) { }
    private final veterinaria.vista.componentes.SelectorTitularInforme selectorProveedorEditor =
            veterinaria.vista.componentes.SelectorTitularInforme.proveedorProducto();
    private JScrollPane scrollEditorProducto;
    private boolean editandoProducto;
    private boolean permisoNuevo, permisoEditar, permisoEliminar, permisoImprimir, permisoGuardar;
    private boolean promocionActivaFormulario;
    private java.time.LocalDate promocionInicioFormulario;
    private java.time.LocalDate promocionFinFormulario;

    private boolean listenerSeleccionUnicaInstalado = false;
    private final java.awt.event.ActionListener proveedorComboActionListener = e -> onProveedorSeleccionado();

    public FormProducto() {
        initComponents();
        btnPromocion.setToolTipText("Configurar promoción, descuento y vigencia");
        btnPromocion.setFocusable(false);
        btnPromocion.addActionListener(e -> configurarPromocionProducto());
        txtDescuento.setToolTipText("Porcentaje de descuento opcional");
        lbDescuento.setToolTipText("Descuento porcentual del producto");

        txtDescripcion.setToolTipText("Descripción completa del producto");
        txtDescripcion.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void actualizar() { txtDescripcion.setToolTipText(txtDescripcion.getText()); }
            public void insertUpdate(javax.swing.event.DocumentEvent e) { actualizar(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { actualizar(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { actualizar(); }
        });
        jcbIva.setToolTipText("Porcentaje de IVA del producto");
        jcbIva.addActionListener(e -> {
            Object valor = jcbIva.getSelectedItem();
            jcbIva.setToolTipText(valor == null ? "Seleccione IVA" : valor.toString());
        });
        configurarVistaListado();
        configurarEditorProducto();
        PermisoUI.aplicar(this);
        permisoNuevo = btnNuevo.isEnabled();
        permisoEditar = btnEditar.isEnabled();
        permisoEliminar = btnEliminar.isVisible() && sesion != null && sesion.puede("FormProducto.ELIMINAR");
        permisoImprimir = btnImprimir.isEnabled();
        permisoGuardar = btnGuardar.isEnabled();
        btnPromocionar.setEnabled(false);
        tableProductos.getTableHeader().setReorderingAllowed(false);
        tableProductos.getTableHeader().setResizingAllowed(false);
        if (tableProductos instanceof veterinaria.vista.table.AutoTable) {
            ((veterinaria.vista.table.AutoTable) tableProductos).setAjustarAnchoAutomaticamente(false);
            ((veterinaria.vista.table.AutoTable) tableProductos).setAjustarAlturaAutomaticamente(false);
            ((veterinaria.vista.table.AutoTable) tableProductos).setIgnorarActualizacionesCheckbox(true);
        }
        tableProductos.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_ALL_COLUMNS);
        tableProductos.putClientProperty("vetpro.seleccion.rapida", Boolean.TRUE);
        tableProductos.setOpaque(true);
        scroll.getViewport().setOpaque(true);
        scroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        scroll.getViewport().setLayout(new javax.swing.ViewportLayout() {
            @Override public void layoutContainer(java.awt.Container viewport) {
                distribuirColumnasProductos();
                super.layoutContainer(viewport);
            }
        });
        cargarComboEstadoProducto();
        cargarFiltrosListado(new CatalogosProducto(List.of(), List.of()));
        // En cualquier otro formulario (ej. FormProducto, FormMascota, etc.)
        operarTablas.ocultarColumnaId(tableProductos, 1);

        // Validaciones de ingreso (evita NumberFormatException al guardar)
        txtPrecio.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyTyped(java.awt.event.KeyEvent evt) {
                validar.validarSoloNumerosConDecimal(evt, txtPrecio);
            }
        });
        txtStockInicial.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyTyped(java.awt.event.KeyEvent evt) {
                validar.validarSoloNumeros(evt);
            }
        });
        txtStockMinimo.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyTyped(java.awt.event.KeyEvent evt) {
                validar.validarSoloNumeros(evt);
            }
        });

        jpDatosProducto.setVisible(false);
        inicializarModeloProductos();
        configurarRenderizadoresListado();
        paginacionProductos = veterinaria.util.GestorTablas.paginar(
                tableProductos, txtBusqueda,
                new veterinaria.util.GestorTablas.Configuracion(
                        new int[]{2, 3}, new int[]{2, 3}, 15));
        paginacionProductos.preservarRenderizadoresPersonalizados();
        paginacionProductos.activarBusquedaPorPrefijo();
        panelPaginacionProductos.setLayout(tarjetasPaginacion);
        panelPaginacionProductos.add(paginacionProductos.getControles(), "paginas");
        panelPaginacionProductos.add(mensajeCarga, "estado");
        var alturas = new java.util.ArrayList<java.util.function.IntUnaryOperator>();
        for (int col : new int[]{2, 3, 4, 7, 8, 9, 11}) {
            int vista = tableProductos.convertColumnIndexToView(col);
            alturas.add(EstiloHibrido.envolverColumnaAjustada(tableProductos, vista,
                    col == 2 || col == 3 ? txtBusqueda : null));
        }
        paginacionProductos.activarFilasMultilinea(fila -> alturas.stream()
                .mapToInt(h -> h.applyAsInt(fila)).max().orElse(tableProductos.getRowHeight()));
        initListeners();
        paginacionProductos.actualizar();
        SwingUtilities.invokeLater(txtBusqueda::requestFocusInWindow);
        instalarDeseleccionAlClicFuera(this);
        // Conservar los renderizadores existentes: ofrecer el contenido íntegro
        // al pasar el mouse por columnas que pueden exceder su ancho.
        veterinaria.util.ManejoTablas.tooltipValorEnColumnas(
                tableProductos, java.util.Arrays.asList(3, 4, 5, 8, 11, 12));
        btnEditar.setEnabled(false);
        btnEliminar.setEnabled(false);

        // PDF
        btnImprimir.setEnabled(false);
        permisoImprimirListado = btnImprimirLista.isEnabled();
        btnImprimirLista.addActionListener(evt -> btnImprimirListaActionPerformed(evt));
        cargarProductosEnTabla();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        panelHadear = new javax.swing.JPanel();
        lbProveedores = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        panelBotones = new javax.swing.JPanel();
        lbUsuarioBusqueda = new javax.swing.JLabel();
        txtBusqueda = new javax.swing.JTextField();
        btnNuevo = new javax.swing.JButton();
        btnEditar = new javax.swing.JButton();
        btnEliminar = new javax.swing.JButton();
        jSeparator2 = new javax.swing.JSeparator();
        lbBuscar = new javax.swing.JLabel();
        btnImprimir = new javax.swing.JButton();
        jcbEstadoProducto = new javax.swing.JComboBox<>();
        lbEstado = new javax.swing.JLabel();
        jpDatosProducto = new javax.swing.JPanel();
        lbIva = new javax.swing.JLabel();
        txtDescripcion = new javax.swing.JTextField();
        lbDescripcion = new javax.swing.JLabel();
        txtNombre = new javax.swing.JTextField();
        lbNombre = new javax.swing.JLabel();
        txtCodigo = new javax.swing.JTextField();
        lbCodigo = new javax.swing.JLabel();
        lbDatosPersonales = new javax.swing.JLabel();
        jSeparator7 = new javax.swing.JSeparator();
        lbDescuento = new javax.swing.JLabel();
        txtDescuento = new javax.swing.JTextField();
        lbRubro = new javax.swing.JLabel();
        jcbRubro = new javax.swing.JComboBox<>();
        lbUnidadDeMedida = new javax.swing.JLabel();
        jcbUMedida = new javax.swing.JComboBox<>();
        lbProveedor = new javax.swing.JLabel();
        jcbProveedor = new javax.swing.JComboBox<>();
        jcbIva = new javax.swing.JComboBox<>();
        jcbEstado = new javax.swing.JComboBox<>();
        btnGuardar = new javax.swing.JButton();
        btnCancelar = new javax.swing.JButton();
        btnLimpiar = new javax.swing.JButton();
        lbProveedor1 = new javax.swing.JLabel();
        lbPrecios = new javax.swing.JLabel();
        txtPrecio = new javax.swing.JTextField();
        txtStockMinimo = new javax.swing.JTextField();
        lbCodigo1 = new javax.swing.JLabel();
        txtStockInicial = new javax.swing.JTextField();
        lbCodigo2 = new javax.swing.JLabel();
        jpListaProductos = new javax.swing.JPanel();
        lbListProd = new javax.swing.JLabel();
        jSeparator3 = new javax.swing.JSeparator();
        scroll = new javax.swing.JScrollPane();
        tableProductos = new veterinaria.vista.table.AutoTable();
        btnImprimirLista = new javax.swing.JButton();

        lbProveedores.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbProveedores.setText("Productos");

        javax.swing.GroupLayout panelHadearLayout = new javax.swing.GroupLayout(panelHadear);
        panelHadear.setLayout(panelHadearLayout);
        panelHadearLayout.setHorizontalGroup(
            panelHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelHadearLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(lbProveedores)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, panelHadearLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator1))
        );
        panelHadearLayout.setVerticalGroup(
            panelHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelHadearLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbProveedores)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1)
                .addContainerGap())
        );

        lbUsuarioBusqueda.setText("BUSCAR PRODUCTO");

        btnNuevo.setText("Nuevo");
        btnNuevo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnNuevoActionPerformed(evt);
            }
        });

        btnEditar.setText("Editar");
        btnEditar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnEditarActionPerformed(evt);
            }
        });

        btnEliminar.setText("Eliminar");
        btnEliminar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnEliminarActionPerformed(evt);
            }
        });

        lbBuscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/veterinaria/icon/png/search.png"))); // NOI18N

        btnImprimir.setText("Imprimir");
        btnImprimir.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnImprimirActionPerformed(evt);
            }
        });

        lbEstado.setText("Estado:");

        javax.swing.GroupLayout panelBotonesLayout = new javax.swing.GroupLayout(panelBotones);
        panelBotones.setLayout(panelBotonesLayout);
        panelBotonesLayout.setHorizontalGroup(
            panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelBotonesLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(panelBotonesLayout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addComponent(lbBuscar)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, 239, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(lbUsuarioBusqueda))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jcbEstadoProducto, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbEstado))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, panelBotonesLayout.createSequentialGroup()
                        .addComponent(btnNuevo, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnEditar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnEliminar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(btnImprimir, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
            .addComponent(jSeparator2)
        );
        panelBotonesLayout.setVerticalGroup(
            panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelBotonesLayout.createSequentialGroup()
                .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(panelBotonesLayout.createSequentialGroup()
                        .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(lbUsuarioBusqueda)
                            .addComponent(lbEstado))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jcbEstadoProducto, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(lbBuscar))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(panelBotonesLayout.createSequentialGroup()
                        .addGap(0, 12, Short.MAX_VALUE)
                        .addComponent(btnImprimir)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(btnNuevo)
                            .addComponent(btnEditar)
                            .addComponent(btnEliminar))
                        .addGap(12, 12, 12)))
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        jpDatosProducto.setMinimumSize(new java.awt.Dimension(600, 76));

        lbIva.setText("IVA: *");

        lbDescripcion.setText("Descripción:");

        lbNombre.setText("Nombre: *");

        txtCodigo.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyTyped(java.awt.event.KeyEvent evt) {
                txtCodigoKeyTyped(evt);
            }
        });

        lbCodigo.setText("Código: *");

        lbDatosPersonales.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbDatosPersonales.setText("Información de los Productos");

        lbDescuento.setText("Descuento: ");

        txtDescuento.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyTyped(java.awt.event.KeyEvent evt) {
                txtDescuentoKeyTyped(evt);
            }
        });

        lbRubro.setText("Rubro:*");

        lbUnidadDeMedida.setText("Unidad de Medida:");

        lbProveedor.setText("Proveedor: *");

        btnGuardar.setText("Guardar");
        btnGuardar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnGuardarActionPerformed(evt);
            }
        });

        btnCancelar.setText("Cancelar");
        btnCancelar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCancelarActionPerformed(evt);
            }
        });

        btnLimpiar.setText("Limpiar");
        btnLimpiar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnLimpiarActionPerformed(evt);
            }
        });

        lbProveedor1.setText("Estado: *");

        lbPrecios.setText("Precio: *");

        lbCodigo1.setText("Stock Inicial:*");

        lbCodigo2.setText("Stock Mínimo:*");

        javax.swing.GroupLayout jpDatosProductoLayout = new javax.swing.GroupLayout(jpDatosProducto);
        jpDatosProducto.setLayout(jpDatosProductoLayout);
        jpDatosProductoLayout.setHorizontalGroup(
            jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jSeparator7)
            .addGroup(jpDatosProductoLayout.createSequentialGroup()
                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpDatosProductoLayout.createSequentialGroup()
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnPromocion, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnGuardar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnCancelar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnLimpiar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpDatosProductoLayout.createSequentialGroup()
                                .addGap(18, 18, 18)
                                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(jcbIva, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(lbIva)
                                            .addComponent(txtStockMinimo, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(lbCodigo2))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addGroup(jpDatosProductoLayout.createSequentialGroup()
                                                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                                    .addComponent(lbDescuento, javax.swing.GroupLayout.PREFERRED_SIZE, 78, javax.swing.GroupLayout.PREFERRED_SIZE)
                                                    .addComponent(txtDescuento, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                                    .addComponent(lbUnidadDeMedida)
                                                    .addComponent(jcbUMedida, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                                    .addComponent(lbProveedor)
                                                    .addComponent(jcbProveedor, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                                    .addComponent(lbProveedor1)
                                                    .addComponent(jcbEstado, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                            .addComponent(txtStockInicial, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(lbCodigo1, javax.swing.GroupLayout.PREFERRED_SIZE, 81, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbCodigo, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(txtCodigo, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                            .addGroup(jpDatosProductoLayout.createSequentialGroup()
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addComponent(txtNombre, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED))
                                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpDatosProductoLayout.createSequentialGroup()
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                                .addComponent(lbNombre)
                                                .addGap(95, 95, 95)))
                                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbRubro)
                                            .addComponent(jcbRubro, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbDescripcion)
                                            .addComponent(txtDescripcion, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbPrecios)
                                            .addComponent(txtPrecio, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                            .addGroup(jpDatosProductoLayout.createSequentialGroup()
                                .addContainerGap()
                                .addComponent(lbDatosPersonales)))
                        .addGap(0, 121, Short.MAX_VALUE)))
                .addContainerGap())
        );
        jpDatosProductoLayout.setVerticalGroup(
            jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpDatosProductoLayout.createSequentialGroup()
                .addComponent(lbDatosPersonales)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addComponent(lbRubro)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(txtNombre, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jcbRubro, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(lbCodigo)
                            .addComponent(lbNombre))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtCodigo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addComponent(lbDescripcion)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtDescripcion, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addComponent(lbPrecios)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtPrecio, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(21, 21, 21)
                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbDescuento)
                            .addComponent(lbIva, javax.swing.GroupLayout.Alignment.TRAILING))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(txtDescuento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jcbIva, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(lbProveedor)
                            .addComponent(lbProveedor1)
                            .addComponent(lbUnidadDeMedida))
                        .addGap(6, 6, 6)
                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jcbProveedor, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jcbEstado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addGap(22, 22, 22)
                        .addComponent(jcbUMedida, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(btnPromocion)
                            .addComponent(btnCancelar)
                            .addComponent(btnLimpiar)
                            .addComponent(btnGuardar))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED))
                    .addGroup(jpDatosProductoLayout.createSequentialGroup()
                        .addGap(18, 18, 18)
                        .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jpDatosProductoLayout.createSequentialGroup()
                                .addGroup(jpDatosProductoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lbCodigo2)
                                    .addComponent(lbCodigo1))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtStockInicial, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(txtStockMinimo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 14, Short.MAX_VALUE)))
                .addComponent(jSeparator7, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        lbListProd.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbListProd.setText("Lista de Productos");

        scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableProductos.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "ID", "Código", "Nombre", "Rubro", "Descripción", "Precio Costo", "Precio Venta", "Unidad de Medida", "Stock Actual", "Estado"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                true, false, false, false, false, false, false, true, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableProductos.setMinimumSize(new java.awt.Dimension(0, 0));
        tableProductos.setPreferredScrollableViewportSize(new java.awt.Dimension(1000, 300));
        tableProductos.getTableHeader().setReorderingAllowed(false);
        scroll.setViewportView(tableProductos);

        btnImprimirLista.setText("Imprimir Lista");
        btnImprimirLista.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                none(evt);
            }
        });

        javax.swing.GroupLayout jpListaProductosLayout = new javax.swing.GroupLayout(jpListaProductos);
        jpListaProductos.setLayout(jpListaProductosLayout);
        jpListaProductosLayout.setHorizontalGroup(
            jpListaProductosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaProductosLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbListProd, javax.swing.GroupLayout.PREFERRED_SIZE, 145, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(btnImprimirLista)
                .addContainerGap())
            .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 873, Short.MAX_VALUE)
            .addComponent(panelPaginacionProductos)
            .addGroup(jpListaProductosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpListaProductosLayout.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(jSeparator3, javax.swing.GroupLayout.DEFAULT_SIZE, 832, Short.MAX_VALUE)))
        );
        jpListaProductosLayout.setVerticalGroup(
            jpListaProductosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaProductosLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpListaProductosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbListProd)
                    .addComponent(btnImprimirLista))
                .addGap(18, 18, 18)
                .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 123, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(panelPaginacionProductos, javax.swing.GroupLayout.PREFERRED_SIZE,
                        javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGroup(jpListaProductosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpListaProductosLayout.createSequentialGroup()
                    .addGap(40, 40, 40)
                    .addComponent(jSeparator3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap(115, Short.MAX_VALUE)))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jpListaProductos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(panelHadear, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(panelBotones, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpDatosProducto, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(panelHadear, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(panelBotones, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(9, 9, 9)
                .addComponent(jpDatosProducto, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpListaProductos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnNuevoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnNuevoActionPerformed
        Application.actualizarEstadoUsuario("CreandoProducto");
        editandoProducto = false;
        limpiarCamposFormulario();
        presentarEditorProducto();
        txtCodigo.setEnabled(true);
        jpDatosProducto.setVisible(true);
        jpListaProductos.setVisible(false);
        panelBotones.setVisible(false);
        btnNuevo.setEnabled(false);
        btnEditar.setEnabled(false);
        btnEliminar.setEnabled(false);
        btnImprimir.setEnabled(false);
        btnPromocionar.setEnabled(false);
        SwingUtilities.invokeLater(txtCodigo::requestFocusInWindow);
    }//GEN-LAST:event_btnNuevoActionPerformed

    private void btnEditarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEditarActionPerformed
        String perm = "FormProducto.EDITAR";
        if (sesion == null || !sesion.puede(perm)) {
            JOptionPane.showMessageDialog(
                    null,
                    "No tienes permisos suficientes para editar productos.",
                    "Acceso restringido",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        if (!editarProductoSeleccionado()) {
            return;
        }

        Application.actualizarEstadoUsuario("EditandoProducto");
        editandoProducto = true;
        presentarEditorProducto();
        jpDatosProducto.setVisible(true);
        jpListaProductos.setVisible(false);
        panelBotones.setVisible(false);
        btnNuevo.setEnabled(false);
        btnEditar.setEnabled(false);
        btnEliminar.setEnabled(false);
        btnImprimir.setEnabled(false);
        btnPromocionar.setEnabled(false);
        SwingUtilities.invokeLater(txtNombre::requestFocusInWindow);
    }//GEN-LAST:event_btnEditarActionPerformed

    private void btnEliminarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEliminarActionPerformed
        String perm = "FormProducto.ELIMINAR";
        if (sesion == null || !sesion.puede(perm)) {
            JOptionPane.showMessageDialog(
                    null,
                    "No tienes permisos suficientes para eliminar productos.",
                    "Acceso restringido",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        Application.actualizarEstadoUsuario("EliminandoProducto");

        // Obtenemos el producto seleccionado de la tabla solo para mostrar su nombre en la confirmación
        Producto seleccionado = obtenerProductoSeleccionadoDesdeTabla();
        if (seleccionado == null) {
            return;
        }

        boolean activar = "Inactivo".equalsIgnoreCase(seleccionado.getEstado());
        String accion = activar ? "Reactivar" : "Desactivar";
        if (JOptionPane.showConfirmDialog(this, accion + " el producto " + seleccionado.getNombre() + "?",
                accion + " producto", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            Application.actualizarEstadoUsuario("Cambio de estado cancelado");
            return;
        }
        try {
            if (operandoProducto.cambiarEstadoProducto(seleccionado.getIdProducto(), activar)) {
                JOptionPane.showMessageDialog(this, activar ? "Producto reactivado." : "Producto desactivado.");
                mostrarPanelLista();
            }
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Productos", JOptionPane.ERROR_MESSAGE);
        }
    }//GEN-LAST:event_btnEliminarActionPerformed
    private void btnImprimirListaActionPerformed(java.awt.event.ActionEvent evt) {
        if (tableProductos.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "No hay datos en la tabla para exportar.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return;
        }

        javax.swing.JComboBox<String> rubros = new javax.swing.JComboBox<>();
        rubros.addItem("Todos los productos");
        try {
            List<String> rubrosDb = rubroService.listarNombresActivos();
            if (rubrosDb != null) {
                for (String rubro : rubrosDb) {
                    if (rubro != null && !rubro.isBlank()) rubros.addItem(rubro.trim());
                }
            }
        } catch (Exception ex) {
            veterinaria.util.AppLog.warn(FormProducto.class, "No se pudieron cargar los rubros del informe", ex);
        }
        var configuracion = ReporteSelectorUtil.configurar(
                this, "Configurar informe de productos", "Rubro a incluir:", rubros, true);
        if (configuracion == null) return;
        String rubro = configuracion.indiceAlcance() == 0 ? "TODOS" : (String) rubros.getSelectedItem();
        imprimirListaProductosConFiltro(configuracion.formato(), rubro);
    }
    private void txtCodigoKeyTyped(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_txtCodigoKeyTyped
        validar.validarSoloNumeros(evt);
    }//GEN-LAST:event_txtCodigoKeyTyped

    private void btnGuardarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnGuardarActionPerformed
        normalizarCamposProducto();

        // Construimos el objeto con los datos de la interfaz
        Producto p = construirProductoDesdeFormulario();
        String estadoActual = Application.consultarEstadoUsuario();
        boolean esNuevo = "CreandoProducto".equals(estadoActual);

        // Confirmaciones visuales mediante JOptionPane
        if (esNuevo && !confirmarAltaProducto()) {
            return;
        }
        if (!esNuevo && !confirmarEdicionProducto()) {
            return;
        }

        try {
            // Delegamos todo al controlador/capa de negocio (Aquí se calcula el precio y se guarda)
            String codigoOriginal = esNuevo ? "" : p.getCodigo();
            boolean exito = operandoProducto.validarYGuardarProducto(p, esNuevo, codigoOriginal);

            if (exito) {
                // Mensaje de éxito correspondiente
                JOptionPane.showMessageDialog(this, esNuevo ? "Producto guardado exitosamente." : "Producto editado exitosamente.");

                // --- ACCIONES POST-GUARDADO EXITOSO (Recuperadas de tu versión anterior) ---
                limpiarCamposFormulario();
                cargarProductosEnTabla();

                // Manejo de paneles (puedes usar tu método mostrarPanelLista() o las líneas manuales)
                mostrarPanelLista();

                // Restablecer estados de botones si tu lógica lo requiere
                btnNuevo.setEnabled(permisoNuevo);
                btnEditar.setEnabled(false);
                btnEliminar.setEnabled(false);
                btnImprimir.setEnabled(false);
            } else {
                JOptionPane.showMessageDialog(this, "No se pudo guardar el producto.", "Error", JOptionPane.ERROR_MESSAGE);
            }

        } catch (IllegalArgumentException ex) {
            // Capturamos cualquier regla de negocio rota (incluyendo el Logger si ocurre en el controlador)
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Atención", JOptionPane.WARNING_MESSAGE);
        }
    }//GEN-LAST:event_btnGuardarActionPerformed

    private void btnCancelarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarActionPerformed
        limpiarCamposFormulario();
        mostrarPanelLista();
    }//GEN-LAST:event_btnCancelarActionPerformed

    private void btnLimpiarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLimpiarActionPerformed
        if (editandoProducto && producto != null && producto.getIdProducto() != null) {
            cargarDatosEditor(producto);
            SwingUtilities.invokeLater(txtNombre::requestFocusInWindow);
        } else {
            limpiarCamposFormulario();
            SwingUtilities.invokeLater(txtCodigo::requestFocusInWindow);
        }
    }//GEN-LAST:event_btnLimpiarActionPerformed

    private void txtDescuentoKeyTyped(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_txtDescuentoKeyTyped
        validar.validarSoloNumerosConDecimal(evt, txtDescuento);
    }//GEN-LAST:event_txtDescuentoKeyTyped

    private void btnImprimirActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnImprimirActionPerformed
        imprimirRegistroSeleccionado();
    }//GEN-LAST:event_btnImprimirActionPerformed

    private void none(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_none
        // TODO add your handling code here:
    }//GEN-LAST:event_none
    private void imprimirRegistroSeleccionado() {
        Producto p = obtenerProductoSeleccionadoDesdeTabla();
        if (p == null) {
            return;
        }

        // 1. Armamos los parámetros para el reporte del producto
        ReporteRequest req = new ReporteRequest()
                .put("producto", p)
                .put("emisor", Application.getNombreApellidoUsuarioLogeado());

        // 2. 🚀 AL EJECUTOR: Sin "new", usa el Singleton en segundo plano con barra de progreso
        veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(this,
                "Configurar informe de producto", ReporteTipo.PRODUCTO_REGISTRO, req);
    }

    private void imprimirListaProductosConFiltro(ReporteSelectorUtil.Formato formato, String rubroFiltro) {
        ReporteRequest req = new ReporteRequest()
                .put("tabla", tableProductos)
                .put("emisor", Application.getNombreApellidoUsuarioLogeado())
                .put("rubroFiltro", rubroFiltro) // 🌟 Asegúrate de que coincida con el que lee el PDF
                .put("FORMATO_REPORTE", formato);

        veterinaria.reportes.pdf.ReporteEjecutor.ejecutarConAviso(this, ReporteTipo.PRODUCTO_LISTADO, req);
    }

    private Producto obtenerProductoSeleccionadoDesdeTabla() {
        int row = operarTablas.comprobarElementoSeleccionado(tableProductos);
        if (row == -1) {
            JOptionPane.showMessageDialog(this,
                    "Debe seleccionar un producto de la lista.",
                    "Atención",
                    JOptionPane.WARNING_MESSAGE);
            return null;
        }

        Object idObj = tableProductos.getValueAt(row, 1);
        Integer id = null;
        try {
            id = Integer.valueOf(String.valueOf(idObj));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "No se pudo obtener el ID del producto seleccionado.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
            return null;
        }

        Producto p = operandoProducto.buscarProductoPorId(id);
        if (p == null) {
            JOptionPane.showMessageDialog(this,
                    "No se encontró el producto seleccionado en la base de datos.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
            return null;
        }
        return p;
    }

    private void configurarPromocionProducto() {
        javax.swing.JCheckBox activar = new javax.swing.JCheckBox("Aplicar automáticamente en Caja");
        activar.setSelected(promocionActivaFormulario);
        javax.swing.JTextField inicio = new javax.swing.JTextField(
                promocionInicioFormulario == null ? "" : promocionInicioFormulario.toString(), 12);
        javax.swing.JTextField fin = new javax.swing.JTextField(
                promocionFinFormulario == null ? "" : promocionFinFormulario.toString(), 12);
        javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.GridLayout(0, 1, 4, 4));
        panel.add(activar);
        panel.add(new javax.swing.JLabel("Inicio (AAAA-MM-DD):"));
        panel.add(inicio);
        panel.add(new javax.swing.JLabel("Fin (AAAA-MM-DD):"));
        panel.add(fin);
        if (JOptionPane.showConfirmDialog(this, panel, "Promoción del producto",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            java.time.LocalDate desde = inicio.getText().trim().isEmpty()
                    ? null : java.time.LocalDate.parse(inicio.getText().trim());
            java.time.LocalDate hasta = fin.getText().trim().isEmpty()
                    ? null : java.time.LocalDate.parse(fin.getText().trim());
            if (activar.isSelected()) {
                if (desde == null || hasta == null || hasta.isBefore(desde)) {
                    throw new IllegalArgumentException("Ingrese fechas válidas; el fin no puede ser anterior al inicio.");
                }
                if (obtenerDescuentoNormalizado() <= 0 || obtenerDescuentoNormalizado() > 100) {
                    throw new IllegalArgumentException("Una promoción necesita un descuento entre 0 y 100 %.");
                }
            }
            promocionActivaFormulario = activar.isSelected();
            promocionInicioFormulario = desde;
            promocionFinFormulario = hasta;
            txtDescuento.putClientProperty("JComponent.outline",
                    promocionActivaFormulario ? "warning" : null);
        } catch (java.time.format.DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Use fechas con formato AAAA-MM-DD.",
                    "Promoción", JOptionPane.WARNING_MESSAGE);
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Promoción", JOptionPane.WARNING_MESSAGE);
        }
    }

    private double obtenerDescuentoNormalizado() {
        String descuentoTexto = txtDescuento.getText() != null ? txtDescuento.getText().trim() : "";
        if (descuentoTexto.isEmpty()) {
            return 0d;
        }
        descuentoTexto = descuentoTexto.replace(",", ".");
        return Double.parseDouble(descuentoTexto);
    }

    private String obtenerDescuentoParaPersistencia() {
        double descuento = obtenerDescuentoNormalizado();
        if (descuento == Math.rint(descuento)) {
            return String.valueOf((long) descuento);
        }
        return String.valueOf(descuento);
    }

    private boolean eliminarProductoSeleccionado() {
        Integer selectedRow = operarTablas.comprobarElementoSeleccionado(tableProductos);
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(null, "Por favor seleccione un producto a ELIMINAR", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        // Obtenemos el ID de la tabla (asegúrate de que el índice de columna de tu ID sea el correcto, ej: 1)
        Integer idProducto = (Integer) tableProductos.getValueAt(selectedRow, 1);

        // Delegamos la operación al controlador que ya creamos
        boolean exito = operandoProducto.eliminarProductoPorId(idProducto);

        if (!exito) {
            JOptionPane.showMessageDialog(null, "No se pudo eliminar el producto seleccionado.", "Error", JOptionPane.ERROR_MESSAGE);
        }

        return exito;
    }

    private boolean editarProductoSeleccionado() {
        int selectedRow = operarTablas.comprobarElementoSeleccionado(tableProductos);
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(null, "¡Debe seleccionar un producto a EDITAR!", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        // Leemos la celda del ID de forma segura (asegúrate de que el índice '1' sea el de la columna ID)
        Object valorId = tableProductos.getValueAt(selectedRow, 1);
        if (valorId == null) {
            JOptionPane.showMessageDialog(null, "No se pudo obtener el identificador del producto.", "Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Convertimos a String primero y luego a Integer para evitar cualquier ClassCastException
        Integer idProducto = Integer.valueOf(valorId.toString().trim());

        // Buscamos en el controlador usando el método que ya tienes
        producto = operandoProducto.buscarProductoPorId(idProducto);

        if (producto == null) {
            JOptionPane.showMessageDialog(null, "No se encontró el producto en la base de datos.", "Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        cargarDatosEditor(producto);
        return true;
    }

    private void cargarDatosEditor(Producto producto) {
        proveedor = producto.getProveedor();
        txtCodigo.setText(producto.getCodigo());
        txtCodigo.setEnabled(false);
        txtNombre.setText(producto.getNombre());
        jcbRubro.setSelectedItem(producto.getRubro());
        txtDescripcion.setText(producto.getDescripcion());
        txtPrecio.setText(String.valueOf(producto.getPrecioCosto()));
        jcbIva.setSelectedItem(String.valueOf(producto.getIva()));
        // No sugerir un descuento precargado: solo mostrar el que realmente esté configurado.
        String descuentoGuardado = producto.getDescuento();
        txtDescuento.setText(descuentoGuardado == null || descuentoGuardado.trim().isEmpty()
                || "0".equals(descuentoGuardado.trim()) ? "" : descuentoGuardado);
        promocionActivaFormulario = producto.isPromocionActiva();
        promocionInicioFormulario = producto.getPromocionInicio();
        promocionFinFormulario = producto.getPromocionFin();
        jcbUMedida.setSelectedItem(producto.getUmedida());
        seleccionarProveedorEnCombo(producto.getProveedor() != null ? producto.getProveedor().getIdProveedor() : null);
        jcbEstado.setSelectedItem(producto.getEstado());
        txtStockInicial.setText(String.valueOf(producto.getStock() != null ? producto.getStock() : 0));
        txtStockMinimo.setText(String.valueOf(producto.getStockMinimo() != null ? producto.getStockMinimo() : 0));
        txtDescuento.putClientProperty("JComponent.outline", promocionActivaFormulario ? "warning" : null);
    }

    private Double parseDoublePrecio(String raw) {
        if (raw == null) {
            return 0.0;
        }
        // Normaliza coma decimal a punto
        String v = raw.trim().replace(" ", "").replace(",", ".");
        return Double.valueOf(v);
    }

    private void cargarComboEstadoProducto() {
        jcbEstadoProducto.removeAllItems();
        jcbEstadoProducto.addItem("Todos");
        jcbEstadoProducto.addItem("Activos");
        jcbEstadoProducto.addItem("Inactivos");
        jcbEstadoProducto.setSelectedItem("Activos");
    }

    private String obtenerFiltroEstadoProductoSeleccionado() {
        Object estadoSeleccionado = jcbEstadoProducto.getSelectedItem();
        String estado = estadoSeleccionado != null ? estadoSeleccionado.toString().trim() : "Activos";
        // El DAO original usa la denominación histórica Eliminados para las bajas lógicas.
        return "Inactivos".equals(estado) ? "Eliminados" : estado;
    }

    private CatalogosProducto consultarCatalogosProducto() {
        List<String> rubros = List.of();
        try {
            rubros = java.util.Objects.requireNonNullElse(rubroService.listarNombresActivos(), List.of());
        } catch (RuntimeException ex) {
            veterinaria.util.AppLog.error(FormProducto.class, "Error al cargar rubros", ex);
        }
        return new CatalogosProducto(rubros, java.util.Objects.requireNonNullElse(
                operandoProveedor.buscarTodosLosProveedores(), List.of()));
    }

    private void cargarCombosBoxs() {
        cargarCombosBoxs(consultarCatalogosProducto());
    }

    private void cargarCombosBoxs(CatalogosProducto catalogos) {
        txtStockInicial.setText("0");
        txtStockMinimo.setText("0");
        txtDescuento.setText("");

        jcbRubro.removeAllItems();
        jcbRubro.addItem("Seleccionar Rubro");
        for (String rubro : catalogos.rubros()) {
            if (rubro != null && !rubro.isBlank()) jcbRubro.addItem(rubro.trim());
        }

        jcbEstado.removeAllItems();
        jcbEstado.addItem(TEXT_ESTADO_SELECTION);
        jcbEstado.addItem(TEXT_ESTADO_ACTIVO);
        jcbEstado.addItem(TEXT_ESTADO_INACTIVO);

        jcbUMedida.removeAllItems();
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_SELECTION);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_UNIDAD);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_CAJA);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_LITROS);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_MILIMETROS);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_KILOGRAMOS);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_PAQUETE);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_FRASCO);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_BOTELLA);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_AMPOLLA);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_SACHET);
        jcbUMedida.addItem(TEXT_UNIDADMEDIDA_TABLET);

        jcbIva.removeAllItems();
        jcbIva.addItem(TEXT_IVA_SELECTION);
        jcbIva.addItem(TEXT_IVA_21);
        jcbIva.addItem(TEXT_IVA_105);
        jcbIva.addItem(TEXT_IVA_00);

        jcbProveedor.removeActionListener(proveedorComboActionListener);
        jcbProveedor.removeAllItems();
        List<Proveedor> listaProveedores = catalogos.proveedores();
        ProveedorItem proveedorItem = new ProveedorItem(0, "Seleccionar Proveedor");
        jcbProveedor.addItem(proveedorItem);

        for (Proveedor proveedorBucle : listaProveedores) {
            String nombreProveedor = proveedorBucle.getRazonSocial();
            proveedorItem = new ProveedorItem(proveedorBucle.getIdProveedor(), nombreProveedor);
            jcbProveedor.addItem(proveedorItem);
        }
        jcbProveedor.addActionListener(proveedorComboActionListener);
        jcbEstado.setSelectedItem(TEXT_ESTADO_ACTIVO);
        selectorProveedorEditor.mostrarProveedor(null, "");
    }

    private void onProveedorSeleccionado() {
        proveedor = obtenerProveedorSeleccionado();
        reflejarProveedorEditor();
    }

    /** Reorganiza solo la vista: conserva los componentes y los eventos originales. */
    private void configurarVistaListado() {
        lbProveedores.setText("Gestión de productos");
        EstiloHibrido.tituloPrincipal(lbProveedores);
        panelHadear.removeAll();
        panelHadear.setLayout(new BorderLayout());
        panelHadear.add(lbProveedores, BorderLayout.WEST);
        panelHadear.setOpaque(false);

        btnNuevo.setText("Nuevo producto");
        btnImprimir.setText("Imprimir ficha");
        btnImprimirLista.setText("Imprimir listado");
        btnEliminar.setText("Desactivar");
        btnGuardar.setText("Guardar");
        EstiloHibrido.botonesPrimarios(btnNuevo, btnGuardar);
        EstiloHibrido.botonesSutiles(btnLimpiarBusqueda, btnLimpiar);
        EstiloHibrido.botonesSecundarios(btnCancelar, btnPromocion);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", btnNuevo);
        EstiloHibrido.iconosBoton("guardar_usuario.svg", btnGuardar);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", btnLimpiarBusqueda, btnLimpiar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", btnCancelar);
        EstiloHibrido.estilizarAccionOperacion(btnEditar, "editar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(btnPromocionar, "promocion_producto.svg");
        EstiloHibrido.estilizarAccionOperacion(btnImprimir, "imprimir_recibo.svg");
        EstiloHibrido.estilizarAccionOperacion(btnImprimirLista, "imprimir_recibo.svg");
        EstiloHibrido.botonesPeligro(btnEliminar);
        EstiloHibrido.iconosBoton("desactivar_usuario.svg", btnEliminar);
        EstiloHibrido.alturaAcciones(btnNuevo, btnEditar, btnPromocionar, btnEliminar,
                btnImprimir, btnImprimirLista, btnLimpiarBusqueda,
                btnGuardar, btnCancelar, btnLimpiar, btnPromocion);
        txtBusqueda.putClientProperty("JTextField.placeholderText", "Código o nombre del producto");
        panelBotones.removeAll();
        panelBotones.setLayout(new MigLayout("insets 0, fillx, wrap 1, gapy 8", "[grow,fill]"));
        panelBotones.setOpaque(false);
        JPanel busqueda = new JPanel(new MigLayout("insets 0 0 0 8, fillx, gapx 8", "[][0:pref,grow,fill][][]"));
        busqueda.setOpaque(false);
        lbUsuarioBusqueda.setText("Buscar producto:");
        busqueda.add(lbUsuarioBusqueda);
        busqueda.add(txtBusqueda, "growx, hmin 34, wmin 0");
        busqueda.add(btnLimpiarBusqueda, "h 34!");
        busqueda.add(btnNuevo);
        panelBotones.add(busqueda, "growx");

        JPanel filtros = new JPanel(new MigLayout("insets 0, gapx 8",
                "[][90:150:150,fill][][100:190:190,fill][][120:210:210,fill]"));
        filtros.setOpaque(false);
        filtros.add(new JLabel("Estado:"));
        filtros.add(jcbEstadoProducto, "h 34!");
        filtros.add(new JLabel("Rubro:"));
        filtros.add(filtroRubro, "h 34!");
        filtros.add(new JLabel("Proveedor:"));
        filtros.add(filtroProveedor, "h 34!, wmin 0");
        panelBotones.add(filtros, "growx");
        JPanel acciones = EstiloHibrido.filaAcciones();
        EstiloHibrido.estilizarAccionOperacion(btnVerFicha, "ver_recibo.svg");
        btnVerFicha.addActionListener(e -> verFichaProducto());
        for (JButton boton : new JButton[]{btnVerFicha, btnEditar, btnPromocionar, btnEliminar, btnImprimir, btnImprimirLista}) {
            dimensionAccionProducto(boton);
            acciones.add(boton);
        }
        dimensionAccionProducto(btnNuevo);
        panelBotones.add(acciones, "growx");

        jpListaProductos.removeAll();
        jpListaProductos.setLayout(new BorderLayout(0, 8));
        jpListaProductos.setOpaque(false);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        // El viewport opaco y el repintado normal evitan restos de texto
        // que pueden quedar al cambiar el sorter dentro de una capa recortada.
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(null);
        jpListaProductos.add(scroll, BorderLayout.CENTER);
        jpListaProductos.add(panelPaginacionProductos, BorderLayout.SOUTH);
        panelPaginacionProductos.setOpaque(false);
        removeAll();
        setLayout(new MigLayout("insets 12 16, fill, wrap 1, gapy 10",
                "[grow,fill]", "[][][grow,fill]"));
        add(panelHadear, "growx, hidemode 3");
        add(panelBotones, "growx, hidemode 3");
        add(jpDatosProducto, "grow, hidemode 3, cell 0 2");
        add(jpListaProductos, "grow, hidemode 3, cell 0 2");
        btnPromocionar.addActionListener(e -> promocionarSeleccionado());
        btnLimpiarBusqueda.setToolTipText("Limpiar la búsqueda y restablecer todos los filtros");
        btnLimpiarBusqueda.addActionListener(e -> {
            restableciendoFiltros = true;
            try {
                jcbEstadoProducto.setSelectedItem("Activos");
                filtroRubro.setSelectedIndex(0);
                filtroProveedor.setSelectedIndex(0);
                if (paginacionProductos != null) paginacionProductos.limpiarBusqueda();
            } finally { restableciendoFiltros = false; }
            cargarProductosEnTabla();
            txtBusqueda.requestFocusInWindow();
        });
    }

    /** Editor de dos columnas y tarjetas, sin alterar las acciones de guardado. */
    private void configurarEditorProducto() {
        jpDatosProducto.removeAll();
        jpDatosProducto.setLayout(new BorderLayout());
        jpDatosProducto.setMinimumSize(new java.awt.Dimension(0, 0));
        jpDatosProducto.setOpaque(false);
        JPanel contenido = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 8", "[0:pref,grow,fill]"));
        contenido.setOpaque(false);
        lbCodigo.setText("Código: *");
        lbNombre.setText("Nombre: *");
        lbEstado.setText("Estado: *");
        lbRubro.setText("Rubro: *");
        lbUnidadDeMedida.setText("Unidad de medida:");
        lbDescripcion.setText("Descripción breve:");
        lbPrecios.setText("Precio de costo: *");
        lbIva.setText("IVA: *");
        lbDescuento.setText("Descuento (%):");
        lbProveedor.setText("Proveedor: *");
        lbCodigo1.setText("Stock inicial: *");
        lbCodigo2.setText("Stock mínimo: *");

        JPanel identificacion = tarjetaEditor("Datos del producto");
        agregarCampoEditor(identificacion, lbCodigo, txtCodigo);
        agregarCampoEditor(identificacion, lbNombre, txtNombre);
        agregarCampoEditor(identificacion, lbEstado, jcbEstado);
        agregarCampoEditor(identificacion, lbRubro, jcbRubro);
        agregarCampoEditor(identificacion, lbUnidadDeMedida, jcbUMedida);
        JPanel descripcion = agregarCampoEditor(identificacion, lbDescripcion, txtDescripcion);
        ((MigLayout) identificacion.getLayout()).setComponentConstraints(descripcion, "newline, span 3, growx, wmin 0");
        contenido.add(identificacion, "growx");

        JPanel comercial = tarjetaEditor("Precio y proveedor");
        agregarCampoEditor(comercial, lbPrecios, txtPrecio, "wmax 190");
        agregarCampoEditor(comercial, lbIva, jcbIva, "wmax 190");
        agregarCampoEditor(comercial, lbDescuento, txtDescuento, "wmax 160");
        JPanel promocion = new JPanel(new MigLayout("insets 0, fillx", "[grow]"));
        promocion.setOpaque(false);
        EstiloHibrido.estilizarAccionOperacion(btnPromocion, "promocion_producto.svg");
        btnPromocion.setText("Configurar promoción");
        dimensionAccionEditor(btnPromocion);
        promocion.add(btnPromocion, "alignx left, h " + EstiloHibrido.ALTO_BOTON_ACCION + "!");
        JPanel celdaProveedor = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 1", "[0:pref,grow,fill]"));
        celdaProveedor.setOpaque(false);
        celdaProveedor.add(lbProveedor);
        celdaProveedor.add(selectorProveedorEditor, "growx, h " + EstiloHibrido.ALTO_BOTON_ACCION + "!, wmin 0");
        comercial.add(celdaProveedor, "span 2, growx, wmin 0");
        agregarCampoEditor(comercial, new JLabel("Promoción:"), promocion);
        selectorProveedorEditor.addPropertyChangeListener("titular", e -> {
            Integer id = selectorProveedorEditor.idSeleccionado();
            seleccionarProveedorEnCombo(id);
            reflejarProveedorEditor();
        });
        contenido.add(comercial, "growx");

        JPanel inventario = tarjetaEditor("Inventario");
        agregarCampoEditor(inventario, lbCodigo1, txtStockInicial, "wmax 160");
        agregarCampoEditor(inventario, lbCodigo2, txtStockMinimo, "wmax 160");
        contenido.add(inventario, "growx");

        btnLimpiar.setText("Limpiar campos");
        EstiloHibrido.botonesSutiles(btnLimpiar);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", btnLimpiar);
        EstiloHibrido.estilizarAccionOperacion(btnCancelar, "cancelar_usuario.svg");
        EstiloHibrido.botonesPrimarios(btnGuardar);
        dimensionAccionEditor(btnLimpiar);
        dimensionAccionEditor(btnCancelar);
        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(btnLimpiar);
        acciones.add(btnCancelar);
        acciones.add(btnGuardar);
        // Las acciones permanecen visibles aun en monitores de menor altura.
        jpDatosProducto.add(acciones, BorderLayout.SOUTH);
        // Solo el contenido se desplaza si el monitor realmente lo requiere.
        JPanel superior = new JPanel(new BorderLayout());
        superior.setOpaque(false);
        superior.add(contenido, BorderLayout.NORTH);
        scrollEditorProducto = new JScrollPane(superior);
        scrollEditorProducto.setBorder(BorderFactory.createEmptyBorder());
        scrollEditorProducto.setViewportBorder(null);
        scrollEditorProducto.setOpaque(false);
        scrollEditorProducto.getViewport().setOpaque(false);
        scrollEditorProducto.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollEditorProducto.getVerticalScrollBar().setUnitIncrement(24);
        jpDatosProducto.add(scrollEditorProducto, BorderLayout.CENTER);
    }

    static JPanel tarjetaEditor(String titulo) {
        JPanel tarjeta = new JPanel(new MigLayout("insets 8 12, fillx, wrap 3, gapx 14, gapy 8",
                "[0:pref,grow,fill,sg editor][0:pref,grow,fill,sg editor][0:pref,grow,fill,sg editor]"));
        tarjeta.putClientProperty("FlatLaf.styleClass", "tarjeta");
        // Evitar sumar el margen del borde de tarjeta a los insets de MigLayout.
        tarjeta.putClientProperty("FlatLaf.style", "border: 0,0,0,0");
        JLabel encabezado = new JLabel(titulo);
        encabezado.setFont(encabezado.getFont().deriveFont(java.awt.Font.BOLD));
        tarjeta.add(encabezado, "span 3, growx, wrap");
        return tarjeta;
    }

    private static JPanel agregarCampoEditor(JPanel tarjeta, JLabel rotulo, JComponent entrada, String... ancho) {
        JPanel celda = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 1", "[0:pref,grow,fill]"));
        celda.setOpaque(false);
        rotulo.setLabelFor(entrada);
        celda.add(rotulo);
        entrada.setMinimumSize(new java.awt.Dimension(0, 0));
        String limite = ancho.length == 0 ? "" : ", " + ancho[0];
        celda.add(entrada, "growx, alignx left, h " + EstiloHibrido.ALTO_BOTON_ACCION + "!, wmin 0" + limite);
        tarjeta.add(celda, "growx, wmin 0");
        return celda;
    }

    private void presentarEditorProducto() {
        lbProveedores.setText(editandoProducto ? "Editar producto" : "Nuevo producto");
        btnGuardar.setText(editandoProducto ? "Guardar cambios" : "Crear producto");
        EstiloHibrido.iconosBoton(editandoProducto ? "guardar_usuario.svg" : "nuevo_usuario.svg", btnGuardar);
        dimensionAccionEditor(btnGuardar);
        btnLimpiar.setText(editandoProducto ? "Restablecer campos" : "Limpiar campos");
        dimensionAccionEditor(btnLimpiar);
        btnPromocion.setEnabled(permisoGuardar);
        lbCodigo1.setText(editandoProducto ? "Stock actual:" : "Stock inicial: *");
        reflejarProveedorEditor();
        if (scrollEditorProducto != null) scrollEditorProducto.getVerticalScrollBar().setValue(0);
        revalidate();
        repaint();
    }

    private void reflejarProveedorEditor() {
        ProveedorItem item = (ProveedorItem) jcbProveedor.getSelectedItem();
        selectorProveedorEditor.mostrarProveedor(item == null ? null : item.getIdProveedor(),
                item == null ? "" : item.toString());
    }

    private void dimensionAccionEditor(JButton boton) {
        dimensionAccionProducto(boton);
        java.awt.Dimension medida = boton.getPreferredSize();
        medida.height = com.formdev.flatlaf.util.UIScale.scale(28);
        boton.setPreferredSize(medida);
        boton.setMinimumSize(medida);
        boton.putClientProperty(com.formdev.flatlaf.FlatClientProperties.MINIMUM_HEIGHT, 28);
    }

    private void dimensionAccionProducto(JButton boton) {
        // Medir el texto completo incluso cuando cambian el icono, el tema
        // o el estado habilitado. No reutilizar una medida impuesta por el .form.
        boton.setPreferredSize(null);
        boton.setMinimumSize(null);
        boton.setMaximumSize(null);
        java.awt.Dimension ui = boton.getUI().getPreferredSize(boton);
        java.awt.FontMetrics fm = boton.getFontMetrics(boton.getFont());
        int texto = fm.stringWidth(boton.getText());
        if (boton == btnEliminar) texto = Math.max(texto,
                Math.max(fm.stringWidth("Desactivar"), fm.stringWidth("Reactivar")));
        int icono = boton.getIcon() == null ? 0 : boton.getIcon().getIconWidth() + boton.getIconTextGap();
        java.awt.Insets insets = boton.getInsets();
        int ancho = Math.max(ui == null ? 0 : ui.width,
                texto + icono + insets.left + insets.right + com.formdev.flatlaf.util.UIScale.scale(20));
        int alto = com.formdev.flatlaf.util.UIScale.scale(EstiloHibrido.ALTO_BOTON_ACCION);
        java.awt.Dimension medida = new java.awt.Dimension(ancho, alto);
        boton.setPreferredSize(medida);
        boton.setMinimumSize(medida);
    }

    private void cargarFiltrosListado(CatalogosProducto catalogos) {
        filtroRubro.removeAllItems();
        filtroProveedor.removeAllItems();
        filtroRubro.addItem("Todos los rubros");
        List<String> rubros = catalogos.rubros();
        if (rubros != null) rubros.stream().filter(java.util.Objects::nonNull)
                .map(String::trim).filter(v -> !v.isEmpty()).distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER).forEach(filtroRubro::addItem);
        filtroProveedor.addItem(new ProveedorItem(null, "Todos los proveedores"));
        filtroProveedor.addItem(new ProveedorItem(0, "Sin proveedor"));
        for (Proveedor p : catalogos.proveedores()) {
            if (p.getIdProveedor() == null) continue;
            String nombre = java.util.Objects.toString(p.getRazonSocial(), "").trim();
            if (nombre.isEmpty()) nombre = "Proveedor " + p.getIdProveedor();
            filtroProveedor.addItem(new ProveedorItem(p.getIdProveedor(), nombre));
        }
    }

    private void configurarRenderizadoresListado() {
        EstiloHibrido.tablaClientes(tableProductos, 10);
        tableProductos.getColumnModel().getColumn(0).setCellRenderer(
                new veterinaria.vista.table.TableGradientCheckBoxRenderer());
        for (int col : new int[]{11, 12}) {
            int vista = tableProductos.convertColumnIndexToView(col);
            tableProductos.getColumnModel().getColumn(vista).setCellRenderer(
                    new veterinaria.vista.table.TableGradientCell());
        }
    }

    private void distribuirColumnasProductos() {
        var cm = tableProductos.getColumnModel();
        if (cm.getColumnCount() != 13) return;
        int disponible = scroll.getViewport().getWidth();
        if (disponible <= 0) return;

        // Las columnas de texto aprovechan el ancho disponible y envuelven su contenido.
        int[] base = {90, 0, 65, 150, 95, 0, 0, 112, 84, 65, 71, 120, 0};
        int[] peso = {0, 0, 0, 5, 2, 0, 0, 2, 1, 0, 0, 2, 0};
        for (int i = 0; i < base.length; i++) base[i] = com.formdev.flatlaf.util.UIScale.scale(base[i]);
        int totalBase = java.util.Arrays.stream(base).sum();
        int totalPeso = java.util.Arrays.stream(peso).sum();
        int acumulado = 0;
        int pesoAcumulado = 0;
        int anterior = 0;
        for (int i = 0; i < cm.getColumnCount(); i++) {
            var columna = cm.getColumn(i);
            int m = columna.getModelIndex();
            acumulado += base[m];
            pesoAcumulado += peso[m];
            int limite = disponible < totalBase
                    ? (int) ((long) acumulado * disponible / totalBase)
                    : acumulado + (int) ((long) pesoAcumulado * (disponible - totalBase) / totalPeso);
            int ancho = limite - anterior;
            anterior = limite;
            columna.setMinWidth(0);
            columna.setMaxWidth(base[m] == 0 ? 0 : Integer.MAX_VALUE);
            columna.setPreferredWidth(ancho);
            columna.setWidth(ancho);
        }
    }

    private static String promocionListado(Producto p) {
        if (!p.isPromocionActiva()) return p.getPromocionInicio() == null && p.getPromocionFin() == null
                ? "Sin promoción" : "Desactivada";
        java.time.LocalDate hoy = java.time.LocalDate.now();
        String estado = p.getPromocionInicio() == null || p.getPromocionFin() == null
                || p.getPromocionInicio().isAfter(p.getPromocionFin()) ? "Vigencia incompleta"
                : hoy.isBefore(p.getPromocionInicio()) ? "Programada"
                : hoy.isAfter(p.getPromocionFin()) ? "Vencida" : "Vigente";
        return java.util.Objects.toString(p.getDescuento(), "0") + " % — " + estado;
    }

    private static String vigenciaListado(Producto p) {
        if (p.getPromocionInicio() == null && p.getPromocionFin() == null) return "—";
        var f = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        return (p.getPromocionInicio() == null ? "Sin inicio" : p.getPromocionInicio().format(f))
                + " al " + (p.getPromocionFin() == null ? "Sin fin" : p.getPromocionFin().format(f));
    }

    private void verFichaProducto() {
        Producto producto = obtenerProductoSeleccionadoDesdeTabla();
        if (producto == null) return;
        int filaVista = operarTablas.comprobarElementoSeleccionado(tableProductos);
        if (filaVista < 0) return;
        int fila = tableProductos.convertRowIndexToModel(filaVista);
        var moneda = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("es-AR"));
        JPanel ficha = new JPanel(new MigLayout("insets 14 16, fillx, wrap 1, gapy 10", "[0:pref,grow,fill]"));
        JTextArea nombre = textoFichaProducto(producto.getNombre());
        nombre.setFont(nombre.getFont().deriveFont(java.awt.Font.BOLD, 23f));
        ficha.add(nombre, "growx, wmin 0");
        ficha.add(new JLabel("Código: " + java.util.Objects.toString(producto.getCodigo(), "—")), "gapbottom 4");

        JPanel inventario = tarjetaEditor("Disponibilidad");
        Integer stockActual = producto.getStock();
        int minimo = java.util.Objects.requireNonNullElse(producto.getStockMinimo(), 0);
        JPanel disponibilidad = celdaFichaProducto("Stock actual", stockActual, true);
        if (stockActual != null) {
            String variante = stockActual <= 0 ? "error" : stockActual <= minimo ? "warning" : "ok";
            java.awt.Color fondo = UIManager.getColor("App.status." + variante + ".background");
            java.awt.Color texto = UIManager.getColor("App.status." + variante + ".foreground");
            if (fondo != null) disponibilidad.setBackground(fondo);
            if (texto != null) {
                for (java.awt.Component componente : disponibilidad.getComponents()) {
                    componente.setForeground(texto);
                }
            }
        }
        inventario.add(disponibilidad, "grow, wmin 0");
        datoFicha(inventario, "Stock mínimo", producto.getStockMinimo(), true);
        datoFicha(inventario, "Unidad de medida", producto.getUmedida(), false);
        ficha.add(inventario);

        JPanel datos = tarjetaEditor("Datos del producto");
        datoFicha(datos, "Rubro", producto.getRubro(), false);
        datoFicha(datos, "Estado comercial", producto.getEstado(), false);
        datos.add(celdaFichaProducto("Proveedor", producto.getProveedor() == null
                ? null : producto.getProveedor().getRazonSocial(), false), "newline, span 3, growx, wmin 0");
        JPanel descripcion = celdaFichaProducto("Descripción", producto.getDescripcion(), false);
        datos.add(descripcion, "span 3, growx, wmin 0");
        ficha.add(datos);

        JPanel precios = tarjetaEditor("Precios y promoción");
        Double costo = producto.getPrecioCosto();
        datoFicha(precios, "Precio de costo", costo == null ? null : moneda.format(costo), true);
        datoFicha(precios, "Precio de venta", modeloProductos.getValueAt(fila, 7), true);
        datoFicha(precios, "IVA", producto.getIva(), false);
        datoFicha(precios, "Promoción", promocionListado(producto), false);
        precios.add(celdaFichaProducto("Vigencia", vigenciaListado(producto), false), "span 2, grow, wmin 0");
        ficha.add(precios);

        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(this), "Ficha de producto",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JButton cerrar = new JButton("Cerrar");
        EstiloHibrido.botonesPrimarios(cerrar);
        EstiloHibrido.alturaAcciones(cerrar);
        cerrar.addActionListener(e -> dialogo.dispose());
        dialogo.getRootPane().setDefaultButton(cerrar);
        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(cerrar);

        JPanel contenido = new JPanel(new BorderLayout());
        contenido.setOpaque(false);
        contenido.add(ficha, BorderLayout.NORTH);
        JScrollPane desplazamiento = new JScrollPane(contenido);
        desplazamiento.setBorder(BorderFactory.createEmptyBorder());
        desplazamiento.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        desplazamiento.getVerticalScrollBar().setUnitIncrement(16);
        dialogo.add(desplazamiento, BorderLayout.CENTER);
        dialogo.add(acciones, BorderLayout.SOUTH);

        var area = EstiloHibrido.areaUtilDialogo(dialogo);
        int ancho = Math.min(com.formdev.flatlaf.util.UIScale.scale(760), area.width - 32);
        int altoMaximo = area.height - 40;
        dialogo.pack();
        dialogo.setSize(ancho, Math.min(altoMaximo, com.formdev.flatlaf.util.UIScale.scale(550)));
        dialogo.validate();
        int alto = contenido.getPreferredSize().height + acciones.getPreferredSize().height
                + dialogo.getInsets().top + dialogo.getInsets().bottom + 8;
        dialogo.setSize(ancho, Math.min(altoMaximo, alto));
        EstiloHibrido.centrarDialogo(dialogo);
        dialogo.setVisible(true);
    }

    private static void datoFicha(JPanel bloque, String titulo, Object valor, boolean destacado) {
        bloque.add(celdaFichaProducto(titulo, valor, destacado), "grow, wmin 0");
    }

    static JPanel celdaFichaProducto(String titulo, Object valor, boolean destacado) {
        JPanel celda = new JPanel(new MigLayout("insets 5 8, wrap 1, gapy 2, aligny top", "[0:pref,grow,fill]"));
        celda.setBackground(UIManager.getColor("Panel.background"));
        celda.add(new JLabel(titulo));
        String texto = java.util.Objects.toString(valor, "").trim();
        JTextArea dato = textoFichaProducto(texto.isEmpty() ? "—" : texto);
        if (destacado) dato.setFont(dato.getFont().deriveFont(java.awt.Font.BOLD, 19f));
        celda.add(dato, "growx, wmin 0");
        return celda;
    }

    static JTextArea textoFichaProducto(String valor) {
        JTextArea texto = new JTextArea(java.util.Objects.toString(valor, ""), 1, 1);
        texto.setEditable(false);
        texto.setFocusable(false);
        texto.setOpaque(false);
        texto.setBorder(BorderFactory.createEmptyBorder());
        texto.setLineWrap(true);
        texto.setWrapStyleWord(true);
        texto.setFont(UIManager.getFont("Label.font"));
        return texto;
    }

    private void promocionarSeleccionado() {
        if (sesion == null || !sesion.puede("FormProducto.EDITAR") || !sesion.puede("FormProducto.GUARDAR")) return;
        Producto seleccionado = obtenerProductoSeleccionadoDesdeTabla();
        if (seleccionado == null) return;
        JCheckBox activar = new JCheckBox("Aplicar automáticamente en Caja", seleccionado.isPromocionActiva());
        JTextField descuento = new JTextField(java.util.Objects.toString(seleccionado.getDescuento(), ""), 10);
        descuento.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                SwingUtilities.invokeLater(descuento::selectAll);
            }
        });
        com.toedter.calendar.JDateChooser desde = new com.toedter.calendar.JDateChooser();
        com.toedter.calendar.JDateChooser hasta = new com.toedter.calendar.JDateChooser();
        desde.setDateFormatString("dd/MM/yyyy"); hasta.setDateFormatString("dd/MM/yyyy");
        var zona = java.time.ZoneId.systemDefault();
        if (seleccionado.getPromocionInicio() != null)
            desde.setDate(java.util.Date.from(seleccionado.getPromocionInicio().atStartOfDay(zona).toInstant()));
        if (seleccionado.getPromocionFin() != null)
            hasta.setDate(java.util.Date.from(seleccionado.getPromocionFin().atStartOfDay(zona).toInstant()));
        veterinaria.util.ui.DateChooserThemeSupport.estiloInforme(desde);
        veterinaria.util.ui.DateChooserThemeSupport.estiloInforme(hasta);
        JPanel panel = new JPanel(new MigLayout("insets 8, fillx, wrap 2, gapy 12", "[][160:230,grow,fill]"));
        panel.add(new JLabel(seleccionado.getNombre()), "span, wrap");
        panel.add(activar, "span, wrap");
        panel.add(new JLabel("Descuento (%):")); panel.add(descuento, "hmin 34");
        panel.add(new JLabel("Desde:")); panel.add(desde, "hmin 34");
        panel.add(new JLabel("Hasta:")); panel.add(hasta, "hmin 34");
        while (JOptionPane.showConfirmDialog(this, panel, "Promoción del producto",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                java.time.LocalDate i = desde.getDate() == null ? null : desde.getDate().toInstant().atZone(zona).toLocalDate();
                java.time.LocalDate f = hasta.getDate() == null ? null : hasta.getDate().toInstant().atZone(zona).toLocalDate();
                if (operandoProducto.actualizarPromocion(seleccionado.getIdProducto(), descuento.getText(),
                        activar.isSelected(), i, f)) {
                    cargarProductosEnTabla();
                    JOptionPane.showMessageDialog(this, "Promoción actualizada correctamente.");
                    return;
                }
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Promoción", JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private void cargarProductosEnTabla() {
        if (restableciendoFiltros) return;
        String filtroEstado = obtenerFiltroEstadoProductoSeleccionado();
        String rubro = filtroRubro.getSelectedIndex() > 0 ? (String) filtroRubro.getSelectedItem() : null;
        ProveedorItem filtro = (ProveedorItem) filtroProveedor.getSelectedItem();
        Integer idProveedor = filtro == null ? null : filtro.getIdProveedor();
        if (catalogosPendientes && consultaCatalogos == null) cargarCatalogosListado();

        var anterior = consultaProductos;
        consultaProductos = null;
        if (anterior != null) anterior.cancel(true);
        cargandoProductos = true;
        paginacionProductos.limpiarSeleccion();
        actualizarAccionesListado();
        mensajeCarga.setText("Cargando productos…");
        tarjetasPaginacion.show(panelPaginacionProductos, "estado");

        consultaProductos = new SwingWorker<>() {
            @Override
            protected List<Producto> doInBackground() {
                List<Producto> productos = operandoProducto.buscarProductosPorEstado(filtroEstado);
                if (productos == null) productos = List.of();
                if (rubro != null) {
                    productos = productos.stream().filter(p -> p.getRubro() != null
                            && p.getRubro().trim().equalsIgnoreCase(rubro)).toList();
                }
                if (idProveedor != null) {
                    productos = productos.stream().filter(p -> idProveedor == 0 ? p.getProveedor() == null
                            : p.getProveedor() != null && idProveedor.equals(p.getProveedor().getIdProveedor())).toList();
                }
                return productos;
            }

            @Override
            protected void done() {
                if (this != consultaProductos || isCancelled()) return;
                consultaProductos = null;
                try {
                    List<Producto> productos = get();
                    cargandoProductos = false;
                    mostrarProductos(productos);
                    tarjetasPaginacion.show(panelPaginacionProductos, "paginas");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    mostrarErrorCargaProductos(ex);
                } catch (java.util.concurrent.ExecutionException ex) {
                    mostrarErrorCargaProductos(ex);
                } finally {
                    actualizarAccionesListado();
                }
            }
        };
        consultaProductos.execute();
    }

    private void cargarCatalogosListado() {
        filtroRubro.setEnabled(false);
        filtroProveedor.setEnabled(false);
        consultaCatalogos = new SwingWorker<>() {
            @Override
            protected CatalogosProducto doInBackground() {
                return consultarCatalogosProducto();
            }

            @Override
            protected void done() {
                consultaCatalogos = null;
                restableciendoFiltros = true;
                try {
                    CatalogosProducto catalogos = get();
                    cargarCombosBoxs(catalogos);
                    cargarFiltrosListado(catalogos);
                    catalogosPendientes = false;
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException ex) {
                    veterinaria.util.AppLog.error(FormProducto.class, "Error al cargar filtros de productos", ex);
                } finally {
                    restableciendoFiltros = false;
                    filtroRubro.setEnabled(!catalogosPendientes);
                    filtroProveedor.setEnabled(!catalogosPendientes);
                    actualizarAccionesListado();
                }
            }
        };
        consultaCatalogos.execute();
    }

    private void mostrarErrorCargaProductos(Exception ex) {
        veterinaria.util.AppLog.error(FormProducto.class, "Error al cargar el listado de productos", ex);
        cargandoProductos = false;
        mostrarProductos(List.of());
        mensajeCarga.setText("No se pudieron cargar los productos. Cambiá un filtro o usá Limpiar para reintentar.");
    }

    private void inicializarModeloProductos() {
        // Configuración del formateador numérico para Argentina ($ 2.000,00)
        java.text.DecimalFormatSymbols simbolos = new java.text.DecimalFormatSymbols(new java.util.Locale("es", "AR"));
        simbolos.setGroupingSeparator('.');
        simbolos.setDecimalSeparator(',');

        java.text.DecimalFormat formateador = new java.text.DecimalFormat();
        formateador.setDecimalFormatSymbols(simbolos);
        formateador.applyPattern("$ #,##0.00");
        formateador.setGroupingUsed(true);

        String[] columnas = {
            "Seleccionar", "ID", "Código", "Nombre", "Rubro", "Descripción", "Precio Costo", "Precio Venta", "Unidad de Medida", "Stock Actual", "Estado", "Promoción", "Vigencia"
        };

        modeloProductos = operarTablas.configurarTablaGenerica(tableProductos, columnas, (productoBucle, columnIndex) -> {
            if (productoBucle == null) {
                return null;
            }

            switch (columnIndex) {
                case 1:
                    return productoBucle.getIdProducto();
                case 2:
                    return productoBucle.getCodigo();
                case 3:
                    return productoBucle.getNombre();
                case 4:
                    return productoBucle.getRubro();
                case 5:
                    return productoBucle.getDescripcion();
                case 6:
                    return formateador.format(java.util.Objects.requireNonNullElse(productoBucle.getPrecioCosto(), 0.0));
                case 7:
                    return formateador.format(precioListado(productoBucle));
                case 8:
                    return java.util.Objects.toString(productoBucle.getUmedida(), "");
                case 9:
                    return java.util.Objects.requireNonNullElse(productoBucle.getStock(), 0);
                case 10:
                    return productoBucle.getEstado();
                case 11:
                    return promocionListado(productoBucle);
                case 12:
                    return vigenciaListado(productoBucle);
                default:
                    return null;
            }
        });

        modeloProductos.setNotificarSeleccionPorCelda(true);
        operarTablas.ocultarColumnaId(tableProductos, 1);
        // Estado al final, manteniendo los índices originales del modelo y los reportes.
        tableProductos.moveColumn(tableProductos.convertColumnIndexToView(10),
                tableProductos.getColumnCount() - 1);
        tableProductos.getColumnModel().getColumn(tableProductos.convertColumnIndexToView(8)).setHeaderValue("Unidad");
        tableProductos.getColumnModel().getColumn(tableProductos.convertColumnIndexToView(9)).setHeaderValue("Stock");
    }

    private static double precioListado(Producto productoBucle) {
        Double precioVentaMostrar = productoBucle.getPrecio();
        if (precioVentaMostrar == null && productoBucle.getPrecioCosto() != null) {
            double costo = productoBucle.getPrecioCosto();
            double iva = 21.0;
            try {
                if (productoBucle.getIva() != null) {
                    String ivaLimpio = productoBucle.getIva().replaceAll("[^0-9.]", "");
                    if (!ivaLimpio.isEmpty()) {
                        iva = Double.parseDouble(ivaLimpio);
                    }
                }
            } catch (Exception e) {
                iva = 0.0;
            }
            precioVentaMostrar = Math.round((costo * (1 + (iva / 100))) * 100.0) / 100.0;
        } else if (precioVentaMostrar == null) {
            precioVentaMostrar = 0.0;
        }
        return precioVentaMostrar;
    }

    private void mostrarProductos(List<Producto> productos) {
        modeloProductos.cargarDatos(productos);
        distribuirColumnasProductos();
        if (paginacionProductos != null) {
            paginacionProductos.actualizar();
        }

        btnEditar.setEnabled(false);
        btnEliminar.setEnabled(false);
        btnImprimir.setEnabled(false);
        actualizarTabla();
        actualizarAccionesListado();
    }

    private void actualizarTabla() {
        // ModeloTablaGenerico ya garantiza una sola casilla seleccionada.
        // No agregar otro TableModelListener: fireTableDataChanged() utiliza
        // firstRow=0 y lastRow=Integer.MAX_VALUE, no una fila seleccionada.
        listenerSeleccionUnicaInstalado = true;
    }

    private void limpiarCamposFormulario() {
        promocionActivaFormulario = false;
        promocionInicioFormulario = null;
        promocionFinFormulario = null;
        txtDescuento.putClientProperty("JComponent.outline", null);
        txtCodigo.setText("");
        txtCodigo.setEnabled(true);
        txtNombre.setText("");
        txtDescripcion.setText("");
        txtPrecio.setText("");
        txtDescuento.setText("0");
        txtStockInicial.setText("0");
        txtStockMinimo.setText("0");
        proveedor = new Proveedor();
        producto = new Producto();
        btnImprimir.setEnabled(false);
        tableProductos.clearSelection();
        cargarCombosBoxs();
    }

    private void normalizarCamposProducto() {
        txtCodigo.setText(txtCodigo.getText().trim());
        txtNombre.setText(txtNombre.getText().trim());
        txtDescripcion.setText(txtDescripcion.getText().trim());
        txtPrecio.setText(txtPrecio.getText().trim().replace(",", "."));
        txtDescuento.setText(txtDescuento.getText().trim().replace(",", "."));
        txtStockInicial.setText(txtStockInicial.getText().trim());
        txtStockMinimo.setText(txtStockMinimo.getText().trim());
    }

    private String valorCombo(javax.swing.JComboBox<?> combo) {
        Object item = combo.getSelectedItem();
        return item != null ? item.toString().trim() : "";
    }

    private Proveedor obtenerProveedorSeleccionado() {
        Object selProv = jcbProveedor.getSelectedItem();
        if (selProv instanceof ProveedorItem) {
            ProveedorItem pi = (ProveedorItem) selProv;
            if (pi.getIdProveedor() != null && pi.getIdProveedor() != 0) {
                return operandoProveedor.buscarProveedorPorId(pi.getIdProveedor());
            }
        }
        return null;
    }

    private void seleccionarProveedorEnCombo(Integer idProveedor) {
        if (idProveedor == null) {
            jcbProveedor.setSelectedIndex(0);
            return;
        }
        for (int i = 0; i < jcbProveedor.getItemCount(); i++) {
            ProveedorItem item = jcbProveedor.getItemAt(i);
            if (item != null && idProveedor.equals(item.getIdProveedor())) {
                jcbProveedor.setSelectedIndex(i);
                return;
            }
        }
        jcbProveedor.setSelectedIndex(0);
    }

    private Producto construirProductoDesdeFormulario() {
        Producto p = new Producto();

        // Recuperar ID si estamos editando
        if (this.producto != null && this.producto.getIdProducto() != null) {
            p.setIdProducto(this.producto.getIdProducto());
        }

        p.setCodigo(txtCodigo.getText().trim());
        p.setNombre(txtNombre.getText().trim());
        p.setRubro(valorCombo(jcbRubro));
        p.setDescripcion(txtDescripcion.getText().trim());

        try {
            // 1. Lo que ingresas en pantalla se guarda como Precio Costo
            p.setPrecioCosto(parseDoublePrecio(txtPrecio.getText()));
        } catch (Exception ex) {
            p.setPrecioCosto(0.0);
        }

        p.setIva(valorCombo(jcbIva));
        p.setDescuento(obtenerDescuentoParaPersistencia());
        p.setPromocionActiva(promocionActivaFormulario);
        p.setPromocionInicio(promocionInicioFormulario);
        p.setPromocionFin(promocionFinFormulario);
        p.setUmedida(valorCombo(jcbUMedida));
        p.setProveedor(obtenerProveedorSeleccionado());
        p.setEstado(valorCombo(jcbEstado));

        try {
            p.setStock(Integer.valueOf(txtStockInicial.getText().trim()));
        } catch (Exception ex) {
            p.setStock(0);
        }
        try {
            p.setStockMinimo(Integer.valueOf(txtStockMinimo.getText().trim()));
        } catch (Exception ex) {
            p.setStockMinimo(0);
        }

        return p;
    }

    private boolean confirmarAltaProducto() {
        Producto p = construirProductoDesdeFormulario();
        int respuesta = JOptionPane.showConfirmDialog(
                this,
                construirResumenProducto(p, "¿Confirmar creación del producto?"),
                "Confirmar alta de producto",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        return respuesta == JOptionPane.YES_OPTION;
    }

    private boolean confirmarEdicionProducto() {
        Producto p = construirProductoDesdeFormulario();
        int respuesta = JOptionPane.showConfirmDialog(
                this,
                construirResumenProducto(p, "¿Confirmar edición del producto?"),
                "Confirmar edición de producto",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
        return respuesta == JOptionPane.YES_OPTION;
    }

    private boolean confirmarEliminacionProducto(Producto p) {
        int respuesta = JOptionPane.showConfirmDialog(
                this,
                construirResumenProducto(p, "¿Estás seguro de que deseas eliminar este producto?"),
                "Confirmar eliminación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        return respuesta == JOptionPane.YES_OPTION;
    }

    private String construirResumenProducto(Producto p, String encabezado) {
        String proveedorTexto = (p != null && p.getProveedor() != null && p.getProveedor().getRazonSocial() != null)
                ? p.getProveedor().getRazonSocial()
                : "Sin proveedor";

        return encabezado + "\n\n"
                + "Código: " + safe(p != null ? p.getCodigo() : null) + "\n"
                + "Nombre: " + safe(p != null ? p.getNombre() : null) + "\n"
                + "Rubro: " + safe(p != null ? p.getRubro() : null) + "\n"
                + "Descripción: " + safe(p != null ? p.getDescripcion() : null) + "\n"
                + "Precio: " + (p != null && p.getPrecioCosto() != null ? p.getPrecioCosto() : 0.0) + "\n"
                + "IVA: " + safe(p != null ? p.getIva() : null) + "\n"
                + "Descuento: " + safe(p != null ? p.getDescuento() : null) + "\n"
                + "Unidad de medida: " + safe(p != null ? p.getUmedida() : null) + "\n"
                + "Proveedor: " + proveedorTexto + "\n"
                + "Estado: " + safe(p != null ? p.getEstado() : null) + "\n"
                + "Stock inicial: " + (p != null && p.getStock() != null ? p.getStock() : 0) + "\n"
                + "Stock mínimo: " + (p != null && p.getStockMinimo() != null ? p.getStockMinimo() : 0);
    }

    private String safe(String valor) {
        return valor == null || valor.trim().isEmpty() ? "-" : valor.trim();
    }

    /**
     * Limpia el checkbox y la seleccion visual cuando se pulsa sobre
     * una zona no interactiva del formulario. No intercepta acciones
     * de botones ni clics sobre filas de la tabla.
     */
    private void instalarDeseleccionAlClicFuera(java.awt.Component componente) {
        if (componente == tableProductos
                || javax.swing.SwingUtilities.isDescendingFrom(componente, tableProductos)
                || componente instanceof javax.swing.AbstractButton
                || componente instanceof javax.swing.JComboBox) {
            return;
        }
        if (componente instanceof javax.swing.JPanel
                || componente instanceof javax.swing.JLabel
                || componente instanceof javax.swing.JViewport
                || componente == txtBusqueda) {
            componente.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    deseleccionarProducto();
                }
            });
        }
        if (componente instanceof java.awt.Container) {
            for (java.awt.Component hijo : ((java.awt.Container) componente).getComponents()) {
                instalarDeseleccionAlClicFuera(hijo);
            }
        }
    }

    private void deseleccionarProducto() {
        veterinaria.util.GestorTablas.limpiarSeleccion(tableProductos);
        btnEditar.setEnabled(false);
        btnEliminar.setEnabled(false);
        btnImprimir.setEnabled(false);
        btnPromocionar.setEnabled(false);
    }

    private void actualizarAccionesListado() {
        // La casilla es la fuente de verdad, no la selección visual de JTable.
        int fila = operarTablas.comprobarElementoSeleccionado(tableProductos);
        boolean seleccion = fila >= 0 && !cargandoProductos;
        btnNuevo.setEnabled(permisoNuevo && !catalogosPendientes && jpListaProductos.isVisible());
        btnImprimirLista.setEnabled(permisoImprimirListado && !cargandoProductos
                && modeloProductos != null && modeloProductos.getRowCount() > 0);
        boolean inactivo = fila >= 0 && "Inactivo".equalsIgnoreCase(
                java.util.Objects.toString(tableProductos.getModel().getValueAt(tableProductos.convertRowIndexToModel(fila), 10), ""));
        btnEliminar.setText(inactivo ? "Reactivar" : "Desactivar");
        if (inactivo) EstiloHibrido.botonesSecundarios(btnEliminar);
        else EstiloHibrido.botonesPeligro(btnEliminar);
        btnVerFicha.setEnabled(seleccion);
        btnEditar.setEnabled(seleccion && permisoEditar);
        btnEliminar.setEnabled(seleccion && permisoEliminar);
        btnPromocionar.setEnabled(seleccion && permisoEditar && permisoGuardar);
        btnImprimir.setEnabled(seleccion && permisoImprimir);
        scroll.getViewport().repaint();
    }

    private void initListeners() {
        veterinaria.util.GestorTablas.instalarSeleccion(tableProductos, this::actualizarAccionesListado);
        jcbEstadoProducto.addActionListener(evt -> cargarProductosEnTabla());
        filtroRubro.addActionListener(evt -> cargarProductosEnTabla());
        filtroProveedor.addActionListener(evt -> cargarProductosEnTabla());
    }

    private void mostrarPanelLista() {
        editandoProducto = false;
        lbProveedores.setText("Gestión de productos");
        jpDatosProducto.setVisible(false);
        jpListaProductos.setVisible(true);
        panelBotones.setVisible(true);
        btnNuevo.setEnabled(permisoNuevo);
        btnEditar.setEnabled(false);
        btnEliminar.setEnabled(false);
        btnImprimir.setEnabled(false);
        limpiarCamposFormulario();
        cargarProductosEnTabla();
        revalidate(); repaint();
        SwingUtilities.invokeLater(txtBusqueda::requestFocusInWindow);
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnCancelar;
    private javax.swing.JButton btnEditar;
    private javax.swing.JButton btnEliminar;
    private javax.swing.JButton btnGuardar;
    private javax.swing.JButton btnImprimir;
    private javax.swing.JButton btnImprimirLista;
    private javax.swing.JButton btnLimpiar;
    private javax.swing.JButton btnNuevo;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator3;
    private javax.swing.JSeparator jSeparator7;
    private javax.swing.JComboBox<String> jcbEstado;
    private javax.swing.JComboBox<String> jcbEstadoProducto;
    private javax.swing.JComboBox<String> jcbIva;
    private javax.swing.JComboBox<ProveedorItem> jcbProveedor;
    private javax.swing.JComboBox<String> jcbRubro;
    private javax.swing.JComboBox<String> jcbUMedida;
    private javax.swing.JPanel jpDatosProducto;
    private javax.swing.JPanel jpListaProductos;
    private javax.swing.JLabel lbBuscar;
    private javax.swing.JLabel lbCodigo;
    private javax.swing.JLabel lbCodigo1;
    private javax.swing.JLabel lbCodigo2;
    private javax.swing.JLabel lbDatosPersonales;
    private javax.swing.JLabel lbDescripcion;
    private javax.swing.JLabel lbDescuento;
    private javax.swing.JLabel lbEstado;
    private javax.swing.JLabel lbIva;
    private javax.swing.JLabel lbListProd;
    private javax.swing.JLabel lbNombre;
    private javax.swing.JLabel lbPrecios;
    private javax.swing.JLabel lbProveedor;
    private javax.swing.JLabel lbProveedor1;
    private javax.swing.JLabel lbProveedores;
    private javax.swing.JLabel lbRubro;
    private javax.swing.JLabel lbUnidadDeMedida;
    private javax.swing.JLabel lbUsuarioBusqueda;
    private javax.swing.JPanel panelBotones;
    private javax.swing.JPanel panelHadear;
    private javax.swing.JScrollPane scroll;
    private javax.swing.JTable tableProductos;
    private javax.swing.JTextField txtBusqueda;
    private javax.swing.JTextField txtCodigo;
    private javax.swing.JTextField txtDescripcion;
    private javax.swing.JTextField txtDescuento;
    private javax.swing.JTextField txtNombre;
    private javax.swing.JTextField txtPrecio;
    private javax.swing.JTextField txtStockInicial;
    private javax.swing.JTextField txtStockMinimo;
    // End of variables declaration//GEN-END:variables
}
