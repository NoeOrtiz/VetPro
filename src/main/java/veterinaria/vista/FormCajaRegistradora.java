
package veterinaria.vista;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.JOptionPane;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import net.miginfocom.swing.MigLayout;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.table.TableGradientCell;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import veterinaria.controlador.CajaMovimientoControlador;
import veterinaria.controlador.ClienteControlador;
import veterinaria.controlador.CuentaCorrienteControlador;
import veterinaria.controlador.MetodoPagoControlador;
import veterinaria.controlador.ProductoControlador;
import veterinaria.controlador.ProveedorControlador;
import veterinaria.controlador.RubroControlador;
import veterinaria.servicio.ComprobantePdfService;
import veterinaria.servicio.ConfiguracionService;
import veterinaria.servicio.CobroService;
import veterinaria.servicio.PagoProveedorService;
import veterinaria.entidad.CuentaCorrienteProveedor;
import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.CuentaCorriente;
import veterinaria.entidad.CuentaCorrienteMovimiento;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Rubro;
import veterinaria.entidad.Producto;
import veterinaria.entidad.Proveedor;
import veterinaria.entidad.Recibo;
import veterinaria.entidad.ReciboMetodoPago;
import veterinaria.entidad.ReciboProductos;
import veterinaria.entidad.Usuario;
import veterinaria.entidad.util.ClienteItem;
import veterinaria.entidad.util.MetodoPagoItem;
import veterinaria.entidad.util.ProductoItem;
import veterinaria.entidad.util.ProveedorItem;
import veterinaria.persistencia.CuentaCorrienteDAO;
import veterinaria.persistencia.CuentaCorrienteMovimientoDAO;
import static veterinaria.util.Constantes.*;
import veterinaria.util.enums.MetodoPagoTipo;
import veterinaria.util.ManejoTablas;
import veterinaria.util.SesionUsuario;
import veterinaria.util.VentaProducto;
import veterinaria.vista.application.Application;
import veterinaria.util.AppLog;
import veterinaria.util.PermisoUI;
import veterinaria.util.AuditoriaLogger;
import veterinaria.util.MoneyUtil;
import veterinaria.persistencia.CompraProveedorDAO;
import veterinaria.persistencia.CuentaCorrienteProveedorDAO;
import veterinaria.persistencia.CuentaCorrienteProveedorMovimientoDAO;
import veterinaria.entidad.CompraProveedor;
import veterinaria.entidad.CompraProveedorPago;
import veterinaria.entidad.CompraProveedorEstado;
import veterinaria.util.Constantes;

import veterinaria.servicio.MoraCuentaCorrienteService;

public class FormCajaRegistradora extends javax.swing.JPanel implements veterinaria.util.ui.ConfiguracionEditable {
    @Override public boolean confirmarSalidaBorrador(){return !((jpRegistrarVentas.isShowing()&&(tableVentas.getRowCount()>0||tableFormaDePago.getRowCount()>0))||jpRegistrarCobros.isShowing()||jpRegistrarCompras.isShowing()||jpAperturaCaja.isShowing()||jpCierreCaja.isShowing())||veterinaria.util.ui.ConfiguracionEditable.confirmar(this);}

    private SesionUsuario sesion = Application.getSesionUsuario();
    private final ManejoTablas operarTabla = new ManejoTablas();
    private final CajaMovimientoControlador operarCaja = new CajaMovimientoControlador();
    private final Usuario usuario = Application.getSesionUsuario().getUsuario();
    private final ClienteControlador operandoCliente = new ClienteControlador();
    private final ProductoControlador operandoProducto = new ProductoControlador();
    private final ProveedorControlador operandoProveedor = new ProveedorControlador();
    private final RubroControlador operandoRubro = new RubroControlador();
    private final ConfiguracionService configService = new ConfiguracionService();
    private final ManejoTablas operandoTablas = new ManejoTablas();
    private final MetodoPagoControlador operandoMetodoPago = new MetodoPagoControlador();
    private List<CuentaCorrienteMovimiento> movimientosCC = new ArrayList<>();
    private CuentaCorrienteMovimiento movimientoCuentaC = new CuentaCorrienteMovimiento();
    private Recibo recibo = new Recibo();
    private final CajaMovimiento movimientoEfectivo = new CajaMovimiento();
    private final CuentaCorrienteMovimientoDAO operarCCMovimientos = new CuentaCorrienteMovimientoDAO();
    private List<VentaProducto> listaProductosAVender = new ArrayList<>();
    private VentaProducto productoAVender = new VentaProducto();
    private Producto producto = new Producto();
    private final ComprobantePdfService comprobantePdf = new ComprobantePdfService();
    private final CobroService cobroService = new CobroService();
    private final PagoProveedorService pagoProveedorService = new PagoProveedorService();

    // Fecha de la caja que se está cerrando (puede ser de días anteriores si quedó abierta sin cierre)
    private Date fechaCajaEnCierre = null;
    // Cuando se cierra una caja pendiente (día anterior), guardamos el ID de la apertura
    // para evitar errores por comparación de fechas.
    private Long aperturaIdEnCierre = null;
    private Long ultimoIdReciboRegistrado = null;
    // Ajuste del medio de pago: separado de descuentos/promociones del producto.
    private BigDecimal descuentoMetodoPagoVenta = BigDecimal.ZERO;
    private BigDecimal recargoMetodoPagoVenta = BigDecimal.ZERO;
    private Timer relojTimer = null;

    private final boolean soloFacturasProveedor;
    private PanelFacturasProveedor listadoFacturas;
    private veterinaria.vista.componentes.SelectorTitularInforme selectorProveedorFactura;
    private final java.util.List<veterinaria.entidad.CompraRecepcion> recepcionesFactura=new java.util.ArrayList<>();
    private final JLabel resumenRecepciones=new JLabel("Sin recepción vinculada");
    private boolean avisoEntradaCajaProcesado;
    public FormCajaRegistradora() { this(false); }

    public FormCajaRegistradora(boolean soloFacturasProveedor) {
        this.soloFacturasProveedor=soloFacturasProveedor;
        initComponents();
        if (!soloFacturasProveedor) {
            addHierarchyListener(e -> {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                    javax.swing.SwingUtilities.invokeLater(this::avisarSesionCajaExistente);
                }
            });
        }
        configurarAccesosCaja();
        configurarVentaCompacta();
        configurarCobrosCuentaCorriente();
        configurarFacturaProveedor();

        PermisoUI.aplicar(this);
        permisoCobrarCuenta = btnRegistrarCobro.isEnabled();
        actualizarAccionesCobro(false);
        configurarAtajosReimpresion();
        configurarCamposMonetarios();
        configurarPanelesSesionCaja();
        configurarCalculoDiferenciaCierre();
        actualizarForm();
        jpAperturaCaja.setVisible(false);
        jpCierreCaja.setVisible(false);
        jpRegistrarVentas.setVisible(false);
        jpRegistrarCobros.setVisible(false);
        jpRegistrarCompras.setVisible(false);
        cargarDatosComboBoxes();
        configurarTarjetasPago();
        if(soloFacturasProveedor){
            lbCajaRegistradora.setText("Facturas de proveedores");
            lbCompras.setText("Registrar factura de proveedor");
            btnCompras.setText("Nueva factura");
            btnCompras.setEnabled(btnRegistrarCompra.isEnabled());
            listadoFacturas=new PanelFacturasProveedor(()->{btnComprasActionPerformed(null);sincronizarVistaCaja();},btnRegistrarCompra.isEnabled());
            zonaCaja.add(listadoFacturas,"facturas");
            listadoFacturas.cargar();
        }
        sincronizarVistaCaja();
        this.revalidate();
        this.repaint();
    }

    // Solo el contenido propio de Caja: el header global de MainForm no se modifica.
    private javax.swing.JPanel panelAccesosCaja;
    private javax.swing.JPanel panelOperacionesCaja;
    private javax.swing.JPanel zonaCaja;
    private java.awt.CardLayout vistasCaja;
    private javax.swing.JButton btnVolverCaja;
    private final JButton btnRegistrarEgreso = new JButton("Registrar gasto / egreso");
    private JLabel tituloOperacionCaja;
    private final JTextField clienteCobroVisible = new JTextField();
    private JButton buscarClienteCobroBoton;
    private JButton limpiarClienteCobroBoton;
    private boolean permisoCobrarCuenta;

    private final JLabel efectivoDisponibleCaja = new JLabel();

    private void configurarAccesosCaja() {
        // Reorganizar componentes existentes FUERA del código generado de NetBeans.
        // Los botones mantienen sus ActionListeners, permisos y validaciones.
        this.removeAll();
        this.setLayout(new java.awt.BorderLayout(0, 8));
        javax.swing.JPanel cabeceraCaja = new javax.swing.JPanel();
        cabeceraCaja.setOpaque(false);
        cabeceraCaja.setLayout(new javax.swing.BoxLayout(cabeceraCaja, javax.swing.BoxLayout.Y_AXIS));
        jpHadear.removeAll();
        jpHadear.setLayout(new java.awt.BorderLayout());
        jpHadear.add(lbCajaRegistradora, java.awt.BorderLayout.WEST);
        cabeceraCaja.add(jpHadear);
        JPanel informacionCaja = new JPanel(new java.awt.BorderLayout());
        informacionCaja.setOpaque(false);
        informacionCaja.add(new javax.swing.JSeparator(), java.awt.BorderLayout.SOUTH);
        jpInfoCaja.removeAll();
        jpInfoCaja.setLayout(new MigLayout("insets 10 6 10 6", "[]6[]5[]18[]6[]18[]6[]18[]"));
        jpInfoCaja.add(lbFechaDesc);
        jpInfoCaja.add(lblFechaActual);
        jpInfoCaja.add(lblHoraActual);
        jpInfoCaja.add(lbUsuarioDesc);
        jpInfoCaja.add(lblUsuario);
        jpInfoCaja.add(lbEstadoCajaDesc);
        jpInfoCaja.add(lblEstadoCaja);
        efectivoDisponibleCaja.setFont(lblEstadoCaja.getFont().deriveFont(java.awt.Font.BOLD));
        jpInfoCaja.add(efectivoDisponibleCaja);
        informacionCaja.add(jpInfoCaja, java.awt.BorderLayout.CENTER);
        if(!soloFacturasProveedor) cabeceraCaja.add(informacionCaja);
        this.add(cabeceraCaja, java.awt.BorderLayout.NORTH);

        panelAccesosCaja = new javax.swing.JPanel(new java.awt.GridLayout(0, 3, 16, 16));
        panelAccesosCaja.setOpaque(false);
        panelAccesosCaja.setBorder(javax.swing.BorderFactory.createEmptyBorder(22, 22, 22, 22));
        javax.swing.JButton[] botones = soloFacturasProveedor
                ? new JButton[]{btnCompras}
                : new JButton[]{btnAbrirCaja, btnCerrarCaja, btnVentas, btnCobros, btnRegistrarEgreso, btnPagosProveedores};
        String[] recursos = soloFacturasProveedor?new String[]{"6.svg"}
                :new String[]{"caja-abrir.svg", "caja-cerrar.svg", "5.svg", "4.svg", "6.svg", "7.svg"};
        String[] detalles = soloFacturasProveedor?new String[]{"Registrar factura y saldo pendiente"}
                :new String[]{"Iniciar operaciones", "Finalizar jornada", "Registrar una venta",
                "Cuenta Corriente Clientes", "Gastos de funcionamiento", "Cancelar deudas de proveedores"};
        btnRegistrarEgreso.setText("Registrar gastos");
        btnRegistrarEgreso.addActionListener(e -> abrirEgresoCaja());
        for (int i = 0; i < botones.length; i++) {
            javax.swing.JButton boton = botones[i];
            if ((boton == btnAbrirCaja || boton == btnCerrarCaja)
                    && (sesion == null || !sesion.isAdministrador())) continue;
            javax.swing.JPanel tarjeta = new javax.swing.JPanel(new java.awt.BorderLayout(0, 10));
            tarjeta.putClientProperty("vetpro.caja.card", Boolean.TRUE);
            tarjeta.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createLineBorder(new java.awt.Color(80, 99, 113)),
                    javax.swing.BorderFactory.createEmptyBorder(24, 8, 20, 8)));
            javax.swing.JLabel icono = new javax.swing.JLabel("", javax.swing.SwingConstants.CENTER);
            try {
                com.formdev.flatlaf.extras.FlatSVGIcon svg =
                        new com.formdev.flatlaf.extras.FlatSVGIcon(
                                "veterinaria/menu/icon/" + recursos[i], 2.1f);
                com.formdev.flatlaf.extras.FlatSVGIcon.ColorFilter filtro =
                        new com.formdev.flatlaf.extras.FlatSVGIcon.ColorFilter();
                filtro.add(new java.awt.Color(0x969696), new java.awt.Color(132, 191, 78));
                svg.setColorFilter(filtro);
                icono.setIcon(svg);
            } catch (RuntimeException ex) {
                icono.setText("●");
                icono.setForeground(new java.awt.Color(132, 191, 78));
            }
            tarjeta.add(icono, java.awt.BorderLayout.CENTER);
            javax.swing.JPanel pie = new javax.swing.JPanel(new java.awt.GridLayout(2, 1, 0, 4));
            pie.setOpaque(false);
            boton.setBorderPainted(false);
            boton.setContentAreaFilled(false);
            boton.setFocusPainted(false);
            boton.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            boton.setFont(boton.getFont().deriveFont(java.awt.Font.BOLD, 14f));
            pie.add(boton);
            javax.swing.JLabel detalle = new javax.swing.JLabel(detalles[i],
                    javax.swing.SwingConstants.CENTER);
            detalle.putClientProperty("vetpro.caja.detalle", Boolean.TRUE);
            pie.add(detalle);
            tarjeta.add(pie, java.awt.BorderLayout.SOUTH);
            final java.awt.Color verde = new java.awt.Color(132, 191, 78);
            java.awt.event.MouseAdapter hover = new java.awt.event.MouseAdapter() {
                @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                    tarjeta.setBackground(new java.awt.Color(58, 79, 83));
                    boton.setForeground(verde);
                    tarjeta.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                            javax.swing.BorderFactory.createLineBorder(verde, 2),
                            javax.swing.BorderFactory.createEmptyBorder(23, 7, 19, 7)));
                }
                @Override public void mouseExited(java.awt.event.MouseEvent e) {
                    java.awt.Point punto = javax.swing.SwingUtilities.convertPoint(
                            e.getComponent(), e.getPoint(), tarjeta);
                    if (tarjeta.contains(punto)) return;
                    actualizarPaletaAccesosCaja();
                    tarjeta.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                            javax.swing.BorderFactory.createLineBorder(new java.awt.Color(80, 99, 113)),
                            javax.swing.BorderFactory.createEmptyBorder(24, 8, 20, 8)));
                    boton.setForeground(javax.swing.UIManager.getColor("Button.foreground"));
                }
            };
            // Toda la superficie de la tarjeta ejecuta la misma acción del botón original.
            java.awt.event.MouseAdapter abrirTarjeta = new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (javax.swing.SwingUtilities.isLeftMouseButton(e) && boton.isEnabled()) {
                        boton.doClick();
                    }
                }
            };
            for (javax.swing.JComponent area : new javax.swing.JComponent[]{tarjeta, icono, detalle, pie}) {
                area.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                area.addMouseListener(hover);
                area.addMouseListener(abrirTarjeta);
            }
            boton.addMouseListener(hover);
            panelAccesosCaja.add(tarjeta);
            boton.addActionListener(e -> javax.swing.SwingUtilities.invokeLater(
                    this::sincronizarVistaCaja));
        }

        panelOperacionesCaja = new javax.swing.JPanel();
        panelOperacionesCaja.setOpaque(false);
        panelOperacionesCaja.setLayout(new javax.swing.BoxLayout(
                panelOperacionesCaja, javax.swing.BoxLayout.Y_AXIS));
        if(soloFacturasProveedor){
            panelOperacionesCaja.setLayout(new java.awt.BorderLayout());
            panelOperacionesCaja.add(jpRegistrarCompras,java.awt.BorderLayout.CENTER);
        }else{
            for (javax.swing.JPanel operacion : new javax.swing.JPanel[]{jpAperturaCaja, jpCierreCaja, jpRegistrarVentas,jpRegistrarCobros, jpRegistrarCompras}) {
                operacion.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
                panelOperacionesCaja.add(operacion);
            }
        }

        // Acción accesible durante el registro, sin alterar el formulario generado.
        btnVolverCaja = new javax.swing.JButton("Volver al menú de Caja");
        btnVolverCaja.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        btnVolverCaja.addActionListener(e -> {
            if (tableVentas.getRowCount() > 0 || tableFormaDePago.getRowCount() > 0) {
                if (!mostrarDialogoVenta("Salir de la venta",
                        new JLabel("Se descartará la venta en curso."), "Seguir en la venta",
                        "Volver al menú de Caja", null)) return;
            }
            reiniciarFormulario();
            jpAperturaCaja.setVisible(false);
            jpCierreCaja.setVisible(false);
            jpRegistrarCobros.setVisible(false);
            jpRegistrarCompras.setVisible(false);
            sincronizarVistaCaja();
        });
        javax.swing.JPanel filaVolver = new javax.swing.JPanel(new java.awt.FlowLayout(
                java.awt.FlowLayout.RIGHT, 12, 8));
        filaVolver.setOpaque(false);
        filaVolver.add(btnVolverCaja);
        filaVolver.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        // El botón se muestra arriba, no al final del formulario.
        javax.swing.JPanel encabezadoOperaciones = new javax.swing.JPanel(new java.awt.BorderLayout());
        encabezadoOperaciones.setOpaque(false);
        tituloOperacionCaja = new JLabel("Registro de Ventas");
        tituloOperacionCaja.setFont(lbCajaRegistradora.getFont().deriveFont(java.awt.Font.BOLD, 17f));
        encabezadoOperaciones.add(tituloOperacionCaja, java.awt.BorderLayout.WEST);
        encabezadoOperaciones.add(filaVolver, java.awt.BorderLayout.EAST);
        encabezadoOperaciones.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, new java.awt.Color(80, 99, 113)),
                javax.swing.BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        javax.swing.JPanel contenidoOperaciones = panelOperacionesCaja;
        panelOperacionesCaja = new javax.swing.JPanel(new java.awt.BorderLayout());
        panelOperacionesCaja.setOpaque(false);
        if(!soloFacturasProveedor) panelOperacionesCaja.add(encabezadoOperaciones, java.awt.BorderLayout.NORTH);
        panelOperacionesCaja.add(contenidoOperaciones, java.awt.BorderLayout.CENTER);
        // Separadores del GUI Builder colocados sobre etiquetas/campos.
        jSeparator4.setVisible(false);
        jSeparator7.setVisible(false);
        // El encabezado superior reemplaza el título generado, sin duplicarlo.
        jLabel6.setVisible(false);
        scroll1.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll1.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        vistasCaja = new java.awt.CardLayout();
        zonaCaja = new javax.swing.JPanel(vistasCaja);
        zonaCaja.setOpaque(false);
        // El séptimo acceso no debe comprimir ni ocultar las tarjetas en pantallas pequeñas.
        panelAccesosCaja.setPreferredSize(new java.awt.Dimension(720, 570));
        JScrollPane accesosScroll = new JScrollPane(panelAccesosCaja);
        accesosScroll.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        accesosScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        accesosScroll.getVerticalScrollBar().setUnitIncrement(20);
        zonaCaja.add(accesosScroll, "accesos");
        zonaCaja.add(panelOperacionesCaja, "operaciones");
        this.add(zonaCaja, java.awt.BorderLayout.CENTER);
        actualizarPaletaAccesosCaja();
    }

    private void abrirEgresoCaja() {
        if (!sesion.puede("FormCajaRegistradora.GUARDAR")) return;
        if (!"ABIERTA".equals(operarCaja.estadoCaja())) {
            JOptionPane.showMessageDialog(this, "Abrí la caja antes de registrar un egreso.",
                    "Registrar gasto / egreso", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        volverMenuCaja();
        if (veterinaria.vista.componentes.EgresoCajaDialog.mostrar(this, usuario)) {
            actualizarForm();
            JOptionPane.showMessageDialog(this, "Egreso registrado correctamente.",
                    "Registrar gasto / egreso", JOptionPane.INFORMATION_MESSAGE);
        }
        volverMenuCaja();
    }

    private void volverMenuCaja() {
        jpAperturaCaja.setVisible(false);
        jpCierreCaja.setVisible(false);
        jpRegistrarVentas.setVisible(false);
        jpRegistrarCobros.setVisible(false);
        jpRegistrarCompras.setVisible(false);
        sincronizarVistaCaja();
    }

    private void sincronizarVistaCaja() {
        if (vistasCaja == null) return;
        boolean operando = jpAperturaCaja.isVisible() || jpCierreCaja.isVisible()
                || jpRegistrarVentas.isVisible() || jpRegistrarCobros.isVisible()
                || jpRegistrarCompras.isVisible();
        vistasCaja.show(zonaCaja, operando ? "operaciones" : soloFacturasProveedor && listadoFacturas!=null ? "facturas" : "accesos");
        if (btnVolverCaja != null) btnVolverCaja.setVisible(jpRegistrarVentas.isVisible());
        if (tituloOperacionCaja != null) {
            tituloOperacionCaja.setText(jpRegistrarCobros.isVisible() ? "Cobros y pagos de cuenta corriente"
                    : jpAperturaCaja.isVisible() ? "Apertura de Caja"
                    : jpCierreCaja.isVisible() ? "Cierre de Caja"
                    : jpRegistrarCompras.isVisible() ? "Registro de factura" : "Registro de Ventas");
            tituloOperacionCaja.setVisible(!soloFacturasProveedor);
        }
        zonaCaja.revalidate();
        zonaCaja.repaint();
    }

    private void actualizarPaletaAccesosCaja() {
        if (panelAccesosCaja == null) return;
        java.awt.Color fondo = javax.swing.UIManager.getColor("Panel.background");
        boolean oscuro = fondo == null || (fondo.getRed() * 299 + fondo.getGreen() * 587
                + fondo.getBlue() * 114) / 1000 < 135;
        java.awt.Color colorTarjeta = oscuro ? new java.awt.Color(38, 49, 61)
                : new java.awt.Color(246, 248, 250);
        java.awt.Color textoSecundario = oscuro ? new java.awt.Color(185, 195, 205)
                : new java.awt.Color(83, 96, 110);
        for (java.awt.Component componente : panelAccesosCaja.getComponents()) {
            if (componente instanceof javax.swing.JPanel) {
                componente.setBackground(colorTarjeta);
                for (java.awt.Component hijo : ((javax.swing.JPanel) componente).getComponents()) {
                    if (hijo instanceof javax.swing.JPanel) {
                        for (java.awt.Component pie : ((javax.swing.JPanel) hijo).getComponents()) {
                            if (pie instanceof javax.swing.JLabel) pie.setForeground(textoSecundario);
                        }
                    }
                }
            }
        }
    }

    @Override
    public void updateUI() {
        super.updateUI();
        actualizarPaletaAccesosCaja();
    }

    private final JTextField titularVenta = new JTextField("Consumidor Final");
    private Integer clienteVentaId;
    private final JTextField productoVentaSeleccionado = new JTextField();
    private Integer productoVentaId;

    private final JCheckBox aplicarAjusteVenta = new JCheckBox();
    private final JCheckBox dividirPagoVenta = new JCheckBox("Pagar con dos medios de pago");
    private final JCheckBox financiarVenta = new JCheckBox("Cargar el saldo pendiente a cuenta corriente");
    private final JLabel disponibilidadCuenta = new JLabel();
    private BigDecimal efectivoRecibidoRevision;
    private BigDecimal vueltoRevision;
    private BigDecimal margenVenta;
    private BigDecimal saldoCuentaVenta;
    private final JLabel indicacionPago = new JLabel();
    private final JPanel tarjetasPago = new JPanel(new MigLayout("insets 0, fillx, gap 8, wrap 1", "[grow,fill]"));
    private final JTextField totalResumenPago = new JTextField();
    private final JTextField ingresadoResumenPago = new JTextField();
    private final JTextField pendienteResumenPago = new JTextField();
    private final JLabel etiquetaPendientePago = new JLabel("Pendiente:");
    private JPanel detalleVenta;
    private java.awt.CardLayout pasosVenta;

    private void configurarVentaCompacta() {
        String alturaControl = "h " + EstiloHibrido.ALTO_BOTON_ACCION + "!";
        pasosVenta = new java.awt.CardLayout();
        jpRegistrarVentas.removeAll();
        jpRegistrarVentas.setLayout(pasosVenta);

        detalleVenta = new JPanel(new MigLayout("insets 12, fill, wrap, gapy 10", "[grow,fill]", "[][grow,fill][][]"));
        JPanel cliente = new JPanel(new MigLayout("insets 0, fillx, gapx 8", "[grow,fill][][]"));
        JButton buscarCliente = new JButton("Buscar");
        JButton limpiarCliente = new JButton("Limpiar");
        buscarCliente.addActionListener(e -> buscarClienteVenta());
        limpiarCliente.addActionListener(e -> restablecerClienteVenta());
        EstiloHibrido.botonesPrimarios(buscarCliente);
        EstiloHibrido.botonesSutiles(limpiarCliente, btnLimpiarVenta, btnLimpiarPagos);
        cliente.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel tituloCliente = new JLabel("Cliente");
        tituloCliente.putClientProperty("FlatLaf.styleClass", "seccion");
        cliente.add(tituloCliente, "span, wrap");
        cliente.add(lbCliente, "span, wrap");
        configurarCampoInformativo(titularVenta);
        cliente.add(titularVenta, alturaControl);
        cliente.add(buscarCliente, alturaControl);
        cliente.add(limpiarCliente, alturaControl);
        detalleVenta.add(cliente, "growx");

        JPanel productos = new JPanel(new MigLayout("insets 0, fill, gapx 8",
                "[grow,fill][][][64:100:180,grow,fill][]", "[][][][grow,fill]"));
        JButton buscarProducto = new JButton("Buscar");
        EstiloHibrido.botonesPrimarios(buscarProducto, btnConfirmarVenta, btnRegistrarVenta);
        EstiloHibrido.iconosBoton("buscar_primario.svg", buscarCliente, buscarProducto);
        buscarProducto.addActionListener(e -> buscarProductoVenta());
        productos.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel tituloProductos = new JLabel("Productos");
        tituloProductos.putClientProperty("FlatLaf.styleClass", "seccion");
        productos.add(tituloProductos, "span, wrap");
        productos.add(lbProducto, "span 3");
        productos.add(lbCantidad, "span 2, wrap");
        configurarCampoInformativo(productoVentaSeleccionado);
        productoVentaSeleccionado.putClientProperty("JTextField.placeholderText", "Ningún producto seleccionado");
        productos.add(productoVentaSeleccionado, alturaControl);
        productos.add(buscarProducto, alturaControl);
        JButton limpiarProducto = new JButton("Limpiar");
        EstiloHibrido.botonesSutiles(limpiarProducto);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiarCliente, limpiarProducto,
                btnLimpiarVenta, btnLimpiarPagos);
        limpiarProducto.addActionListener(e -> restablecerProductoVenta());
        productos.add(limpiarProducto, alturaControl);
        productos.add(txtCantidadVenta, alturaControl);
        productos.add(btnAgregarProductoVenta, alturaControl + ", wrap");
        productos.add(scroll1, "span, grow, gaptop 8, hmin 75");
        detalleVenta.add(productos, "grow");

        JPanel totales = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill][][grow,fill][][grow,fill][][grow,fill]"));
        totales.add(lbSubTotal);
        totales.add(txtSubtotalVenta, alturaControl);
        totales.add(lbDescuento);
        totales.add(txtDescuentoVenta, alturaControl);
        totales.add(lbIva);
        totales.add(txtIvaVenta, alturaControl);
        totales.add(lbTotal);
        totales.add(txtTotalVenta, alturaControl);
        detalleVenta.add(totales, "growx");

        JPanel acciones = new JPanel(new MigLayout("insets 0, fillx", "[grow][][]"));
        btnConfirmarVenta.setText("Ir a pagos");
        acciones.add(btnLimpiarVenta, "skip, " + alturaControl);
        acciones.add(btnConfirmarVenta, alturaControl);
        detalleVenta.add(acciones, "growx");
        jpRegistrarVentas.add(detalleVenta, "productos");

        jpFormaDePago.removeAll();
        jpFormaDePago.setLayout(new MigLayout("insets 12, fill, wrap", "[grow,fill]", "[][][][][][][grow,fill][][]"));
        lbFormaDePago1.setText("Elegí el medio de pago");
        jpFormaDePago.add(lbFormaDePago1);
        jpFormaDePago.add(tarjetasPago, "growx, wmin 0");
        jpFormaDePago.add(indicacionPago, "hidemode 3");
        JPanel entrada = new JPanel(new MigLayout("insets 0", "[pref!]8[120:140:160,fill]8[pref!][pref!]"));
        entrada.add(lbMontoDesc);
        txtMontoFormaDePago.putClientProperty("JTextField.leadingComponent", new JLabel(" $ "));
        entrada.add(txtMontoFormaDePago, alturaControl);
        btnAgregarMetodoPago.setText("Agregar pago");
        entrada.add(btnAgregarMetodoPago, alturaControl);
        entrada.add(dividirPagoVenta, "gapleft 8");
        jpFormaDePago.add(entrada, "alignx left");
        jpFormaDePago.add(aplicarAjusteVenta);
        JPanel cuenta = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill]"));
        cuenta.add(financiarVenta, alturaControl);
        cuenta.add(disponibilidadCuenta);
        jpFormaDePago.add(cuenta, "growx, hidemode 3");
        cuenta.setVisible(false);

        jpFormaDePago.add(scroll2, "grow, hmin 75");
        JPanel saldo = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill][][grow,fill][][grow,fill]"));
        saldo.add(new JLabel("Total de la venta:"));
        saldo.add(totalResumenPago, alturaControl);
        saldo.add(new JLabel("Pagos ingresados:"));
        saldo.add(ingresadoResumenPago, alturaControl);
        saldo.add(etiquetaPendientePago);
        saldo.add(pendienteResumenPago, alturaControl);
        for (JTextField campo : List.of(totalResumenPago, ingresadoResumenPago, pendienteResumenPago)) {
            configurarCampoInformativo(campo);
        }
        jpFormaDePago.add(saldo, "growx");

        JPanel botones = new JPanel(new MigLayout("insets 0, fillx", "[grow][][][]"));
        JButton volverProductos = new JButton("Volver a productos");
        volverProductos.addActionListener(e -> {
            btnLimpiarPagos.doClick();
            financiarVenta.setSelected(false);
            pasosVenta.show(jpRegistrarVentas, "productos");
        });
        botones.add(btnLimpiarPagos, "skip, " + alturaControl);
        botones.add(volverProductos, alturaControl);
        btnRegistrarVenta.setText("Revisar y confirmar venta");
        botones.add(btnRegistrarVenta, alturaControl);
        jpFormaDePago.add(botones, "growx");
        jpRegistrarVentas.add(jpFormaDePago, "pagos");
        scroll2.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll2.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        tableVentas.setDefaultRenderer(Object.class, new TableGradientCell(-1));
        tableFormaDePago.setDefaultRenderer(Object.class, new TableGradientCell(-1));
        financiarVenta.addActionListener(e -> actualizarResumenPago());
        dividirPagoVenta.addActionListener(e -> {
            actualizarOfertaAjuste();
            actualizarResumenPago();
        });
        jcbMetodoDePago.addActionListener(e -> actualizarOfertaAjuste());
        DefaultTableModel pagos = (DefaultTableModel) tableFormaDePago.getModel();
        pagos.addColumn("Importe cubierto");
        pagos.addColumn("Descuento");
        tableFormaDePago.removeColumn(tableFormaDePago.getColumnModel().getColumn(4));
        tableFormaDePago.removeColumn(tableFormaDePago.getColumnModel().getColumn(3));
        tableFormaDePago.getModel().addTableModelListener(e ->
                SwingUtilities.invokeLater(() -> {
                    actualizarResumenPago();
                    actualizarOfertaAjuste();
                }));
    }

    private void configurarTarjetasPago() {
        javax.swing.ButtonGroup grupo = new javax.swing.ButtonGroup();
        for (int i = 1; i < jcbMetodoDePago.getItemCount(); i++) {
            MetodoPagoItem medio = jcbMetodoDePago.getItemAt(i);
            javax.swing.JToggleButton tarjeta = new javax.swing.JToggleButton(medio.toString());
            tarjeta.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
            tarjeta.setFont(tarjeta.getFont().deriveFont(java.awt.Font.BOLD));
            tarjeta.putClientProperty("FlatLaf.style", "arc: 14;"
                    + "background: $App.surface.background;"
                    + "hoverBackground: $App.surfaceHover.background;"
                    + "pressedBackground: $App.surfaceAlt.background;"
                    + "foreground: $Label.foreground;"
                    + "selectedBackground: $Menu.button.selectedBackground;"
                    + "selectedForeground: $Menu.button.selectedForeground");
            String icono = switch (medio.toString().trim().toLowerCase(java.util.Locale.ROOT)) {
                case "billetera virtual" -> "billetera";
                case "efectivo", "pago efectivo" -> "efectivo";
                case "tarjeta de crédito", "tarjeta de débito" -> "tarjeta";
                case "transferencia bancaria" -> "transferencia";
                default -> "otro";
            };
            tarjeta.setIcon(new com.formdev.flatlaf.extras.FlatSVGIcon(
                    "veterinaria/menu/icon/pago-" + icono + ".svg"));
            tarjeta.setIconTextGap(8);
            tarjeta.setToolTipText(medio.toString());
            tarjeta.addActionListener(e -> jcbMetodoDePago.setSelectedItem(medio));
            grupo.add(tarjeta);
            tarjetasPago.add(tarjeta, "growx, h 48!");
            jcbMetodoDePago.addActionListener(e ->
                    tarjeta.setSelected(jcbMetodoDePago.getSelectedItem() == medio));
        }
        tarjetasPago.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                distribuirTarjetasPago();
            }
        });
        jcbMetodoDePago.addActionListener(e -> {
            if (jcbMetodoDePago.getSelectedIndex() <= 0) grupo.clearSelection();
        });
        jcbMetodoDePago.setSelectedIndex(0);
    }

    private void distribuirTarjetasPago() {
        int cantidad = tarjetasPago.getComponentCount();
        if (cantidad == 0 || tarjetasPago.getWidth() <= 0) return;
        int separacion = com.formdev.flatlaf.util.UIScale.scale(8);
        int anchoTarjeta = 0;
        for (java.awt.Component tarjeta : tarjetasPago.getComponents()) {
            anchoTarjeta = Math.max(anchoTarjeta, tarjeta.getPreferredSize().width);
        }
        int columnas = Math.max(1, Math.min(cantidad,
                (tarjetasPago.getWidth() + separacion) / (anchoTarjeta + separacion)));
        MigLayout layout = (MigLayout) tarjetasPago.getLayout();
        String restricciones = "insets 0, fillx, gap 8, wrap " + columnas;
        if (!restricciones.equals(layout.getLayoutConstraints())) {
            layout.setLayoutConstraints(restricciones);
            layout.setColumnConstraints("[grow,fill,sg medios]".repeat(columnas));
            tarjetasPago.revalidate();
        }
    }

    private BigDecimal[] porcentajesMedioVenta(MetodoPagoItem medio) {
        if (medio == null || medio.getIdMetodoPago() == null || medio.getIdMetodoPago() == 0) {
            return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
        }
        MetodoPago configurado = operandoMetodoPago.buscarPorId(medio.getIdMetodoPago());
        BigDecimal porcentajeDescuento = configurado == null
                ? BigDecimal.ZERO : configurado.getDescuentoPorcentaje();
        BigDecimal porcentajeRecargo = configurado == null
                ? BigDecimal.ZERO : configurado.getRecargoPorcentaje();
        // Alias histórico de efectivo, hasta unificar los registros de configuración.
        if ("efectivo".equalsIgnoreCase(medio.toString().trim())
                && porcentajeDescuento.signum() == 0 && porcentajeRecargo.signum() == 0) {
            MetodoPago alias = operandoMetodoPago.obtenerMetodoDePagoPorNombre("Pago Efectivo");
            if (alias != null && alias.isActivo()) {
                porcentajeDescuento = alias.getDescuentoPorcentaje();
                porcentajeRecargo = alias.getRecargoPorcentaje();
            }
        }
        return new BigDecimal[]{porcentajeDescuento, porcentajeRecargo};
    }

    private boolean esEfectivo(MetodoPagoItem medio) {
        return medio != null && ("efectivo".equalsIgnoreCase(medio.toString().trim())
                || "pago efectivo".equalsIgnoreCase(medio.toString().trim()));
    }

    private boolean esDescuentoEfectivoProporcional(MetodoPagoItem medio, BigDecimal porcentaje) {
        return esEfectivo(medio) && porcentaje.signum() > 0
                && configService.getBoolean(ConfiguracionService.KEY_VENTAS_DESCUENTO_EFECTIVO_PROPORCIONAL, false);
    }

    private void actualizarOfertaAjuste() {
        aplicarAjusteVenta.setSelected(false);
        aplicarAjusteVenta.setVisible(false);
        lbMontoDesc.setText("Importe a cubrir:");
        if (!jpFormaDePago.isShowing() || txtTotalVenta.getText().isBlank()) return;
        MetodoPagoItem medio = (MetodoPagoItem) jcbMetodoDePago.getSelectedItem();
        BigDecimal[] porcentajes = porcentajesMedioVenta(medio);
        if (esDescuentoEfectivoProporcional(medio, porcentajes[0])) {
            lbMontoDesc.setText("Importe asignado:");
            aplicarAjusteVenta.setText("Aplicar " + porcentajes[0].stripTrailingZeros().toPlainString()
                    + " % de descuento al importe asignado a efectivo");
            aplicarAjusteVenta.setVisible(true);
            return;
        }
        if (dividirPagoVenta.isSelected() || tableFormaDePago.getRowCount() != 0) return;
        if (porcentajes[0].signum() == 0 && porcentajes[1].signum() == 0) return;
        BigDecimal total = MoneyUtil.parse(txtTotalVenta.getText());
        BigDecimal descuento = total.multiply(porcentajes[0]).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
        BigDecimal recargo = total.multiply(porcentajes[1]).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
        aplicarAjusteVenta.setText((esEfectivo(medio) && descuento.signum() > 0
                ? "Descuento por pago íntegro en efectivo " : "Aplicar al pagar el total · Descuento ")
                + formatoPesos(descuento)
                + " · Recargo " + formatoPesos(recargo) + " · A cobrar " + formatoPesos(total.subtract(descuento).add(recargo)));
        aplicarAjusteVenta.setVisible(true);
    }

    private void consultarCuentaParaVenta() {
        margenVenta = null;
        saldoCuentaVenta = null;
        Integer id = obtenerIdClienteVentaSeleccionado();
        CuentaCorrienteControlador cuentas = new CuentaCorrienteControlador();
        CuentaCorriente cuenta = id == null ? null : cuentas.buscarCuentaCorrientePorIdCliente(id);
        disponibilidadCuenta.getParent().setVisible(cuenta != null);
        if (cuenta == null) {
            financiarVenta.setSelected(false);
            disponibilidadCuenta.setText("");
        } else if (cuenta.getEstado() == null || !cuenta.getEstado().trim().matches("(?i)activ[oa]")) {
            disponibilidadCuenta.setText("Cuenta corriente · " + Objects.toString(cuenta.getEstado(), "Inactiva"));
        } else {
            saldoCuentaVenta = cuentas.obtenerSaldoReal(cuenta.getIdCuentaCorriente());
            BigDecimal limite = Objects.requireNonNullElse(cuenta.getLimiteCredito(), BigDecimal.ZERO);
            margenVenta = limite.add(saldoCuentaVenta).max(BigDecimal.ZERO);
            disponibilidadCuenta.setText("Disponible en cuenta corriente " + formatoPesos(margenVenta));
        }
    }

    private void actualizarResumenPago() {
        if (!jpFormaDePago.isVisible() || txtTotalVenta.getText().isBlank()
                || txtSaldoPendiente.getText().isBlank()) return;
        BigDecimal pendiente = MoneyUtil.parse(txtSaldoPendiente.getText());
        BigDecimal total = MoneyUtil.parse(txtTotalVenta.getText());
        boolean financiable = margenVenta != null && pendiente.signum() > 0
                && pendiente.compareTo(margenVenta) <= 0;
        financiarVenta.setEnabled(financiable);
        if (!financiable) financiarVenta.setSelected(false);
        int pagosIngresados = tableFormaDePago.getRowCount();
        dividirPagoVenta.setEnabled(pagosIngresados == 0);
        indicacionPago.setText(dividirPagoVenta.isSelected() && pagosIngresados < 2
                ? (pagosIngresados == 0
                        ? "Elegí el primer medio e ingresá cuánto paga con ese medio."
                        : "Elegí el segundo medio. Queda por cobrar " + formatoPesos(pendiente) + ".")
                : pendiente.signum() <= 0
                ? "Pago completo. Revisá la venta para confirmar."
                : tableFormaDePago.getRowCount() == 0
                        ? ""
                        : "Por cobrar: " + formatoPesos(pendiente));
        if (margenVenta != null) {
            disponibilidadCuenta.setText("Disponible en cuenta corriente " + formatoPesos(margenVenta)
                    + (pendiente.compareTo(margenVenta) > 0 ? " · El pendiente supera el disponible" : "")
                    + (financiarVenta.isSelected()
                            ? " · Crédito restante " + formatoPesos(margenVenta.subtract(pendiente))
                                + " · " + (saldoCuentaVenta.subtract(pendiente).signum() < 0
                                        ? "Deuda resultante " : "Saldo a favor restante ")
                                + formatoPesos(saldoCuentaVenta.subtract(pendiente).abs())
                            : ""));
        }
        indicacionPago.setVisible(!indicacionPago.getText().isBlank());
        totalResumenPago.setText(formatoPesos(total));
        ingresadoResumenPago.setText(formatoPesos(total.subtract(pendiente)));
        etiquetaPendientePago.setText(financiarVenta.isSelected() ? "A cuenta corriente:" : "Pendiente:");
        pendienteResumenPago.setText(formatoPesos(pendiente));
    }

    /** Presentación de cobros basada en las tarjetas de la versión de referencia. */
    /** Presentación de facturas: reutiliza el modelo, controles y operaciones existentes. */
    private void configurarFacturaProveedor() {
        jpRegistrarCompras.removeAll();
        jpRegistrarCompras.setOpaque(false);
        jpRegistrarCompras.setLayout(new java.awt.BorderLayout(0,4));
        JPanel cuerpoFactura=new JPanel(new MigLayout("insets 6 12 4 12, fillx, wrap 1, gapy 12", "[grow,fill]"));
        cuerpoFactura.setOpaque(false);
        jpRegistrarCompras.add(cuerpoFactura,java.awt.BorderLayout.CENTER);
        String alto = "h 34!, growx, wmin 0";
        JPanel datos = new JPanel(new MigLayout("insets 10 16 10 16, fillx, wrap 3, gapx 16, gapy 3", "[grow,fill][grow,fill][grow,fill]"));
        datos.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel titulo = new JLabel("Datos de la factura");
        titulo.putClientProperty("FlatLaf.styleClass", "seccion");
        datos.add(titulo, "span 3, gapbottom 4, wrap");
        selectorProveedorFactura=veterinaria.vista.componentes.SelectorTitularInforme.proveedoresParaFactura();
        datos.add(new JLabel("Proveedor: *"),"span 3, wrap");
        datos.add(selectorProveedorFactura,"span 3, growx, h 34!, gapbottom 6, wrap");
        selectorProveedorFactura.addPropertyChangeListener("titular",e->{
            if(e.getNewValue() instanceof Integer id) seleccionarProveedorFactura(id);
        });
        datos.add(new JLabel("N.º de factura: *"));datos.add(new JLabel("Fecha de factura: *"));datos.add(new JLabel("Total de la factura ($): *"));
        veterinaria.util.ui.DateChooserThemeSupport.calendarioVet(jdcFechaFacturaDeCompra);
        veterinaria.util.ui.DateChooserThemeSupport.aplicar(jdcFechaFacturaDeCompra);
        jdcFechaFacturaDeCompra.setDateFormatString("dd/MM/yyyy");
        datos.add(txtNumeroFactura,alto);datos.add(jdcFechaFacturaDeCompra, alto); datos.add(txtTotalFacturaCompra, alto);
        JButton vincular=new JButton("Buscar recepción"), quitar=new JButton("Quitar selección"), verRecepciones=new JButton("Ver recepciones");
        EstiloHibrido.botonesPrimarios(vincular);EstiloHibrido.botonesSutiles(quitar);
        EstiloHibrido.estilizarAccionOperacion(verRecepciones,"ver_recibo.svg");
        EstiloHibrido.iconosBoton("buscar_primario.svg",vincular);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg",quitar);
        JPanel enlaces=new JPanel(new MigLayout("insets 0,fillx,gapx 8","[grow,fill][][][]"));
        enlaces.setOpaque(false);enlaces.add(resumenRecepciones);enlaces.add(vincular,"h 34!");enlaces.add(verRecepciones,"h 34!");enlaces.add(quitar,"h 34!");
        datos.add(enlaces,"span 3, growx, gaptop 5, wrap");
        vincular.addActionListener(e->buscarRecepcionFactura());
        quitar.addActionListener(e->limpiarRecepcionesFactura());
        verRecepciones.addActionListener(e->mostrarRecepcionesFactura());
        jcbProveedorCompra.addActionListener(e->{
            ProveedorItem elegido=(ProveedorItem)jcbProveedorCompra.getSelectedItem();
            if(elegido!=null&&elegido.getIdProveedor()!=null&&elegido.getIdProveedor()!=0)
                selectorProveedorFactura.mostrarProveedor(elegido.getIdProveedor(),elegido.toString());
            else selectorProveedorFactura.mostrarProveedor(null,"");
            if(!recepcionesFactura.isEmpty()){
                limpiarRecepcionesFactura();
                txtNumeroFactura.setText("");txtTotalFacturaCompra.setText("");txtMontoFacturaCompra.setText("");
                ((DefaultTableModel)tablePagosCompra.getModel()).setRowCount(0);
            }
        });
        cuerpoFactura.add(datos, "growx");

        JPanel pagos = new JPanel(new MigLayout("insets 10 16 10 16, fillx, wrap 3, gapx 16, gapy 3", "[grow,fill][grow,fill][]"));
        pagos.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel tituloPagos = new JLabel("Pagos realizados (opcional)");
        tituloPagos.putClientProperty("FlatLaf.styleClass", "seccion");
        pagos.add(tituloPagos, "span 3, gapbottom 2, wrap");
        pagos.add(new JLabel("Si no agregás pagos, el total queda pendiente con el proveedor."), "span 3, gapbottom 5, wrap");
        pagos.add(new JLabel("Medio de pago:")); pagos.add(new JLabel("Importe del pago ($):"), "span 2, wrap");
        pagos.add(jcbMetodoDePagoCompra, alto); pagos.add(txtMontoFacturaCompra, alto);
        btnRegistrarPagoCompra.setText("Agregar pago");
        EstiloHibrido.botonesPrimarios(btnRegistrarPagoCompra);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg",btnRegistrarPagoCompra);
        EstiloHibrido.alturaAcciones(btnRegistrarPagoCompra);
        pagos.add(btnRegistrarPagoCompra, "h 34!, wrap");

        tablePagosCompra.setMinimumSize(null); tablePagosCompra.setPreferredSize(null);
        tablePagosCompra.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        EstiloHibrido.tablaClientes(tablePagosCompra, -1);
        tablePagosCompra.setFillsViewportHeight(true);
        tablePagosCompra.setRowHeight(28);
        tablePagosCompra.getColumnModel().getColumn(1).setCellRenderer(new TableGradientCell(-1) {
            @Override public java.awt.Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foco, int fila, int col) {
                super.getTableCellRendererComponent(t,v,sel,foco,fila,col);
                setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
                if(v instanceof Number n) setText(MoneyUtil.formatPesos(new BigDecimal(n.toString())));
                return this;
            }
        });
        scroll4.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll4.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll4.setWheelScrollingEnabled(false);
        pagos.add(EstiloHibrido.tablaRedondeada(scroll4), "span 3, growx, h 92!, gaptop 7, wrap");
        PaginacionTablas paginasCompra = new PaginacionTablas(tablePagosCompra, new JTextField(), 2);
        paginasCompra.preservarRenderizadoresPersonalizados();
        paginasCompra.activarTamanoAdaptable();
        JPanel controlesCompra = paginasCompra.getControles();
        controlesCompra.setOpaque(false);
        JPanel piePagos = new JPanel(new MigLayout("insets 0, fillx, gapx 8", "[grow,fill][pref][grow,fill]"));
        piePagos.setOpaque(false);
        piePagos.add(controlesCompra, "cell 1 0, alignx center");
        btnLimpiarPagosCompras.setText("Limpiar pagos");
        EstiloHibrido.botonesSutiles(btnLimpiarPagosCompras);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg",btnLimpiarPagosCompras);
        piePagos.add(btnLimpiarPagosCompras, "cell 2 0, alignx right");
        pagos.add(piePagos, "span 3, growx, gaptop 3, wrap");
        JLabel resumen = new JLabel();
        JLabel resumenPendiente = new JLabel();
        resumen.setFont(resumen.getFont().deriveFont(java.awt.Font.BOLD));
        resumenPendiente.setFont(resumenPendiente.getFont().deriveFont(java.awt.Font.BOLD));
        Runnable actualizar = () -> {
            BigDecimal total = BigDecimal.ZERO, pagado = BigDecimal.ZERO;
            try { BigDecimal v = leerImporteProveedor(txtTotalFacturaCompra.getText()); if(v!=null)total=v; }
            catch (RuntimeException ex) { /* El total se valida al guardar. */ }
            var modelo = tablePagosCompra.getModel();
            for(int i=0;i<modelo.getRowCount();i++){
                Object v=modelo.getValueAt(i,1);
                if(v instanceof Number n)pagado=pagado.add(new BigDecimal(n.toString()));
            }
            resumen.setText("Pagado: "+MoneyUtil.formatPesos(pagado));
            resumenPendiente.setText("Saldo pendiente: "+MoneyUtil.formatPesos(total.subtract(pagado)));
        };
        tablePagosCompra.getModel().addTableModelListener(e->actualizar.run());
        txtTotalFacturaCompra.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e){actualizar.run();}
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e){actualizar.run();}
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e){actualizar.run();}
        });
        actualizar.run();
        JPanel totalesFactura = new JPanel(new MigLayout("insets 0, fillx, gapx 28", "[pref][pref][grow]"));
        totalesFactura.setOpaque(false);
        totalesFactura.add(resumen);
        totalesFactura.add(resumenPendiente);
        pagos.add(totalesFactura, "span 3, growx, gaptop 4, wrap");
        cuerpoFactura.add(pagos, "growx");

        JPanel acciones = EstiloHibrido.filaAcciones();
        ((java.awt.FlowLayout) acciones.getLayout()).setAlignment(java.awt.FlowLayout.RIGHT);
        btnRegistrarCompra.setText("Registrar factura");
        EstiloHibrido.botonesPrimarios(btnRegistrarCompra);
        EstiloHibrido.iconosBoton("guardar_disquete.svg",btnRegistrarCompra);
        EstiloHibrido.estilizarAccionOperacion(btnCancelarCompra,"cancelar_usuario.svg");
        EstiloHibrido.alturaAcciones(btnCancelarCompra,btnRegistrarCompra);
        acciones.add(btnCancelarCompra); acciones.add(btnRegistrarCompra);
        jpRegistrarCompras.add(acciones,java.awt.BorderLayout.SOUTH);
    }

    private void seleccionarProveedorFactura(Integer id){
        if(id==null)return;
        for(int i=1;i<jcbProveedorCompra.getItemCount();i++){
            ProveedorItem item=jcbProveedorCompra.getItemAt(i);
            if(id.equals(item.getIdProveedor())){
                if(jcbProveedorCompra.getSelectedIndex()!=i)jcbProveedorCompra.setSelectedIndex(i);
                else selectorProveedorFactura.mostrarProveedor(id,item.toString());
                return;
            }
        }
        Proveedor p=operandoProveedor.buscarProveedorPorId(id);
        if(p==null||!"Activo".equalsIgnoreCase(java.util.Objects.toString(p.getEstado(),"").trim())){
            selectorProveedorFactura.mostrarProveedor(null,"");
            JOptionPane.showMessageDialog(this,"El proveedor ya no está disponible.");return;
        }
        ProveedorItem item=new ProveedorItem(id,java.util.Objects.toString(p.getRazonSocial(),"Proveedor "+id));
        jcbProveedorCompra.addItem(item);jcbProveedorCompra.setSelectedItem(item);
    }
    private void limpiarRecepcionesFactura(){
        recepcionesFactura.clear();
        resumenRecepciones.setText("Sin recepción vinculada");
        resumenRecepciones.setToolTipText(null);
    }
    private BigDecimal totalRecepcionesFactura(){
        BigDecimal total=BigDecimal.ZERO;
        for(var r:recepcionesFactura)for(var it:r.getItems()){
            if(it.getPrecioCostoUnitario()==null)return null;
            total=total.add(it.getPrecioCostoUnitario().multiply(BigDecimal.valueOf(it.getCantidadRecibida())));
        }
        return total;
    }
    private void agregarRecepcionFactura(veterinaria.entidad.CompraRecepcion r){
        if(recepcionesFactura.stream().anyMatch(x->x.getIdCompraRecepcion().equals(r.getIdCompraRecepcion())))return;
        String ref=java.util.Objects.toString(r.getNumeroFactura(),"").strip();
        String actual=txtNumeroFactura.getText().strip();
        if(!ref.isEmpty()&&!actual.isEmpty()&&!ref.equalsIgnoreCase(actual)){
            JOptionPane.showMessageDialog(this,"La recepción corresponde a otro número de factura.");return;
        }
        BigDecimal previo=totalRecepcionesFactura(), ingresado=null;
        try{ingresado=leerImporteProveedor(txtTotalFacturaCompra.getText());}catch(RuntimeException ex){}
        boolean sugerir=txtTotalFacturaCompra.getText().isBlank()||(!recepcionesFactura.isEmpty()&&previo!=null&&ingresado!=null&&previo.compareTo(ingresado)==0);
        recepcionesFactura.add(r);
        if(actual.isEmpty()&&!ref.isEmpty())txtNumeroFactura.setText(ref);
        BigDecimal total=totalRecepcionesFactura();
        if(sugerir&&total!=null&&total.signum()>0)txtTotalFacturaCompra.setText(MoneyUtil.format(total));
        else if(sugerir&&total==null)txtTotalFacturaCompra.setText("");
        String ids=recepcionesFactura.stream().map(x->"#"+x.getIdCompraRecepcion()+" / OC "+x.getOrden().getNumeroOrden()).collect(java.util.stream.Collectors.joining(", "));
        resumenRecepciones.setText(recepcionesFactura.size()==1?"Recepción #"+r.getIdCompraRecepcion()+" / OC "+r.getOrden().getNumeroOrden():recepcionesFactura.size()+" recepciones vinculadas");
        resumenRecepciones.setToolTipText(ids+(total==null?" | Costos incompletos":" | Costo informado: "+MoneyUtil.formatPesos(total)));
    }
    private void mostrarRecepcionesFactura(){
        if(recepcionesFactura.isEmpty()){JOptionPane.showMessageDialog(this,"No hay recepciones vinculadas.");return;}
        DefaultTableModel m=new DefaultTableModel(new String[]{"Recepción / OC","Producto","Cantidad","Costo unitario","Subtotal"},0){
            @Override public boolean isCellEditable(int r,int c){return false;}
        };
        for(var r:recepcionesFactura)for(var it:r.getItems()){
            BigDecimal costo=it.getPrecioCostoUnitario();
            m.addRow(new Object[]{"#"+r.getIdCompraRecepcion()+" / "+r.getOrden().getNumeroOrden(),it.getProducto().getNombre(),it.getCantidadRecibida(),
                costo==null?"Sin informar":MoneyUtil.formatPesos(costo),
                costo==null?"—":MoneyUtil.formatPesos(costo.multiply(BigDecimal.valueOf(it.getCantidadRecibida())))});
        }
        JTable t=new JTable(m);EstiloHibrido.tablaClientes(t,-1);
        t.getColumnModel().getColumn(1).setPreferredWidth(210);
        JScrollPane sp=new JScrollPane(t,JScrollPane.VERTICAL_SCROLLBAR_NEVER,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setWheelScrollingEnabled(false);JTextField filtro=new JTextField();
        JPanel p=new JPanel(new MigLayout("insets 8,fillx,wrap 1","[grow,fill]"));
        p.add(new JLabel("Mercadería recibida — no se volverá a ingresar al stock."));
        filtro.putClientProperty("JTextField.placeholderText","Buscar producto u orden");
        p.add(filtro,"h 34!");p.add(sp,"w 740!,h 230!");
        PaginacionTablas pag=new PaginacionTablas(t,filtro,7,0,1);pag.activarTamanoAdaptable();p.add(pag.getControles());
        BigDecimal total=totalRecepcionesFactura();
        p.add(new JLabel(total==null?"Hay costos sin informar. Verificá el importe del comprobante.":"Costo total informado: "+MoneyUtil.formatPesos(total)+" | Verificá el total real de la factura."));
        JOptionPane.showMessageDialog(this,p,"Recepciones asociadas",JOptionPane.PLAIN_MESSAGE);
    }
    private void buscarRecepcionFactura(){
        ProveedorItem p=(ProveedorItem)jcbProveedorCompra.getSelectedItem();
        if(p==null||p.getIdProveedor()==0){JOptionPane.showMessageDialog(this,"Seleccioná primero el proveedor.");return;}
        try{
            var disponibles=new CompraProveedorDAO().recepcionesDisponibles(p.getIdProveedor()).stream()
                .filter(r->recepcionesFactura.stream().noneMatch(x->x.getIdCompraRecepcion().equals(r.getIdCompraRecepcion()))).toList();
            if(disponibles.isEmpty()){JOptionPane.showMessageDialog(this,"No hay recepciones confirmadas sin factura vinculada.");return;}
            DefaultTableModel m=new DefaultTableModel(new String[]{"Recepción","Orden de compra","Remito","Factura informada"},0){
                @Override public boolean isCellEditable(int r,int c){return false;}
            };
            for(var r:disponibles)m.addRow(new Object[]{r.getIdCompraRecepcion(),r.getOrden().getNumeroOrden(),r.getNumeroRemito(),r.getNumeroFactura()});
            JTable t=new JTable(m);EstiloHibrido.tablaClientes(t,-1);
            t.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
            JScrollPane sp=new JScrollPane(t,JScrollPane.VERTICAL_SCROLLBAR_NEVER,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);sp.setWheelScrollingEnabled(false);
            JTextField filtro=new JTextField();
            JPanel panel=new JPanel(new MigLayout("insets 8,fillx,wrap 1","[grow,fill]"));
            panel.add(new JLabel("Seleccioná una recepción. Podés agregar otras de la misma factura."));
            filtro.putClientProperty("JTextField.placeholderText","Buscar recepción, orden o factura");
            panel.add(filtro,"h 34!");panel.add(sp,"w 650!,h 230!");
            PaginacionTablas pag=new PaginacionTablas(t,filtro,7,0,1,2,3);pag.activarTamanoAdaptable();panel.add(pag.getControles());
            if(JOptionPane.showConfirmDialog(this,panel,"Buscar recepción",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION&&t.getSelectedRow()>=0)
                agregarRecepcionFactura(disponibles.get(t.convertRowIndexToModel(t.getSelectedRow())));
        }catch(RuntimeException ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"Recepciones",JOptionPane.ERROR_MESSAGE);}
    }
    public void prepararFacturaDesdeRecepcion(veterinaria.entidad.CompraRecepcion r){
        if(!soloFacturasProveedor||!sesion.puede("FormCajaRegistradora.GUARDAR")||r==null)return;
        btnComprasActionPerformed(null);
        Integer id=r.getOrden().getProveedor().getIdProveedor();
        for(int i=0;i<jcbProveedorCompra.getItemCount();i++){
            ProveedorItem item=(ProveedorItem)jcbProveedorCompra.getItemAt(i);
            if(java.util.Objects.equals(id,item.getIdProveedor())){
                jcbProveedorCompra.setSelectedIndex(i);agregarRecepcionFactura(r);break;
            }
        }
        sincronizarVistaCaja();
    }

    private void configurarCobrosCuentaCorriente() {
        jpRegistrarCobros.removeAll();
        jpRegistrarCobros.setLayout(new MigLayout("insets 12, fill, wrap 1, gapy 12",
                "[grow,fill]", "[][grow,fill][]"));
        String alto = "h " + EstiloHibrido.ALTO_BOTON_ACCION + "!";

        JPanel cliente = new JPanel(new MigLayout("insets 12, fillx, gapx 8", "[0:pref,grow,fill][][]"));
        cliente.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel tituloCliente = new JLabel("Cliente");
        tituloCliente.putClientProperty("FlatLaf.styleClass", "seccion");
        cliente.add(tituloCliente, "span, wrap");
        cliente.add(new JLabel("Cliente:"), "span, wrap");
        configurarCampoInformativo(clienteCobroVisible);
        clienteCobroVisible.putClientProperty("JTextField.placeholderText", "Seleccionar cliente");
        buscarClienteCobroBoton = new JButton("Buscar");
        limpiarClienteCobroBoton = new JButton("Limpiar");
        EstiloHibrido.botonesPrimarios(buscarClienteCobroBoton, btnRegistrarCobro);
        EstiloHibrido.botonesSutiles(limpiarClienteCobroBoton);
        EstiloHibrido.iconosBoton("buscar_primario.svg", buscarClienteCobroBoton);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiarClienteCobroBoton);
        EstiloHibrido.dimensionBuscarInforme(buscarClienteCobroBoton);
        EstiloHibrido.alturaAcciones(limpiarClienteCobroBoton, btnRegistrarCobro, btnCancelarRegistroVenta1);
        buscarClienteCobroBoton.addActionListener(e -> buscarClienteParaCobro());
        limpiarClienteCobroBoton.addActionListener(e -> limpiarClienteParaCobro());
        cliente.add(clienteCobroVisible, alto + ", growx, wmin 0");
        cliente.add(limpiarClienteCobroBoton);
        cliente.add(buscarClienteCobroBoton, "wrap");
        jpRegistrarCobros.add(cliente, "growx");

        JPanel importes = new JPanel(new MigLayout("insets 12, fill, gapx 16, gapy 8, wrap 2",
                "[grow,fill][grow,fill]", "[][][][grow,fill]"));
        importes.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel tituloImportes = new JLabel("Importes");
        tituloImportes.putClientProperty("FlatLaf.styleClass", "seccion");
        importes.add(tituloImportes, "span, wrap");
        importes.add(new JLabel("Saldo:"));
        importes.add(new JLabel("Monto a cobrar:"));
        configurarCampoInformativo(txtSaldoCuentaCorriente);
        txtMontoPagoCC.setHorizontalAlignment(JTextField.RIGHT);
        importes.add(txtSaldoCuentaCorriente, alto + ", growx, wmin 0");
        importes.add(txtMontoPagoCC, alto + ", growx, wmin 0");
        tableCuentaCorriente.setMinimumSize(null);
        tableCuentaCorriente.setPreferredSize(null);
        tableCuentaCorriente.setFillsViewportHeight(true);
        tableCuentaCorriente.setRowHeight(32);
        tableCuentaCorriente.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        EstiloHibrido.tablaClientes(tableCuentaCorriente, -1);
        int[] anchos = {85, 360, 160, 140, 145};
        for (int i = 0; i < anchos.length; i++) {
            tableCuentaCorriente.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
            tableCuentaCorriente.getColumnModel().getColumn(i).setCellRenderer(new TableGradientCell(-1));
        }
        TableGradientCell importeRenderer = new TableGradientCell(-1) {
            @Override public java.awt.Component getTableCellRendererComponent(JTable tabla,
                    Object valor, boolean seleccionado, boolean foco, int fila, int columna) {
                super.getTableCellRendererComponent(tabla, valor, seleccionado, foco, fila, columna);
                setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
                if (valor instanceof BigDecimal monto) setText(formatoPesos(monto));
                return this;
            }
        };
        tableCuentaCorriente.getColumnModel().getColumn(4).setCellRenderer(importeRenderer);
        scroll3.setPreferredSize(new java.awt.Dimension(400, 220));
        importes.add(EstiloHibrido.tablaRedondeada(scroll3), "span, grow, hmin 150");
        jpRegistrarCobros.add(importes, "grow");

        JPanel acciones = EstiloHibrido.filaAcciones();
        btnRegistrarCobro.setText("Revisar y confirmar pago");
        EstiloHibrido.botonesSecundarios(btnCancelarRegistroVenta1);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", btnCancelarRegistroVenta1);
        acciones.add(btnCancelarRegistroVenta1);
        acciones.add(btnRegistrarCobro);
        jpRegistrarCobros.add(acciones, "growx");
    }

    private void buscarClienteParaCobro() {
        if (!buscarClienteCobroBoton.isEnabled()) return;
        try {
            List<Cliente> clientes = new CuentaCorrienteControlador().buscarTodasLasCuentasCorrientes()
                    .stream().filter(MoraCuentaCorrienteService::admiteCobro)
                    .map(CuentaCorriente::getCliente).filter(Objects::nonNull)
                    .filter(cliente -> cliente.getPersona() != null).toList();
            mostrarSelectorVenta("Buscar cliente", "Nombre, apellido o DNI",
                    new String[]{"Nombre", "Apellido", "DNI", "Teléfono"},
                    clientes.stream().map(cliente -> new Object[]{cliente.getPersona().getNombre(),
                        cliente.getPersona().getApellido(), cliente.getPersona().getDni(),
                        cliente.getPersona().getTelefono()}).toList(), List.of(), fila -> {
                Cliente cliente = clientes.get(fila);
                String nombre = cliente.getPersona().getNombre() + " " + cliente.getPersona().getApellido();
                // Conservar el selector interno usado por las validaciones y el servicio de cobro.
                ClienteItem item = new ClienteItem(cliente.getIdCliente(), nombre);
                // El combo no editable solo admite elementos de su modelo.
                boolean encontrado = false;
                for (int i = 0; i < jcbClienteCobro.getItemCount(); i++) {
                    if (Objects.equals(jcbClienteCobro.getItemAt(i).getIdCliente(), cliente.getIdCliente())) {
                        jcbClienteCobro.setSelectedIndex(i);
                        encontrado = true;
                        break;
                    }
                }
                if (!encontrado) {
                    jcbClienteCobro.addItem(item);
                    jcbClienteCobro.setSelectedItem(item);
                }
                if (txtMontoPagoCC.isEnabled()) SwingUtilities.invokeLater(txtMontoPagoCC::requestFocusInWindow);
            });
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "No se pudieron consultar los clientes: " + ex.getMessage(),
                    "Cobros de cuenta corriente", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void limpiarClienteParaCobro() {
        if (jcbClienteCobro.getItemCount() > 0) jcbClienteCobro.setSelectedIndex(0);
        clienteCobroVisible.setText("");
        txtSaldoCuentaCorriente.setText("");
        txtMontoPagoCC.setText("");
        ((DefaultTableModel) tableCuentaCorriente.getModel()).setRowCount(0);
        actualizarAccionesCobro(false);
    }

    private void actualizarAccionesCobro(boolean tieneDeuda) {
        txtMontoPagoCC.setEnabled(tieneDeuda && permisoCobrarCuenta);
        btnRegistrarCobro.setEnabled(tieneDeuda && permisoCobrarCuenta);
        if (buscarClienteCobroBoton != null) {
            buscarClienteCobroBoton.setEnabled(clienteCobroVisible.getText().isBlank());
        }
        if (limpiarClienteCobroBoton != null) {
            limpiarClienteCobroBoton.setEnabled(!clienteCobroVisible.getText().isBlank());
        }
    }

    private void buscarClienteVenta() {
        List<Cliente> clientes = operandoCliente.buscarClientesActivos();
        mostrarSelectorVenta("Buscar cliente", "Nombre, apellido o DNI",
                new String[]{"Nombre", "Apellido", "DNI", "Teléfono"}, clientes.stream().map(c ->
                        new Object[]{c.getPersona().getNombre(), c.getPersona().getApellido(),
                            c.getPersona().getDni(), c.getPersona().getTelefono()}).toList(), List.of(), fila -> {
            Cliente cliente = clientes.get(fila);
            clienteVentaId = cliente.getIdCliente();
            titularVenta.setText(cliente.getPersona().getNombre() + " " + cliente.getPersona().getApellido());
        });
    }

    private void buscarProductoVenta() {
        List<Producto> productos = operandoProducto.buscarProductosDisponiblesParaVenta();
        mostrarSelectorVenta("Buscar producto", "Código o nombre",
                new String[]{"Código", "Producto", "Rubro", "Stock", "Precio unitario"},
                productos.stream().map(p -> new Object[]{p.getCodigo(), p.getNombre(),
                        p.getRubro(), p.getStock(), precioSinDescuento(p)}).toList(),
                productos, fila -> {
            Producto seleccionado = productos.get(fila);
            productoVentaId = seleccionado.getIdProducto();
            productoVentaSeleccionado.setText(seleccionado.getCodigo() + " - " + seleccionado.getNombre());
            SwingUtilities.invokeLater(txtCantidadVenta::requestFocusInWindow);
        });
    }

    private String precioSinDescuento(Producto producto) {
        try {
            VentaProducto valores = new VentaProducto();
            calcularMontosProductoUnitario(valores, producto, 1, false);
            return formatoPesos(valores.getMontoTotalUnitario());
        } catch (IllegalArgumentException ex) {
            return "—";
        }
    }

    private void restablecerProductoVenta() {
        productoVentaId = null;
        productoVentaSeleccionado.setText("");
        txtCantidadVenta.setText("1");
    }

    private String proveedorDeProducto(Producto producto) {
        Proveedor proveedor = producto.getProveedor();
        return proveedor == null ? "" : Objects.toString(proveedor.getRazonSocial(), "");
    }

    private void mostrarSelectorVenta(String titulo, String ayuda, String[] columnas,
            List<Object[]> filas, List<Producto> productos, java.util.function.IntConsumer aceptar) {
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(this), titulo,
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel cuerpo = new JPanel(new MigLayout("insets 14, fill, wrap", "[grow,fill]", (columnas.length == 5 ? "[][][][grow,fill][]" : "[][grow,fill][]")));
        JTextField filtro = new JTextField();
        filtro.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT, ayuda);
        DefaultTableModel modelo = new DefaultTableModel(columnas, 0) {
            @Override public boolean isCellEditable(int fila, int columna) { return false; }
        };
        filas.forEach(modelo::addRow);
        JTable tabla = new JTable(modelo);
        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowHeight(32);
        tabla.setDefaultRenderer(Object.class, new TableGradientCell(-1));
        EstiloHibrido.tablaClientes(tabla, -1);
        boolean buscarCodigo = "Código".equals(columnas[0]);
        int[] columnasBusqueda = buscarCodigo ? new int[]{0, 1} : new int[]{0, 1, 2};
        PaginacionTablas paginas = new PaginacionTablas(tabla, filtro, 8, columnasBusqueda);
        paginas.preservarRenderizadoresPersonalizados();
        filtro.setLayout(new java.awt.BorderLayout());
        filtro.add(paginas.getBotonLimpiar(), java.awt.BorderLayout.EAST);
        if (buscarCodigo) {
            JPanel busqueda = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill][]"));
            JButton buscar = new JButton("Buscar");
            EstiloHibrido.botonesSecundarios(buscar);
            buscar.addActionListener(e -> paginas.actualizar());
            busqueda.add(new JLabel("Código o nombre:"));
            busqueda.add(filtro, "h 34px!");
            busqueda.add(buscar, "h 34px!");
            cuerpo.add(busqueda, "growx");
            JPanel filtros = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill][][grow,fill]"));
            javax.swing.JComboBox<String> rubro = new javax.swing.JComboBox<>();
            javax.swing.JComboBox<String> proveedor = new javax.swing.JComboBox<>();
            rubro.addItem("Todos");
            proveedor.addItem("Todos");
            productos.stream().map(Producto::getRubro).filter(Objects::nonNull)
                    .filter(r -> !r.isBlank()).distinct().sorted().forEach(rubro::addItem);
            productos.stream().map(this::proveedorDeProducto).filter(n -> !n.isBlank())
                    .distinct().sorted().forEach(proveedor::addItem);
            Runnable filtrar = () -> paginas.establecerFiltroAdicional(fila -> {
                Producto p = productos.get(fila);
                return (rubro.getSelectedIndex() == 0 || Objects.equals(rubro.getSelectedItem(), p.getRubro()))
                        && (proveedor.getSelectedIndex() == 0
                            || Objects.equals(proveedor.getSelectedItem(), proveedorDeProducto(p)));
            });
            rubro.addActionListener(e -> filtrar.run());
            proveedor.addActionListener(e -> filtrar.run());
            filtros.add(new JLabel("Rubro:"));
            filtros.add(rubro, "h 34px!");
            filtros.add(new JLabel("Proveedor:"));
            filtros.add(proveedor, "h 34px!");
            cuerpo.add(filtros, "growx");
            cuerpo.add(new JLabel("Solo productos disponibles. Precio unitario antes de descuentos."));
        } else {
            cuerpo.add(filtro, "h 34px!");
        }
        cuerpo.add(new JScrollPane(tabla), buscarCodigo ? "w 560:760, h 175:250, grow" : "w 650, h 285, grow");
        if (buscarCodigo) paginas.activarTamanoAdaptable();

        JButton cancelar = new JButton("Cancelar");
        JButton seleccionar = new JButton("Seleccionar");
        EstiloHibrido.botonesSecundarios(cancelar);
        EstiloHibrido.botonesPrimarios(seleccionar);
        seleccionar.setEnabled(false);
        tabla.getSelectionModel().addListSelectionListener(e -> seleccionar.setEnabled(tabla.getSelectedRow() >= 0));
        cancelar.addActionListener(e -> dialogo.dispose());
        seleccionar.addActionListener(e -> {
            int fila = tabla.getSelectedRow();
            if (fila >= 0) {
                aceptar.accept(tabla.convertRowIndexToModel(fila));
                dialogo.dispose();
            }
        });
        tabla.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && tabla.rowAtPoint(e.getPoint()) >= 0) seleccionar.doClick();
            }
        });
        filtro.addActionListener(e -> {
            if (buscarCodigo && !filtro.getText().isBlank()) {
                for (int fila = 0; fila < tabla.getRowCount(); fila++) {
                    if (filtro.getText().strip().equalsIgnoreCase(Objects.toString(tabla.getValueAt(fila, 0), ""))) {
                        tabla.setRowSelectionInterval(fila, fila);
                        break;
                    }
                }
            }
            if (tabla.getRowCount() == 1) tabla.setRowSelectionInterval(0, 0);
            seleccionar.doClick();
        });
        JPanel pie = new JPanel(new MigLayout("insets 0, fillx", "[grow][][]"));
        pie.add(paginas.getControles(), "align center");
        pie.add(cancelar, "h 34px!");
        pie.add(seleccionar, "h 34px!");
        cuerpo.add(pie, "growx");
        dialogo.setContentPane(cuerpo);
        dialogo.pack();
        dialogo.setLocationRelativeTo(dialogo.getOwner());
        SwingUtilities.invokeLater(filtro::requestFocusInWindow);
        dialogo.setVisible(true);
    }

    /**
     * Evita errores de parseo ("12.075,00") unificando: - Input: solo números y
     * '.' (se acepta ',' y se normaliza a '.') - Display: siempre 2 decimales
     * estilo estándar (12075.00)
     */
    private void configurarCamposMonetarios() {
        // Campos donde el usuario escribe montos
        configurarImporteFactura(txtMontoInicialCaja);
        configurarImporteFactura(txtMontoCierreCaja);
        // Este campo acepta formato argentino (7.602,00); el filtro antiguo lo corrompía.
        configurarMontoVentaConFormatoAutomatico();
        aplicarFiltroMonetario(txtMontoPagoCC);
        configurarImporteFactura(txtTotalFacturaCompra);
        configurarImporteFactura(txtMontoFacturaCompra);

        // Alinear y separar visualmente todas las columnas de la venta.
        // El espacio interior evita que Descuento y Cantidad se vean unidos.
        javax.swing.table.DefaultTableCellRenderer ventasCentrado =
                new TableGradientCell(-1) {
            @Override
            public java.awt.Component getTableCellRendererComponent(
                    javax.swing.JTable tabla, Object valor, boolean seleccionado,
                    boolean foco, int fila, int columna) {
                super.getTableCellRendererComponent(tabla, valor, seleccionado, foco, fila, columna);
                setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
                setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 9, 0, 9));
                if (valor instanceof Number && columna != 5 && columna != 7) {
                    setText(formatoPesos(BigDecimal.valueOf(((Number) valor).doubleValue())));
                }
                return this;
            }
        };
        tableVentas.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_ALL_COLUMNS);
        EstiloHibrido.tablaClientes(tableVentas, -1);
        for (int columna = 0; columna < tableVentas.getColumnCount(); columna++) {
            tableVentas.getColumnModel().getColumn(columna).setCellRenderer(ventasCentrado);
        }
        javax.swing.table.DefaultTableCellRenderer cabeceraCentrada =
                (javax.swing.table.DefaultTableCellRenderer) tableVentas.getTableHeader().getDefaultRenderer();
        cabeceraCentrada.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);

        javax.swing.table.DefaultTableCellRenderer dineroRenderer =
                new TableGradientCell(-1);
        dineroRenderer.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        if (tableFormaDePago.getColumnCount() > 1) {
            tableFormaDePago.getColumnModel().getColumn(1).setCellRenderer(dineroRenderer);
        }

        EstiloHibrido.tablaClientes(tableFormaDePago, -1);
        tableFormaDePago.getColumnModel().getColumn(0).setPreferredWidth(190);
        tableFormaDePago.getColumnModel().getColumn(1).setPreferredWidth(120);
        tableFormaDePago.getColumnModel().getColumn(2).setPreferredWidth(470);

        // Los totales los calcula la venta. No se editan ni se reformatean al salir del campo.
        configurarCampoInformativo(txtSaldoPendiente);
        configurarCampoInformativo(txtSubtotalVenta);
        configurarCampoInformativo(txtDescuentoVenta);
        configurarCampoInformativo(txtIvaVenta);
        configurarCampoInformativo(txtTotalVenta);
        configurarCampoInformativo(txtIngresoCierreCaja);
        configurarCampoInformativo(txtEgresosCierreCaja);

    }

    /**
     * Mantiene visible, en tiempo real, la diferencia entre el efectivo contado
     * y el efectivo esperado. La diferencia puede ser positiva (sobrante) o
     * negativa (faltante), por eso el campo calculado no usa MoneyDocumentFilter.
     */
    private void configurarCalculoDiferenciaCierre() {
        if (txtMontoCierreCaja == null) {
            return;
        }
        txtMontoCierreCaja.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                actualizarDiferenciaCierre();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                actualizarDiferenciaCierre();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                actualizarDiferenciaCierre();
            }
        });
    }

    private void actualizarDiferenciaCierre() {
        lbEgreso.setText("Diferencia:");
        txtEgresosCierreCaja.setForeground(javax.swing.UIManager.getColor("TextField.foreground"));
        btnRegistrarCierreCaja.setEnabled(false);
        try {
            BigDecimal contado = leerImporteProveedor(txtMontoCierreCaja.getText());
            BigDecimal esperado = leerImporteProveedor(txtIngresoCierreCaja.getText());
            BigDecimal diferencia = contado.subtract(esperado);
            txtEgresosCierreCaja.setText(MoneyUtil.format(diferencia));
            if (diferencia.signum() != 0) {
                boolean faltante = diferencia.signum() < 0;
                lbEgreso.setText(faltante ? "Diferencia (faltante):" : "Diferencia (sobrante):");
                boolean oscuro = com.formdev.flatlaf.FlatLaf.isLafDark();
                txtEgresosCierreCaja.setForeground(new java.awt.Color(faltante
                        ? (oscuro ? 0xF18D8D : 0xA32626) : (oscuro ? 0xA7D784 : 0x236C35)));
            } else {
                lbEgreso.setText("Diferencia (sin diferencia):");
            }
            btnRegistrarCierreCaja.setEnabled(sesion != null && sesion.isAdministrador());
        } catch (IllegalArgumentException ex) {
            txtEgresosCierreCaja.setText("");
        }
    }

    private void configurarPanelesSesionCaja() {
        configurarPanelSesionCaja(jpAperturaCaja, false);
        configurarPanelSesionCaja(jpCierreCaja, true);
    }

    private void configurarPanelSesionCaja(JPanel panel, boolean cierre) {
        panel.removeAll();
        panel.setOpaque(false);
        panel.setLayout(new java.awt.BorderLayout(0, 12));
        JPanel cuerpo = new JPanel(new MigLayout("insets 12 16 12 16, fillx, wrap 1, gapy 12", "[grow,fill]"));
        cuerpo.setOpaque(false);
        JPanel datos = new JPanel(new MigLayout("insets 18, fillx, wrap 3, gapx 18, gapy 8",
                "[grow,fill][grow,fill][grow,fill]"));
        datos.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel titulo = new JLabel(cierre ? "Arqueo de efectivo" : "Fondo inicial");
        titulo.putClientProperty("FlatLaf.styleClass", "seccion");
        datos.add(titulo, "span 3, wrap");
        datos.add(new JLabel(cierre
                ? "Contá el efectivo físico disponible antes de confirmar el cierre."
                : "Ingresá el efectivo disponible al iniciar las operaciones."), "span 3, gapbottom 8, wrap");
        if (cierre) {
            datos.add(lbIngreso); datos.add(lbMontoFinal); datos.add(lbEgreso);
            for (JTextField campo : new JTextField[]{txtIngresoCierreCaja, txtEgresosCierreCaja}) {
                campo.putClientProperty("JTextField.leadingComponent", new JLabel(" $ "));
                campo.setFont(campo.getFont().deriveFont(java.awt.Font.BOLD, 16f));
            }
            datos.add(txtIngresoCierreCaja, "h 40!, growx, wmin 0");
            datos.add(txtMontoCierreCaja, "h 40!, growx, wmin 0");
            datos.add(txtEgresosCierreCaja, "h 40!, growx, wmin 0, wrap");
            datos.add(new JLabel("Si existe un sobrante o faltante, se solicitará el motivo antes de registrar el cierre."),
                    "span 3, gaptop 10, wrap");
        } else {
            lbMontoInicial.setText("Efectivo inicial: *");
            datos.add(lbMontoInicial, "span 3, wrap");
            datos.add(txtMontoInicialCaja, "span 3, w 280!, h 40!, wrap");
        }
        cuerpo.add(datos, "growx");
        JButton guardar = cierre ? btnRegistrarCierreCaja : btnRegistrarAperturaCaja;
        JButton cancelar = cierre ? btnCancelarCierreCaja : btnCancelarAperturaCaja;
        guardar.setText(cierre ? "Registrar cierre" : "Registrar apertura");
        EstiloHibrido.botonesPrimarios(guardar);
        EstiloHibrido.iconosBoton("guardar_disquete.svg", guardar);
        EstiloHibrido.estilizarAccionOperacion(cancelar, "cancelar_usuario.svg");
        EstiloHibrido.alturaAcciones(cancelar, guardar);
        JPanel acciones = EstiloHibrido.filaAcciones();
        ((java.awt.FlowLayout) acciones.getLayout()).setAlignment(java.awt.FlowLayout.RIGHT);
        acciones.add(cancelar); acciones.add(guardar);
        cuerpo.add(acciones, "growx");
        panel.add(cuerpo, java.awt.BorderLayout.NORTH);
    }

    /**
     * Ingreso de efectivo en pesos enteros: 9, 90, 900, 9.000,00.
     * Se conserva la precisión decimal para los importes precargados
     * y para los pagos calculados por el sistema.
     */
    private void configurarCampoInformativo(JTextField campo) {
        campo.setEditable(false);
        campo.setFocusable(false);
        campo.setCursor(java.awt.Cursor.getDefaultCursor());
    }

    private BigDecimal leerImporteAgrupado(JTextField campo) {
        return MoneyUtil.parse(campo.getText().replace(".", ""));
    }

    private void agruparMilesAlEscribir(JTextField campo) {
        ((AbstractDocument) campo.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override public void insertString(FilterBypass fb, int inicio, String texto, AttributeSet atributos)
                    throws BadLocationException {
                replace(fb, inicio, 0, texto, atributos);
            }
            @Override public void remove(FilterBypass fb, int inicio, int largo) throws BadLocationException {
                replace(fb, inicio, largo, "", null);
            }
            @Override public void replace(FilterBypass fb, int inicio, int largo, String texto, AttributeSet atributos)
                    throws BadLocationException {
                String anterior = fb.getDocument().getText(0, fb.getDocument().getLength());
                String prefijo = anterior.substring(0, inicio) + Objects.toString(texto, "");
                String valor = (prefijo + anterior.substring(inicio + largo)).replace(".", "");
                if (!valor.matches("[0-9]*(,[0-9]{0,2})?")) return;
                int coma = valor.indexOf(',');
                String enteros = coma < 0 ? valor : valor.substring(0, coma);
                String agrupado = enteros.replaceAll("(?<=\\d)(?=(\\d{3})+$)", ".")
                        + (coma < 0 ? "" : valor.substring(coma));
                fb.replace(0, anterior.length(), agrupado, atributos);
                int caracteres = prefijo.replace(".", "").length();
                int cursor = 0;
                while (cursor < agrupado.length() && caracteres > 0) {
                    if (agrupado.charAt(cursor++) != '.') caracteres--;
                }
                campo.setCaretPosition(cursor);
            }
        });
    }

    /** Importe en pesos argentinos, con la misma agrupación que Ventas.
     * El símbolo es decorativo: nunca forma parte del importe almacenado.
     * Seleccionar todo al entrar permite reemplazar el importe con la primera tecla
     * sin perder un valor precargado por el mero hecho de recorrer el formulario.
     */
    private void configurarImporteFactura(JTextField campo) {
        campo.putClientProperty("JTextField.leadingComponent",new JLabel(" $ "));
        agruparMilesAlEscribir(campo);
        campo.addFocusListener(new java.awt.event.FocusAdapter(){
            @Override public void focusGained(java.awt.event.FocusEvent e){
                SwingUtilities.invokeLater(()->{if(campo.isFocusOwner())campo.selectAll();});
            }
            @Override public void focusLost(java.awt.event.FocusEvent e){
                if(campo.getText().isBlank())return;
                try{campo.setText(MoneyUtil.format(leerImporteProveedor(campo.getText())));}
                catch(IllegalArgumentException ex){/* Validar antes de registrar. */}
            }
        });
    }

    private void configurarMontoVentaConFormatoAutomatico() {
        agruparMilesAlEscribir(txtMontoFormaDePago);
        txtMontoFormaDePago.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                SwingUtilities.invokeLater(() -> txtMontoFormaDePago.selectAll());
            }
        });
        txtMontoFormaDePago.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusLost(java.awt.event.FocusEvent e) {
                try {
                    txtMontoFormaDePago.setText(MoneyUtil.format(leerImporteAgrupado(txtMontoFormaDePago)));
                } catch (IllegalArgumentException ex) {
                    // El pago valida el importe antes de agregarlo.
                }
            }
        });
    }

    private void aplicarFiltroMonetario(javax.swing.JTextField field) {
        if (field == null) {
            return;
        }
        if (field.getDocument() instanceof AbstractDocument) {
            ((AbstractDocument) field.getDocument()).setDocumentFilter(new MoneyDocumentFilter());
        }
        normalizarEnFocusLost(field);
    }

    private void normalizarEnFocusLost(javax.swing.JTextField field) {
        if (field == null) {
            return;
        }
        field.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                String raw = field.getText();
                if (raw == null) {
                    return;
                }
                raw = raw.trim();
                if (raw.isEmpty()) {
                    return;
                }
                try {
                    BigDecimal v = MoneyUtil.parse(raw);
                    field.setText(MoneyUtil.format(v));
                } catch (Exception ignore) {
                    // si el usuario ingresó algo inválido, lo dejamos tal cual y validará donde corresponda
                }
            }
        });
    }

    /**
     * DocumentFilter para permitir únicamente: - dígitos - un solo '.' decimal
     * - convierte ',' a '.' - ignora separadores de miles (.) adicionales
     */
    private static class MoneyDocumentFilter extends DocumentFilter {

        @Override
        public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr) throws BadLocationException {
            if (string == null) {
                return;
            }
            replace(fb, offset, 0, string, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
            if (text == null) {
                return;
            }
            String current = fb.getDocument().getText(0, fb.getDocument().getLength());
            String before = current.substring(0, offset);
            String after = current.substring(offset + length);

            String incoming = text.replace(',', '.');

            // permitir solo dígitos y '.'
            incoming = incoming.replaceAll("[^0-9.]", "");

            // construir el candidato
            String candidate = before + incoming + after;

            // si hay más de un punto, mantener solo el primero como decimal
            int firstDot = candidate.indexOf('.');
            if (firstDot != -1) {
                String left = candidate.substring(0, firstDot + 1);
                String right = candidate.substring(firstDot + 1).replace(".", "");
                candidate = left + right;
            }

            // aplicar: reemplazar por el incoming "limpio" pero respetando corrección del candidato
            // Para simplificar, seteamos todo el documento al candidate final.
            fb.remove(0, fb.getDocument().getLength());
            fb.insertString(0, candidate, attrs);
        }
    }

    private void configurarAtajosReimpresion() {
        javax.swing.InputMap im = this.getInputMap(javax.swing.JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        javax.swing.ActionMap am = this.getActionMap();

        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F8, 0), "REIMPRIMIR_RECIBO");
        am.put("REIMPRIMIR_RECIBO", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                reimprimirReciboPorId();
            }
        });

        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F9, 0), "REIMPRIMIR_COBRO_CC");
        am.put("REIMPRIMIR_COBRO_CC", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                reimprimirCobroCCPorId();
            }
        });
    }

    private boolean puedeReimprimir() {
        // Permiso fino (si no existe en el esquema actual, SesionUsuario.puede suele devolver true)
        return Application.getSesionUsuario().puede("FormCajaRegistradora.REIMPRIMIR_COMPROBANTES");
    }

    private void reimprimirReciboPorId() {
        if (!puedeReimprimir()) {
            JOptionPane.showMessageDialog(this, "No tiene permiso para reimprimir comprobantes.");
            return;
        }
        String input = JOptionPane.showInputDialog(this, "Ingrese ID de Recibo a reimprimir:");
        if (input == null) {
            return;
        }
        input = input.trim();
        if (input.isEmpty()) {
            return;
        }
        try {
            long id = Long.parseLong(input);
            File pdf = comprobantePdf.generarReciboVentaPdf(id);
            AuditoriaLogger.evento("REIMPRESION_RECIBO_VENTA", "idRecibo=" + id + " file=" + pdf.getAbsolutePath(), usuario);
            abrirPdf(pdf);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo reimprimir el recibo: " + ex.getMessage());
        }
    }

    private void reimprimirCobroCCPorId() {
        if (!puedeReimprimir()) {
            JOptionPane.showMessageDialog(this, "No tiene permiso para reimprimir comprobantes.");
            return;
        }
        String input = JOptionPane.showInputDialog(this, "Ingrese ID de Movimiento (Cobro CC) a reimprimir:");
        if (input == null) {
            return;
        }
        input = input.trim();
        if (input.isEmpty()) {
            return;
        }
        try {
            int id = Integer.parseInt(input);
            File pdf = comprobantePdf.generarComprobanteCobroCuentaCorrientePdf(id);
            AuditoriaLogger.evento("REIMPRESION_COBRO_CC", "idMovimiento=" + id + " file=" + pdf.getAbsolutePath(), usuario);
            abrirPdf(pdf);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo reimprimir el comprobante: " + ex.getMessage());
        }
    }

    private void abrirPdf(File pdf) {
        try {
            if (pdf != null && pdf.exists()) {
                comprobantePdf.abrirArchivo(pdf);
            }
        } catch (Exception ex) {
            AppLog.warning(FormCajaRegistradora.class, "No se pudo abrir el PDF generado: " + ex.getMessage(), ex);
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Vista previa del PDF", JOptionPane.ERROR_MESSAGE);
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jpHadear = new javax.swing.JPanel();
        jSeparator1 = new javax.swing.JSeparator();
        lbCajaRegistradora = new javax.swing.JLabel();
        btnCerrarCaja = new javax.swing.JButton();
        btnAbrirCaja = new javax.swing.JButton();
        btnVentas = new javax.swing.JButton();
        btnCobros = new javax.swing.JButton();
        btnCompras = new javax.swing.JButton();
        btnPagosProveedores = new javax.swing.JButton();
        jpAperturaCaja = new javax.swing.JPanel();
        lbApertura = new javax.swing.JLabel();
        jSeparator2 = new javax.swing.JSeparator();
        txtMontoInicialCaja = new javax.swing.JTextField();
        lbMontoInicial = new javax.swing.JLabel();
        lbSingoP = new javax.swing.JLabel();
        btnRegistrarAperturaCaja = new javax.swing.JButton();
        btnCancelarAperturaCaja = new javax.swing.JButton();
        jpCierreCaja = new javax.swing.JPanel();
        lbCierreCaja = new javax.swing.JLabel();
        jSeparator3 = new javax.swing.JSeparator();
        txtMontoCierreCaja = new javax.swing.JTextField();
        lbMontoFinal = new javax.swing.JLabel();
        lbSignoPeso = new javax.swing.JLabel();
        lbIngreso = new javax.swing.JLabel();
        lbSignoPeso1 = new javax.swing.JLabel();
        txtIngresoCierreCaja = new javax.swing.JTextField();
        btnRegistrarCierreCaja = new javax.swing.JButton();
        lbEgreso = new javax.swing.JLabel();
        lbSignoPeso2 = new javax.swing.JLabel();
        txtEgresosCierreCaja = new javax.swing.JTextField();
        btnCancelarCierreCaja = new javax.swing.JButton();
        jpRegistrarVentas = new javax.swing.JPanel();
        jLabel6 = new javax.swing.JLabel();
        jSeparator4 = new javax.swing.JSeparator();
        lbCliente = new javax.swing.JLabel();
        jcbClienteVenta = new javax.swing.JComboBox<>();
        lbProducto = new javax.swing.JLabel();
        jcbProductoVenta = new javax.swing.JComboBox<>();
        lbCantidad = new javax.swing.JLabel();
        txtCantidadVenta = new javax.swing.JTextField();
        btnAgregarProductoVenta = new javax.swing.JButton();
        scroll1 = new javax.swing.JScrollPane();
        tableVentas = new veterinaria.vista.table.AutoTable();
        lbSubTotal = new javax.swing.JLabel();
        txtSubtotalVenta = new javax.swing.JTextField();
        lbDescuento = new javax.swing.JLabel();
        lbIva = new javax.swing.JLabel();
        lbTotal = new javax.swing.JLabel();
        txtTotalVenta = new javax.swing.JTextField();
        txtIvaVenta = new javax.swing.JTextField();
        jSeparator7 = new javax.swing.JSeparator();
        txtDescuentoVenta = new javax.swing.JTextField();
        btnConfirmarVenta = new javax.swing.JButton();
        btnLimpiarVenta = new javax.swing.JButton();
        jpFormaDePago = new javax.swing.JPanel();
        lbFormaDePago1 = new javax.swing.JLabel();
        lbFormaDePago = new javax.swing.JLabel();
        jcbMetodoDePago = new javax.swing.JComboBox<>();
        txtMontoFormaDePago = new javax.swing.JTextField();
        lbMontoDesc = new javax.swing.JLabel();
        scroll2 = new javax.swing.JScrollPane();
        tableFormaDePago = new javax.swing.JTable();
        btnLimpiarPagos = new javax.swing.JButton();
        btnCancelarRegistroVenta = new javax.swing.JButton();
        btnRegistrarVenta = new javax.swing.JButton();
        btnAgregarMetodoPago = new javax.swing.JButton();
        txtSaldoPendiente = new javax.swing.JTextField();
        lbMontoDesc1 = new javax.swing.JLabel();
        jSeparator9 = new javax.swing.JSeparator();
        lbSignoPeso3 = new javax.swing.JLabel();
        lbSignoPeso4 = new javax.swing.JLabel();
        jpRegistrarCobros = new javax.swing.JPanel();
        jSeparator8 = new javax.swing.JSeparator();
        lbFormaDePago2 = new javax.swing.JLabel();
        jcbClienteCobro = new javax.swing.JComboBox<>();
        lbCliente1 = new javax.swing.JLabel();
        txtMontoPagoCC = new javax.swing.JTextField();
        lbSignoPeso5 = new javax.swing.JLabel();
        lbMontoDesc2 = new javax.swing.JLabel();
        scroll3 = new javax.swing.JScrollPane();
        tableCuentaCorriente = new javax.swing.JTable();
        btnRegistrarCobro = new javax.swing.JButton();
        txtSaldoCuentaCorriente = new javax.swing.JTextField();
        lbMontoDesc3 = new javax.swing.JLabel();
        lbSignoPeso6 = new javax.swing.JLabel();
        btnCancelarRegistroVenta1 = new javax.swing.JButton();
        jpInfoCaja = new javax.swing.JPanel();
        jSeparator5 = new javax.swing.JSeparator();
        lbFechaDesc = new javax.swing.JLabel();
        lblFechaActual = new javax.swing.JLabel();
        lblHoraActual = new javax.swing.JLabel();
        lbUsuarioDesc = new javax.swing.JLabel();
        lblUsuario = new javax.swing.JLabel();
        lbEstadoCajaDesc = new javax.swing.JLabel();
        lblEstadoCaja = new javax.swing.JLabel();
        jpRegistrarCompras = new javax.swing.JPanel();
        jSeparator10 = new javax.swing.JSeparator();
        lbCompras = new javax.swing.JLabel();
        jcbProveedorCompra = new javax.swing.JComboBox<>();
        lbProveedorCompra = new javax.swing.JLabel();
        lbNumeroFactura = new javax.swing.JLabel();
        txtMontoFacturaCompra = new javax.swing.JTextField();
        lbSignoPesoCompra = new javax.swing.JLabel();
        lbMontoCompra = new javax.swing.JLabel();
        scroll4 = new javax.swing.JScrollPane();
        tablePagosCompra = new javax.swing.JTable();
        btnRegistrarPagoCompra = new javax.swing.JButton();
        txtTotalFacturaCompra = new javax.swing.JTextField();
        lbTotalFacturaCompra = new javax.swing.JLabel();
        lbSignoPeso8 = new javax.swing.JLabel();
        btnCancelarCompra = new javax.swing.JButton();
        lbFormaDePagoCompra = new javax.swing.JLabel();
        jcbMetodoDePagoCompra = new javax.swing.JComboBox<>();
        btnRegistrarCompra = new javax.swing.JButton();
        txtNumeroFactura = new javax.swing.JTextField();
        lbNumeroFacturaCompra = new javax.swing.JLabel();
        jdcFechaFacturaDeCompra = new com.toedter.calendar.JDateChooser();
        lbFechaFacturaCompra = new javax.swing.JLabel();
        btnLimpiarPagosCompras = new javax.swing.JButton();

        lbCajaRegistradora.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        lbCajaRegistradora.setText("Movimientos de Caja");

        btnCerrarCaja.setText("Cerrar Caja");
        btnCerrarCaja.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCerrarCajaActionPerformed(evt);
            }
        });

        btnAbrirCaja.setText("Abrir Caja");
        btnAbrirCaja.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnAbrirCajaActionPerformed(evt);
            }
        });

        btnVentas.setText("Ventas");
        btnVentas.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVentasActionPerformed(evt);
            }
        });

        btnCobros.setText("Cobros");
        btnCobros.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCobrosActionPerformed(evt);
            }
        });

        btnCompras.setText("Compras");
        btnCompras.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnComprasActionPerformed(evt);
            }
        });

        btnPagosProveedores.setText("Pagar proveedores");
        btnPagosProveedores.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                registrarPagoDeudaProveedor();
            }
        });

        javax.swing.GroupLayout jpHadearLayout = new javax.swing.GroupLayout(jpHadear);
        jpHadear.setLayout(jpHadearLayout);
        jpHadearLayout.setHorizontalGroup(
            jpHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpHadearLayout.createSequentialGroup()
                .addComponent(jSeparator1)
                .addContainerGap())
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpHadearLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbCajaRegistradora)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(btnAbrirCaja)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnCerrarCaja)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnVentas)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnCobros)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnCompras)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnPagosProveedores)
                .addGap(8, 8, 8))
        );
        jpHadearLayout.setVerticalGroup(
            jpHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHadearLayout.createSequentialGroup()
                .addContainerGap(19, Short.MAX_VALUE)
                .addGroup(jpHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(btnCerrarCaja)
                        .addComponent(btnAbrirCaja)
                        .addComponent(btnVentas)
                        .addComponent(btnCobros)
                        .addComponent(btnCompras)
                        .addComponent(btnPagosProveedores))
                    .addComponent(lbCajaRegistradora))
                .addGap(10, 10, 10)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        lbApertura.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        lbApertura.setText("Apertura de Caja");

        lbMontoInicial.setText("Monto Inicial:");

        lbSingoP.setText("$");

        btnRegistrarAperturaCaja.setText("Registrar Apertura Caja");
        btnRegistrarAperturaCaja.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRegistrarAperturaCajaActionPerformed(evt);
            }
        });

        btnCancelarAperturaCaja.setText("Cancelar");
        btnCancelarAperturaCaja.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCancelarAperturaCajaActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpAperturaCajaLayout = new javax.swing.GroupLayout(jpAperturaCaja);
        jpAperturaCaja.setLayout(jpAperturaCajaLayout);
        jpAperturaCajaLayout.setHorizontalGroup(
            jpAperturaCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpAperturaCajaLayout.createSequentialGroup()
                .addGroup(jpAperturaCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jSeparator2)
                    .addGroup(jpAperturaCajaLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jpAperturaCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpAperturaCajaLayout.createSequentialGroup()
                                .addGap(6, 6, 6)
                                .addComponent(lbSingoP)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(jpAperturaCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(jpAperturaCajaLayout.createSequentialGroup()
                                        .addComponent(lbMontoInicial)
                                        .addGap(0, 0, Short.MAX_VALUE))
                                    .addGroup(jpAperturaCajaLayout.createSequentialGroup()
                                        .addComponent(txtMontoInicialCaja, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(btnRegistrarAperturaCaja)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(btnCancelarAperturaCaja, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE))))
                            .addGroup(jpAperturaCajaLayout.createSequentialGroup()
                                .addComponent(lbApertura)
                                .addGap(0, 0, Short.MAX_VALUE)))))
                .addContainerGap())
        );
        jpAperturaCajaLayout.setVerticalGroup(
            jpAperturaCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpAperturaCajaLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbApertura, javax.swing.GroupLayout.PREFERRED_SIZE, 20, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(lbMontoInicial)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpAperturaCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(txtMontoInicialCaja, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbSingoP)
                    .addComponent(btnRegistrarAperturaCaja)
                    .addComponent(btnCancelarAperturaCaja))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        lbCierreCaja.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        lbCierreCaja.setText("Cierre de Caja");

        lbMontoFinal.setText("Efectivo contado:");

        lbSignoPeso.setText("$");

        lbIngreso.setText("Efectivo esperado:");

        lbSignoPeso1.setText("$");

        btnRegistrarCierreCaja.setText("Registrar Cierre Caja");
        btnRegistrarCierreCaja.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRegistrarCierreCajaActionPerformed(evt);
            }
        });

        lbEgreso.setText("Diferencia:");

        lbSignoPeso2.setText("$");

        btnCancelarCierreCaja.setText("Cancelar");
        btnCancelarCierreCaja.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCancelarCierreCajaActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpCierreCajaLayout = new javax.swing.GroupLayout(jpCierreCaja);
        jpCierreCaja.setLayout(jpCierreCajaLayout);
        jpCierreCajaLayout.setHorizontalGroup(
            jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpCierreCajaLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator3)
                    .addGroup(jpCierreCajaLayout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addComponent(lbSignoPeso)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbMontoFinal)
                            .addComponent(txtMontoCierreCaja, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(18, 18, 18)
                        .addComponent(lbSignoPeso1)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txtIngresoCierreCaja, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbIngreso))
                        .addGap(18, 18, 18)
                        .addComponent(lbSignoPeso2)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpCierreCajaLayout.createSequentialGroup()
                                .addGap(3, 3, 3)
                                .addComponent(lbEgreso))
                            .addComponent(txtEgresosCierreCaja, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnRegistrarCierreCaja, javax.swing.GroupLayout.PREFERRED_SIZE, 152, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnCancelarCierreCaja, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addContainerGap())
                    .addGroup(jpCierreCajaLayout.createSequentialGroup()
                        .addComponent(lbCierreCaja)
                        .addGap(0, 0, Short.MAX_VALUE))))
        );
        jpCierreCajaLayout.setVerticalGroup(
            jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpCierreCajaLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbCierreCaja)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpCierreCajaLayout.createSequentialGroup()
                        .addComponent(jSeparator3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGroup(jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpCierreCajaLayout.createSequentialGroup()
                                .addGap(1, 1, 1)
                                .addComponent(lbMontoFinal)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(txtMontoCierreCaja, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(lbSignoPeso)))
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(btnRegistrarCierreCaja)
                                .addComponent(btnCancelarCierreCaja))))
                    .addGroup(jpCierreCajaLayout.createSequentialGroup()
                        .addComponent(lbIngreso)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(txtIngresoCierreCaja, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbSignoPeso1)))
                    .addGroup(jpCierreCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGroup(jpCierreCajaLayout.createSequentialGroup()
                            .addGap(22, 22, 22)
                            .addComponent(lbSignoPeso2, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpCierreCajaLayout.createSequentialGroup()
                            .addComponent(lbEgreso)
                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                            .addComponent(txtEgresosCierreCaja, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        jLabel6.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        jLabel6.setText("Registro de Ventas");

        lbCliente.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbCliente.setText("Cliente:");

        lbProducto.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbProducto.setText("Producto:");

        lbCantidad.setText("Cantidad:");

        btnAgregarProductoVenta.setText("Agregar");
        btnAgregarProductoVenta.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnAgregarProductoVentaActionPerformed(evt);
            }
        });

        scroll1.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableVentas.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Código", "Producto", "Precio Unit. s/IVA", "IVA ($)", "Descuento ($)", "Cantidad", "Total", "Stock"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableVentas.setMinimumSize(new java.awt.Dimension(848, 220));
        tableVentas.setPreferredSize(new java.awt.Dimension(848, 220));
        tableVentas.getTableHeader().setReorderingAllowed(false);
        scroll1.setViewportView(tableVentas);

        lbSubTotal.setText("Subtotal:");

        lbDescuento.setText("Descuento:");

        lbIva.setText("IVA:");

        lbTotal.setText("Total productos:");

        btnConfirmarVenta.setText("Confirmar");
        btnConfirmarVenta.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnConfirmarVentaActionPerformed(evt);
            }
        });

        btnLimpiarVenta.setText("Limpiar");
        btnLimpiarVenta.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnLimpiarVentaActionPerformed(evt);
            }
        });

        lbFormaDePago1.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbFormaDePago1.setText("Forma de Pago:");

        lbFormaDePago.setText("Metodo de Pago:");

        lbMontoDesc.setText("Importe a cubrir:");

        scroll2.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableFormaDePago.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Medio de pago", "Importe", "Detalle del pago"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableFormaDePago.setRowHeight(28);
        tableFormaDePago.setFillsViewportHeight(false);
        tableFormaDePago.getTableHeader().setReorderingAllowed(false);
        scroll2.setViewportView(tableFormaDePago);
        scroll2.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll2.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        btnLimpiarPagos.setText("Limpiar");
        btnLimpiarPagos.setToolTipText("Limpiar los pagos de la venta");
        btnLimpiarPagos.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnLimpiarPagosActionPerformed(evt);
            }
        });

        btnCancelarRegistroVenta.setText("Cancelar");
        btnCancelarRegistroVenta.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCancelarRegistroVentaActionPerformed(evt);
            }
        });

        btnRegistrarVenta.setText("Registrar Venta");
        btnRegistrarVenta.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRegistrarVentaActionPerformed(evt);
            }
        });

        btnAgregarMetodoPago.setText("Agregar");
        btnAgregarMetodoPago.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnAgregarMetodoPagoActionPerformed(evt);
            }
        });

        txtSaldoPendiente.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        txtSaldoPendiente.setForeground(javax.swing.UIManager.getColor("TextField.foreground"));
        txtSaldoPendiente.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                txtSaldoPendienteMouseClicked(evt);
            }
        });

        lbMontoDesc1.setText("Saldo:");

        lbSignoPeso3.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        lbSignoPeso3.setText("$");

        lbSignoPeso4.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        lbSignoPeso4.setText("$");

        javax.swing.GroupLayout jpFormaDePagoLayout = new javax.swing.GroupLayout(jpFormaDePago);
        jpFormaDePago.setLayout(jpFormaDePagoLayout);
        jpFormaDePagoLayout.setHorizontalGroup(
            jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbFormaDePago1)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbFormaDePago)
                            .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                                .addComponent(jcbMetodoDePago, javax.swing.GroupLayout.PREFERRED_SIZE, 328, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(lbSignoPeso4, javax.swing.GroupLayout.PREFERRED_SIZE, 12, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbMontoDesc)
                            .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                                .addComponent(txtMontoFormaDePago, javax.swing.GroupLayout.PREFERRED_SIZE, 95, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(btnAgregarMetodoPago)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(lbSignoPeso3, javax.swing.GroupLayout.PREFERRED_SIZE, 14, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(3, 3, 3)
                        .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbMontoDesc1, javax.swing.GroupLayout.PREFERRED_SIZE, 58, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(txtSaldoPendiente, javax.swing.GroupLayout.PREFERRED_SIZE, 95, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpFormaDePagoLayout.createSequentialGroup()
                        .addComponent(btnLimpiarPagos, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnCancelarRegistroVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(4, 4, 4)
                        .addComponent(btnRegistrarVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
            .addComponent(scroll2)
            .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                    .addGap(3, 3, 3)
                    .addComponent(jSeparator9, javax.swing.GroupLayout.DEFAULT_SIZE, 830, Short.MAX_VALUE)
                    .addGap(3, 3, 3)))
        );
        jpFormaDePagoLayout.setVerticalGroup(
            jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(lbFormaDePago1)
                .addGap(18, 18, 18)
                .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                        .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(lbFormaDePago)
                            .addComponent(lbMontoDesc))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jcbMetodoDePago, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(txtMontoFormaDePago, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(btnAgregarMetodoPago)
                            .addComponent(lbSignoPeso4, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(scroll2, javax.swing.GroupLayout.PREFERRED_SIZE, 117, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(btnRegistrarVenta)
                            .addComponent(btnCancelarRegistroVenta)
                            .addComponent(btnLimpiarPagos)))
                    .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                        .addComponent(lbMontoDesc1)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(txtSaldoPendiente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbSignoPeso3, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)))))
            .addGroup(jpFormaDePagoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpFormaDePagoLayout.createSequentialGroup()
                    .addGap(29, 29, 29)
                    .addComponent(jSeparator9, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap(209, Short.MAX_VALUE)))
        );

        javax.swing.GroupLayout jpRegistrarVentasLayout = new javax.swing.GroupLayout(jpRegistrarVentas);
        jpRegistrarVentas.setLayout(jpRegistrarVentasLayout);
        jpRegistrarVentasLayout.setHorizontalGroup(
            jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(scroll1)
                    .addComponent(jpFormaDePago, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                                .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                                        .addComponent(jcbProductoVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 500, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbCantidad)
                                            .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                                                .addComponent(txtCantidadVenta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addComponent(btnAgregarProductoVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 83, javax.swing.GroupLayout.PREFERRED_SIZE))))
                                    .addComponent(jcbClienteVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 316, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                                        .addGap(6, 6, 6)
                                        .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbProducto)
                                            .addComponent(lbCliente))))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jSeparator4))
                            .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                                .addComponent(jLabel6)
                                .addGap(0, 0, Short.MAX_VALUE))
                            .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                                .addComponent(lbSubTotal)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtSubtotalVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(lbDescuento)
                                .addGap(12, 12, 12)
                                .addComponent(txtDescuentoVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(12, 12, 12)
                                .addComponent(lbIva)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(txtIvaVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(27, 27, 27)
                                .addComponent(lbTotal)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtTotalVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(btnLimpiarVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 83, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(btnConfirmarVenta)))))
                .addContainerGap())
            .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpRegistrarVentasLayout.createSequentialGroup()
                    .addComponent(jSeparator7, javax.swing.GroupLayout.DEFAULT_SIZE, 836, Short.MAX_VALUE)
                    .addContainerGap()))
        );
        jpRegistrarVentasLayout.setVerticalGroup(
            jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel6)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                        .addComponent(lbCliente)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbClienteVenta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                                .addComponent(lbProducto)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jcbProductoVenta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                                .addComponent(lbCantidad)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(txtCantidadVenta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(btnAgregarProductoVenta))))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(scroll1, javax.swing.GroupLayout.PREFERRED_SIZE, 136, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbSubTotal)
                    .addComponent(lbDescuento)
                    .addComponent(lbIva)
                    .addComponent(lbTotal)
                    .addComponent(txtSubtotalVenta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txtTotalVenta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txtIvaVenta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txtDescuentoVenta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(btnConfirmarVenta)
                    .addComponent(btnLimpiarVenta))
                .addGap(20, 20, 20)
                .addComponent(jpFormaDePago, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(9, Short.MAX_VALUE))
            .addGroup(jpRegistrarVentasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpRegistrarVentasLayout.createSequentialGroup()
                    .addGap(286, 286, 286)
                    .addComponent(jSeparator7, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap(302, Short.MAX_VALUE)))
        );

        lbFormaDePago2.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        lbFormaDePago2.setText("Registro de Cobros Cuenta Corriente:");

        lbCliente1.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbCliente1.setText("Cliente:");

        lbSignoPeso5.setText("$");

        lbMontoDesc2.setText("Monto:");

        scroll3.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableCuentaCorriente.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Código", "Descripción", "Tipo Movimiento", "Fecha", "Monto"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableCuentaCorriente.setMinimumSize(new java.awt.Dimension(848, 220));
        tableCuentaCorriente.setPreferredSize(new java.awt.Dimension(848, 220));
        tableCuentaCorriente.getTableHeader().setReorderingAllowed(false);
        scroll3.setViewportView(tableCuentaCorriente);
        if (tableCuentaCorriente.getColumnModel().getColumnCount() > 0) {
            tableCuentaCorriente.getColumnModel().getColumn(1).setHeaderValue("Descripción");
            tableCuentaCorriente.getColumnModel().getColumn(2).setHeaderValue("Tipo Movimiento");
            tableCuentaCorriente.getColumnModel().getColumn(3).setHeaderValue("Fecha");
        }

        btnRegistrarCobro.setText("Registrar pago");
        btnRegistrarCobro.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRegistrarCobroActionPerformed(evt);
            }
        });

        lbMontoDesc3.setText("Saldo:");

        lbSignoPeso6.setText("$");

        btnCancelarRegistroVenta1.setText("Cancelar");
        btnCancelarRegistroVenta1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCancelarRegistroVenta1ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpRegistrarCobrosLayout = new javax.swing.GroupLayout(jpRegistrarCobros);
        jpRegistrarCobros.setLayout(jpRegistrarCobrosLayout);
        jpRegistrarCobrosLayout.setHorizontalGroup(
            jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jSeparator8)
            .addGroup(jpRegistrarCobrosLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(scroll3, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpRegistrarCobrosLayout.createSequentialGroup()
                        .addComponent(lbFormaDePago2)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(jpRegistrarCobrosLayout.createSequentialGroup()
                        .addGroup(jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbCliente1)
                            .addGroup(jpRegistrarCobrosLayout.createSequentialGroup()
                                .addComponent(jcbClienteCobro, javax.swing.GroupLayout.PREFERRED_SIZE, 316, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(lbSignoPeso6)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(txtSaldoCuentaCorriente, javax.swing.GroupLayout.PREFERRED_SIZE, 95, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbMontoDesc3))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(lbSignoPeso5, javax.swing.GroupLayout.PREFERRED_SIZE, 6, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbMontoDesc2)
                            .addComponent(txtMontoPagoCC, javax.swing.GroupLayout.PREFERRED_SIZE, 95, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(btnRegistrarCobro))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpRegistrarCobrosLayout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addComponent(btnCancelarRegistroVenta1, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
        );
        jpRegistrarCobrosLayout.setVerticalGroup(
            jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpRegistrarCobrosLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(btnRegistrarCobro)
                    .addGroup(jpRegistrarCobrosLayout.createSequentialGroup()
                        .addComponent(lbFormaDePago2)
                        .addGroup(jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpRegistrarCobrosLayout.createSequentialGroup()
                                .addGap(5, 5, 5)
                                .addComponent(jSeparator8, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(lbCliente1)
                                .addGap(5, 5, 5)
                                .addGroup(jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(jcbClienteCobro, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(lbSignoPeso6, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)))
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpRegistrarCobrosLayout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(lbMontoDesc3)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtSaldoCuentaCorriente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))))
                    .addGroup(jpRegistrarCobrosLayout.createSequentialGroup()
                        .addComponent(lbMontoDesc2)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpRegistrarCobrosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(txtMontoPagoCC, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbSignoPeso5, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll3, javax.swing.GroupLayout.PREFERRED_SIZE, 116, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnCancelarRegistroVenta1)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        lbFechaDesc.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbFechaDesc.setText("Fecha: ");

        lblFechaActual.setText("06/10/24");

        lblHoraActual.setText("08:45:00");

        lbUsuarioDesc.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbUsuarioDesc.setText("Usuario:");

        lblUsuario.setText("Samuel Alejandro");

        lbEstadoCajaDesc.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbEstadoCajaDesc.setText("Estado Caja:");

        lblEstadoCaja.setText("Caja abierta");

        javax.swing.GroupLayout jpInfoCajaLayout = new javax.swing.GroupLayout(jpInfoCaja);
        jpInfoCaja.setLayout(jpInfoCajaLayout);
        jpInfoCajaLayout.setHorizontalGroup(
            jpInfoCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpInfoCajaLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbFechaDesc)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lblFechaActual, javax.swing.GroupLayout.PREFERRED_SIZE, 72, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lblHoraActual)
                .addGap(39, 39, 39)
                .addComponent(lbUsuarioDesc)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lblUsuario)
                .addGap(92, 92, 92)
                .addComponent(lbEstadoCajaDesc)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lblEstadoCaja)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(jpInfoCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpInfoCajaLayout.createSequentialGroup()
                    .addComponent(jSeparator5, javax.swing.GroupLayout.DEFAULT_SIZE, 845, Short.MAX_VALUE)
                    .addContainerGap()))
        );
        jpInfoCajaLayout.setVerticalGroup(
            jpInfoCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpInfoCajaLayout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addGroup(jpInfoCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbFechaDesc)
                    .addComponent(lblFechaActual)
                    .addComponent(lblHoraActual)
                    .addComponent(lbUsuarioDesc)
                    .addComponent(lblUsuario)
                    .addComponent(lbEstadoCajaDesc)
                    .addComponent(lblEstadoCaja))
                .addContainerGap(19, Short.MAX_VALUE))
            .addGroup(jpInfoCajaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpInfoCajaLayout.createSequentialGroup()
                    .addContainerGap(45, Short.MAX_VALUE)
                    .addComponent(jSeparator5, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap()))
        );

        lbCompras.setFont(new java.awt.Font("Segoe UI", 1, 18)); // NOI18N
        lbCompras.setText("Compras / Salida / Egreso de Caja");

        lbProveedorCompra.setText("Proveedor:");

        lbNumeroFactura.setText("Nº Factura:");

        lbSignoPesoCompra.setText(" $");

        lbMontoCompra.setText("Monto Pago:");

        scroll4.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tablePagosCompra.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Método Pago", "Monto"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tablePagosCompra.setMinimumSize(new java.awt.Dimension(848, 220));
        tablePagosCompra.setPreferredSize(new java.awt.Dimension(848, 220));
        tablePagosCompra.getTableHeader().setReorderingAllowed(false);
        scroll4.setViewportView(tablePagosCompra);

        btnRegistrarPagoCompra.setText("Agregar Pago");
        btnRegistrarPagoCompra.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRegistrarPagoCompraActionPerformed(evt);
            }
        });

        lbTotalFacturaCompra.setText("Total Factura:");

        lbSignoPeso8.setText(" $");

        btnCancelarCompra.setText("Cancelar");
        btnCancelarCompra.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCancelarCompraActionPerformed(evt);
            }
        });

        lbFormaDePagoCompra.setText("Metodo de Pago:");

        btnRegistrarCompra.setText("Registrar Compra");
        btnRegistrarCompra.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRegistrarCompraActionPerformed(evt);
            }
        });

        lbNumeroFacturaCompra.setText("Nº Factura:");

        lbFechaFacturaCompra.setText("Fecha Factura:");

        btnLimpiarPagosCompras.setText("Limpiar Pagos");
        btnLimpiarPagosCompras.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnLimpiarPagosComprasActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpRegistrarComprasLayout = new javax.swing.GroupLayout(jpRegistrarCompras);
        jpRegistrarCompras.setLayout(jpRegistrarComprasLayout);
        jpRegistrarComprasLayout.setHorizontalGroup(
            jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jSeparator10)
            .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                        .addComponent(btnLimpiarPagosCompras)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnRegistrarCompra)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnCancelarCompra, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                        .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                                .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addComponent(lbProveedorCompra)
                                    .addComponent(lbFormaDePagoCompra)
                                    .addComponent(jcbMetodoDePagoCompra, 0, 260, Short.MAX_VALUE)
                                    .addComponent(jcbProveedorCompra, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                .addGap(18, 18, 18)
                                .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                                        .addComponent(jdcFechaFacturaDeCompra, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(18, 18, 18)
                                        .addComponent(lbSignoPesoCompra)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(txtMontoFacturaCompra, javax.swing.GroupLayout.PREFERRED_SIZE, 98, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                                        .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                                                .addComponent(txtNumeroFactura, javax.swing.GroupLayout.PREFERRED_SIZE, 105, javax.swing.GroupLayout.PREFERRED_SIZE)
                                                .addGap(18, 18, 18)
                                                .addComponent(lbSignoPeso8))
                                            .addComponent(lbNumeroFacturaCompra)
                                            .addComponent(lbFechaFacturaCompra))
                                        .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                                    .addComponent(lbTotalFacturaCompra)
                                                    .addComponent(txtTotalFacturaCompra, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                            .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                                                .addGap(6, 6, 6)
                                                .addComponent(lbMontoCompra))))))
                            .addComponent(lbCompras)
                            .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                                .addComponent(scroll4, javax.swing.GroupLayout.PREFERRED_SIZE, 514, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(btnRegistrarPagoCompra)))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        jpRegistrarComprasLayout.setVerticalGroup(
            jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbCompras)
                .addGap(5, 5, 5)
                .addComponent(jSeparator10, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                        .addComponent(lbProveedorCompra)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbProveedorCompra, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                        .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(lbTotalFacturaCompra)
                            .addComponent(lbNumeroFacturaCompra))
                        .addGap(5, 5, 5)
                        .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(txtNumeroFactura, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbSignoPeso8, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(txtTotalFacturaCompra, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addGap(12, 12, 12)
                .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(txtMontoFacturaCompra, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(lbSignoPesoCompra, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpRegistrarComprasLayout.createSequentialGroup()
                        .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(lbFechaFacturaCompra)
                            .addComponent(lbMontoCompra))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jdcFechaFacturaDeCompra, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpRegistrarComprasLayout.createSequentialGroup()
                        .addComponent(lbFormaDePagoCompra)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbMetodoDePagoCompra, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpRegistrarComprasLayout.createSequentialGroup()
                        .addComponent(scroll4, javax.swing.GroupLayout.PREFERRED_SIZE, 88, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpRegistrarComprasLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(btnCancelarCompra)
                            .addComponent(btnRegistrarCompra)
                            .addComponent(btnLimpiarPagosCompras)))
                    .addComponent(btnRegistrarPagoCompra))
                .addContainerGap())
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jpInfoCaja, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpHadear, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpRegistrarVentas, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpCierreCaja, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpAperturaCaja, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpRegistrarCobros, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addComponent(jpRegistrarCompras, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addContainerGap())))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jpHadear, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpInfoCaja, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpAperturaCaja, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpCierreCaja, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpRegistrarVentas, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpRegistrarCobros, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpRegistrarCompras, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnRegistrarAperturaCajaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRegistrarAperturaCajaActionPerformed
        if (sesion == null || !sesion.isAdministrador()) {
            JOptionPane.showMessageDialog(this, "Solo el administrador puede abrir o cerrar la caja.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (txtMontoInicialCaja.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Debe ingresar un monto de apertura de caja!");
            return;
        }
        try {
            BigDecimal monto = leerImporteProveedor(txtMontoInicialCaja.getText());
            if (monto == null || monto.signum() < 0) {
                throw new IllegalArgumentException("El monto de apertura no puede ser negativo.");
            }
            if (!operarCaja.registrarApertura(monto, usuario)) {
                throw new IllegalStateException(operarCaja.getUltimoError() == null
                        ? "No se pudo abrir la caja." : operarCaja.getUltimoError());
            }
            JOptionPane.showMessageDialog(this, "Caja abierta correctamente.");
            volverMenuCaja();
            actualizarForm();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "No se puede abrir caja", JOptionPane.WARNING_MESSAGE);
        }
    }//GEN-LAST:event_btnRegistrarAperturaCajaActionPerformed

    private void btnCerrarCajaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCerrarCajaActionPerformed
        if (sesion == null || !sesion.isAdministrador()) {
            JOptionPane.showMessageDialog(this, "Solo el administrador puede abrir o cerrar la caja.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String perm = "FormCajaRegistradora.CERRAR_CAJA";
        if (sesion != null && sesion.puede(perm)) {
            cierreDeCajaDiario();
        } else {
            JOptionPane.showMessageDialog(
                    null,
                    "No tienes permisos suficientes para cerrar caja.",
                    "Acceso restringido",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }//GEN-LAST:event_btnCerrarCajaActionPerformed

    private void btnAbrirCajaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnAbrirCajaActionPerformed
        if (sesion == null || !sesion.isAdministrador()) {
            JOptionPane.showMessageDialog(this, "Solo el administrador puede abrir o cerrar la caja.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if ("ABIERTA".equals(operarCaja.estadoCaja())) {
            JOptionPane.showMessageDialog(this, "Ya existe una sesión de caja abierta.");
            return;
        }
        jpRegistrarCobros.setVisible(false);
        jpCierreCaja.setVisible(false);
        jpRegistrarVentas.setVisible(false);
        jpRegistrarCompras.setVisible(false);
        jpAperturaCaja.setVisible(true);
        txtMontoInicialCaja.setText("0,00");
        javax.swing.SwingUtilities.invokeLater(() -> txtMontoInicialCaja.requestFocusInWindow());
    }//GEN-LAST:event_btnAbrirCajaActionPerformed

    private void btnVentasActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVentasActionPerformed
        String estadoCaja = operarCaja.estadoCaja();
        jpRegistrarCobros.setVisible(false);
        jpAperturaCaja.setVisible(false);
        jpCierreCaja.setVisible(false);
        jpRegistrarCompras.setVisible(false);

        restablecerClienteVenta();
        jpRegistrarVentas.setVisible(true);
        pasosVenta.show(jpRegistrarVentas, "productos");
        this.revalidate();
        this.repaint();
        txtCantidadVenta.setText("1");

        if (!"ABIERTA".equals(estadoCaja)) {
            JOptionPane.showMessageDialog(this,
                    "La caja está cerrada. Puede preparar una venta, pero solo podrá finalizarla si el total queda como deuda en la Cuenta Corriente del cliente. "
                    + "Para registrar un pago real debe abrir la caja.",
                    "Ventas", JOptionPane.INFORMATION_MESSAGE);
        }


    }//GEN-LAST:event_btnVentasActionPerformed

    private void btnCobrosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCobrosActionPerformed
        if (!"ABIERTA".equals(operarCaja.estadoCaja())) {
            JOptionPane.showMessageDialog(this, "No es posible acceder a Cobros. La caja aún está cerrada!");
            return;
        }
        limpiarClienteParaCobro();
        jpRegistrarCobros.setVisible(true);
        jpAperturaCaja.setVisible(false);
        jpCierreCaja.setVisible(false);
        jpRegistrarVentas.setVisible(false);
        jpRegistrarCompras.setVisible(false);
    }//GEN-LAST:event_btnCobrosActionPerformed

    private void btnAgregarProductoVentaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnAgregarProductoVentaActionPerformed
        Integer idProductoSelec = obtenerIdProductoSeleccionado();
        if (idProductoSelec == null) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un producto.");
            return;
        }

        Integer cantidadProducto = obtenerCantidadVentaValidada();
        if (cantidadProducto == null) {
            return;
        }

        producto = operandoProducto.buscarProductoPorId(idProductoSelec);
        if (producto == null) {
            JOptionPane.showMessageDialog(this, "No se encontró el producto seleccionado.");
            return;
        }

        Integer stockProducto = producto.getStock();
        if (validarStockProducto(stockProducto, cantidadProducto, idProductoSelec)) {
            try {
                // El descuento habitual del producto es opcional en cada venta.
                // No volver a consultar cuando el producto ya está en el carrito.
                boolean yaAgregado = listaProductosAVender.stream()
                        .anyMatch(v -> java.util.Objects.equals(v.getIdProducto(), idProductoSelec));
                boolean aplicarDescuento = false;
                BigDecimal porcentajeDisponible = porcentajeProducto(producto.getDescuento(),
                        "descuento", producto.getNombre(), false);
                boolean promocionVigente = producto.tienePromocionVigente(java.time.LocalDate.now());
                if (!yaAgregado && promocionVigente && porcentajeDisponible.signum() > 0) {
                    int respuesta = JOptionPane.showConfirmDialog(this,
                            "El producto \"" + producto.getNombre() + "\" tiene una promoción vigente del "
                            + porcentajeDisponible.stripTrailingZeros().toPlainString()
                            + " %.\n¿Desea aplicar el descuento a esta venta?",
                            "Promoción del producto", JOptionPane.YES_NO_OPTION,
                            JOptionPane.QUESTION_MESSAGE);
                    if (respuesta == JOptionPane.CLOSED_OPTION) return;
                    aplicarDescuento = respuesta == JOptionPane.YES_OPTION;
                } else if (!yaAgregado && porcentajeDisponible.signum() > 0) {
                    int respuesta = JOptionPane.showConfirmDialog(this,
                            "El producto \"" + producto.getNombre() + "\" tiene un descuento disponible del "
                            + porcentajeDisponible.stripTrailingZeros().toPlainString()
                            + " %. ¿Desea aplicarlo a esta venta?",
                            "Descuento del producto", JOptionPane.YES_NO_OPTION,
                            JOptionPane.QUESTION_MESSAGE);
                    if (respuesta == JOptionPane.CLOSED_OPTION) return;
                    aplicarDescuento = respuesta == JOptionPane.YES_OPTION;
                }
                if (yaAgregado) {
                    aplicarDescuento = listaProductosAVender.stream()
                            .filter(v -> java.util.Objects.equals(v.getIdProducto(), idProductoSelec))
                            .findFirst().map(v -> v.getMontoDescuentoUnitario().signum() > 0).orElse(false);
                }
                calcularMontosProductoUnitario(productoAVender, idProductoSelec,
                        cantidadProducto, aplicarDescuento);
                controlarProductosIgualesEnTabla();
                cargarProductosEnTabla(listaProductosAVender);
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(),
                        "Datos del producto", JOptionPane.WARNING_MESSAGE);
            }
        } else {
            JOptionPane.showMessageDialog(this, "No existe suficiente stock para agregar a la venta.");
        }
    }//GEN-LAST:event_btnAgregarProductoVentaActionPerformed

    private void btnCancelarAperturaCajaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarAperturaCajaActionPerformed
        txtMontoInicialCaja.setText("");
        volverMenuCaja();
    }//GEN-LAST:event_btnCancelarAperturaCajaActionPerformed

    private void btnRegistrarCierreCajaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRegistrarCierreCajaActionPerformed
        if (sesion == null || !sesion.isAdministrador()) {
            JOptionPane.showMessageDialog(this, "Solo el administrador puede abrir o cerrar la caja.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            BigDecimal contado = leerImporteProveedor(txtMontoCierreCaja.getText());
            if (contado == null || contado.signum() < 0) throw new IllegalArgumentException("El efectivo contado no puede ser negativo.");
            BigDecimal esperado = operarCaja.obtenerEfectivoEsperadoSesionAbierta();
            BigDecimal diferencia = contado.subtract(esperado);
            String motivo = null;
            if (diferencia.signum() != 0) {
                motivo = JOptionPane.showInputDialog(this,
                        "Efectivo esperado: $" + MoneyUtil.format(esperado) + "\n"
                        + "Efectivo contado: $" + MoneyUtil.format(contado) + "\n"
                        + "Diferencia: $" + MoneyUtil.format(diferencia) + "\n\n"
                        + "Indique el motivo del sobrante/faltante:", "Diferencia de caja", JOptionPane.WARNING_MESSAGE);
                if (motivo == null) return;
                if (motivo.trim().isEmpty()) throw new IllegalArgumentException("El motivo de la diferencia es obligatorio.");
            }
            if (!operarCaja.cerrarSesionAbierta(contado, motivo, usuario)) {
                throw new IllegalStateException(operarCaja.getUltimoError() == null ? "No se pudo cerrar la caja." : operarCaja.getUltimoError());
            }
            JOptionPane.showMessageDialog(this, "Caja cerrada correctamente.\nEfectivo esperado: $"
                    + MoneyUtil.format(esperado) + "\nEfectivo contado: $" + MoneyUtil.format(contado));
            volverMenuCaja(); actualizarForm();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "No se puede cerrar caja", JOptionPane.WARNING_MESSAGE);
        }
    }//GEN-LAST:event_btnRegistrarCierreCajaActionPerformed

    private void btnConfirmarVentaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnConfirmarVentaActionPerformed
        if (operandoTablas.isTableNotEmpty(tableVentas)) {
            consultarCuentaParaVenta();
            pasosVenta.show(jpRegistrarVentas, "pagos");
            calcularSaldoFormaDePago();
            txtMontoFormaDePago.setText(txtSaldoPendiente.getText());
            actualizarResumenPago();
            actualizarOfertaAjuste();
            txtMontoFormaDePago.requestFocusInWindow();
        } else {
            JOptionPane.showMessageDialog(this, "Debe agregar al menos un producto!");
        }

    }//GEN-LAST:event_btnConfirmarVentaActionPerformed

    private void btnLimpiarVentaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLimpiarVentaActionPerformed
        DefaultTableModel modelo = (DefaultTableModel) tableVentas.getModel();
        modelo.setRowCount(0);
        txtCantidadVenta.setText("1");
        txtSubtotalVenta.setText("");
        txtDescuentoVenta.setText("");
        txtIvaVenta.setText("");
        txtTotalVenta.setText("");
        descuentoMetodoPagoVenta = BigDecimal.ZERO;
        recargoMetodoPagoVenta = BigDecimal.ZERO;
        producto = new Producto();
        listaProductosAVender = new ArrayList<>();
        productoAVender = new VentaProducto();
        restablecerClienteVenta();
        restablecerProductoVenta();
        tableVentas.setEnabled(false);
    }//GEN-LAST:event_btnLimpiarVentaActionPerformed

    private void btnAgregarMetodoPagoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnAgregarMetodoPagoActionPerformed
        MetodoPagoItem mpSeleccionado = (MetodoPagoItem) jcbMetodoDePago.getSelectedItem();
        if (mpSeleccionado == null || mpSeleccionado.getIdMetodoPago() == null || mpSeleccionado.getIdMetodoPago() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un método de pago.");
            return;
        }
        try {
            BigDecimal monto = leerImporteAgrupado(txtMontoFormaDePago);
            BigDecimal pendiente = MoneyUtil.parse(txtSaldoPendiente.getText());
            if (monto == null || monto.signum() <= 0) {
                throw new IllegalArgumentException("El monto debe ser mayor a 0.");
            }
            int pagosIngresados = tableFormaDePago.getRowCount();
            boolean pagoDividido = dividirPagoVenta.isSelected();
            if (pagosIngresados >= (pagoDividido ? 2 : 1)) {
                throw new IllegalArgumentException("Usá Limpiar para volver a elegir cómo pagar.");
            }
            if (pagoDividido && pagosIngresados == 1
                    && mpSeleccionado.toString().equalsIgnoreCase(String.valueOf(tableFormaDePago.getValueAt(0, 0)))) {
                throw new IllegalArgumentException("Elegí un segundo medio de pago distinto del primero.");
            }
            if (pagoDividido && pagosIngresados == 0 && monto.compareTo(pendiente) >= 0) {
                throw new IllegalArgumentException("Ingresá un importe menor al total para el primer medio de pago.");
            }
            if ((!pagoDividido || pagosIngresados == 1) && !financiarVenta.isSelected()
                    && monto.compareTo(pendiente) < 0) {
                throw new IllegalArgumentException(pagoDividido
                        ? "El segundo pago debe cubrir el importe pendiente."
                        : "Para dividir el importe, marcá Pagar con dos medios de pago."
                            + (margenVenta != null ? " También podés cargar el saldo pendiente a cuenta corriente." : ""));
            }
            BigDecimal[] porcentajes = aplicarAjusteVenta.isSelected()
                    ? porcentajesMedioVenta(mpSeleccionado) : null;
            if (porcentajes != null && esDescuentoEfectivoProporcional(mpSeleccionado, porcentajes[0])) {
                if (monto.compareTo(pendiente) > 0) {
                    throw new IllegalArgumentException("El importe asignado a efectivo supera el saldo pendiente.");
                }
                BigDecimal descuento = monto.multiply(porcentajes[0]).movePointLeft(2)
                        .setScale(2, RoundingMode.HALF_UP);
                BigDecimal cobro = monto.subtract(descuento);
                if (cobro.signum() <= 0) {
                    throw new IllegalArgumentException("El descuento debe dejar un importe a cobrar mayor a cero.");
                }
                BigDecimal total = MoneyUtil.parse(txtTotalVenta.getText()).subtract(descuento);
                BigDecimal descuentos = MoneyUtil.parse(txtDescuentoVenta.getText()).add(descuento);
                String detalleEfectivo = solicitarEfectivoRecibido(monto, cobro, descuento);
                if (detalleEfectivo == null) return;
                descuentoMetodoPagoVenta = descuentoMetodoPagoVenta.add(descuento);
                txtTotalVenta.setText(formatoPesos(total));
                txtDescuentoVenta.setText(formatoPesos(descuentos));
                cargarMetodoPagoTabla(mpSeleccionado.toString(), cobro, detalleEfectivo, monto, descuento);
                calcularSaldoFormaDePago();
                actualizarResumenPago();
                return;
            }
            BigDecimal importeCubierto = monto;
            BigDecimal descuentoDelPago = BigDecimal.ZERO;
            // El ajuste es opcional y solo corresponde a un pago que cubre toda la venta.
            if (porcentajes != null && tableFormaDePago.getRowCount() == 0
                    && monto.compareTo(pendiente) >= 0) {
                BigDecimal descuento = pendiente.multiply(porcentajes[0])
                        .movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
                BigDecimal recargo = pendiente.multiply(porcentajes[1])
                        .movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
                BigDecimal totalAjustado = pendiente.subtract(descuento).add(recargo);
                if (totalAjustado.signum() <= 0) {
                    throw new IllegalArgumentException("La configuración genera un total de venta inválido.");
                }
                BigDecimal descuentoTotal = MoneyUtil.parse(txtDescuentoVenta.getText()).add(descuento);
                descuentoDelPago = descuento;
                descuentoMetodoPagoVenta = descuento;
                recargoMetodoPagoVenta = recargo;
                txtTotalVenta.setText(formatoPesos(totalAjustado));
                txtDescuentoVenta.setText(formatoPesos(descuentoTotal));
                pendiente = totalAjustado;
                // El importe ingresado cubre la venta. Con el ajuste se cobra el total neto.
                monto = totalAjustado;
            }
            if (monto.compareTo(pendiente) > 0) {
                throw new IllegalArgumentException("El importe a cubrir supera el saldo pendiente. Ingresá el dinero entregado en Efectivo recibido.");
            }
            String descripcion = "";
            if (esEfectivo(mpSeleccionado)) {
                descripcion = solicitarEfectivoRecibido(importeCubierto, monto, descuentoDelPago);
                if (descripcion == null) {
                    if (tableFormaDePago.getRowCount() == 0) revertirDescuentoMetodoPago();
                    return;
                }
            } else {
                descripcion = solicitarDetallePagoElectronico(mpSeleccionado, importeCubierto, monto, descuentoDelPago);
                if (descripcion == null) {
                    if (tableFormaDePago.getRowCount() == 0) revertirDescuentoMetodoPago();
                    return;
                }
            }
            cargarMetodoPagoTabla(mpSeleccionado.toString(), monto, descripcion, importeCubierto, descuentoDelPago);
            calcularSaldoFormaDePago();
            actualizarResumenPago();
        } catch (Exception ex) {
            if (tableFormaDePago.getRowCount() == 0) revertirDescuentoMetodoPago();
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Método de pago", JOptionPane.WARNING_MESSAGE);
        }
    }//GEN-LAST:event_btnAgregarMetodoPagoActionPerformed

    private String solicitarDetallePagoElectronico(MetodoPagoItem medio, BigDecimal cubierto,
            BigDecimal cobro, BigDecimal descuento) {
        String nombre = medio.toString();
        boolean billetera = nombre.equalsIgnoreCase("Billetera virtual");
        boolean credito = nombre.equalsIgnoreCase("Tarjeta de crédito");
        boolean tarjeta = credito || nombre.equalsIgnoreCase("Tarjeta de débito");
        boolean transferencia = nombre.equalsIgnoreCase("Transferencia bancaria");
        if (!billetera && !tarjeta && !transferencia) return "";

        JPanel panel = new JPanel(new MigLayout("insets 8, fillx, wrap 2", "[][315,grow,fill]"));
        JTextField referencia = new JTextField();
        JTextField terminal = new JTextField();
        JTextField autorizacion = new JTextField();
        JTextField observacion = new JTextField();
        javax.swing.JSpinner cuotas = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(1, 1, 48, 1));
        javax.swing.JComboBox<String> entidad = new javax.swing.JComboBox<>(billetera
                ? new String[]{"Mercado Pago", "Ualá", "Naranja X", "Personal Pay", "Cuenta DNI", "MODO", "Prex", "Lemon", "Otra"}
                : new String[]{"Visa", "Mastercard", "American Express", "Cabal", "Otra"});
        panel.add(new JLabel("Fecha y hora"));
        panel.add(new JLabel(java.time.LocalDateTime.now().format(
                java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))));
        panel.add(new JLabel("Importe del pago"), "span");
        panel.add(new JLabel("Importe a cubrir"));
        panel.add(new JLabel(formatoPesos(cubierto)));
        if (descuento.signum() > 0) {
            panel.add(new JLabel("Descuento"));
            panel.add(new JLabel(formatoPesos(descuento)));
        }
        panel.add(new JLabel("Importe a cobrar"));
        JLabel importe = new JLabel(formatoPesos(cobro));
        importe.setFont(importe.getFont().deriveFont(java.awt.Font.BOLD, 23f));
        panel.add(importe);
        panel.add(new JLabel("Datos de la operación"), "span");
        if (billetera || tarjeta) {
            panel.add(new JLabel(billetera ? "Billetera receptora" : "Marca de la tarjeta"));
            panel.add(entidad, "h 34px!");
        }
        if (credito) {
            panel.add(new JLabel("Cantidad de cuotas"));
            panel.add(cuotas, "w 85!, h 34px!");
        }
        if (tarjeta) {
            panel.add(new JLabel("Terminal de cobro"));
            panel.add(terminal, "h 34px!");
        }
        panel.add(new JLabel(tarjeta ? "Número de cupón / comprobante" : "Número de operación"));
        panel.add(referencia, "h 34px!");
        if (tarjeta) {
            panel.add(new JLabel("Código de autorización"));
            panel.add(autorizacion, "h 34px!");
        }
        panel.add(new JLabel("Observación"));
        panel.add(observacion, "h 34px!");

        while (mostrarDialogoVenta("Agregar pago — " + nombre, panel, "Cancelar", "Aceptar pago", referencia)) {
            if (credito) {
                try {
                    cuotas.commitEdit();
                } catch (java.text.ParseException ex) {
                    JOptionPane.showMessageDialog(this, "Ingresá una cantidad de cuotas válida.");
                    continue;
                }
            }
            String numero = referencia.getText().strip();
            String puesto = terminal.getText().strip();
            if (numero.isBlank() || (tarjeta && puesto.isBlank())) {
                JOptionPane.showMessageDialog(this, "Completá la referencia de la operación"
                        + (tarjeta ? " y la terminal de cobro." : "."));
                continue;
            }
            String detalle = (billetera || tarjeta ? entidad.getSelectedItem() + " · " : "")
                    + "Ref. " + numero + (credito ? " · " + cuotas.getValue() + " cuotas" : "")
                    + (tarjeta ? " · Terminal " + puesto : "")
                    + (autorizacion.getText().isBlank() ? "" : " · Aut. " + autorizacion.getText().strip())
                    + (observacion.getText().isBlank() ? "" : " · " + observacion.getText().strip());
            if (detalle.length() <= 255) return detalle;
            JOptionPane.showMessageDialog(this, "El detalle de la operación admite hasta 255 caracteres.");
        }
        return null;
    }

    private String solicitarEfectivoRecibido(BigDecimal cubierto, BigDecimal aCobrar,
            BigDecimal descuento) {
        JPanel panel = new JPanel(new MigLayout("insets 6, fillx, wrap 2", "[]12[310:460,grow,fill]"));
        JTextField recibido = new JTextField(MoneyUtil.format(aCobrar));
        agruparMilesAlEscribir(recibido);
        recibido.putClientProperty("JTextField.leadingComponent", new JLabel(" $ "));
        JLabel vuelto = new JLabel(formatoPesos(BigDecimal.ZERO));
        Runnable calcular = () -> {
            try {
                BigDecimal diferencia = leerImporteAgrupado(recibido).subtract(aCobrar);
                vuelto.setText(diferencia.signum() < 0
                        ? "Faltan " + formatoPesos(diferencia.abs()) : formatoPesos(diferencia));
            } catch (IllegalArgumentException ex) {
                vuelto.setText("—");
            }
        };
        recibido.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { calcular.run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { calcular.run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { calcular.run(); }
        });
        JLabel encabezadoImporte = new JLabel("Importe del pago");
        EstiloHibrido.titulos(encabezadoImporte);
        panel.add(encabezadoImporte, "span");
        panel.add(new JLabel("Importe a cubrir (solo lectura)"));
        JTextField importeCubierto = new JTextField(MoneyUtil.format(cubierto));
        importeCubierto.setEditable(false);
        importeCubierto.setFocusable(false);
        panel.add(importeCubierto, "h 34px!");
        if (descuento.signum() > 0) {
            panel.add(new JLabel("Descuento del método"));
            panel.add(new JLabel(formatoPesos(descuento)));
        }
        panel.add(new JLabel("Importe a cobrar"));
        JLabel importe = new JLabel(formatoPesos(aCobrar));
        importe.setFont(importe.getFont().deriveFont(java.awt.Font.BOLD, 23f));
        panel.add(importe);
        JLabel encabezadoOperacion = new JLabel("Datos de la operación");
        EstiloHibrido.titulos(encabezadoOperacion);
        panel.add(encabezadoOperacion, "span, gaptop 8");
        panel.add(new JLabel("Efectivo recibido: *"));
        panel.add(recibido, "h 34px!");
        panel.add(new JLabel("Vuelto a entregar"));
        panel.add(vuelto);
        JTextField observacion = new JTextField();
        panel.add(new JLabel("Observación:"));
        panel.add(observacion, "h 34px!");
        while (true) {
            if (!mostrarDialogoVenta("Agregar pago — Efectivo", panel, "Cancelar", "Aceptar pago", recibido)) {
                return null;
            }
            try {
                BigDecimal entregado = leerImporteAgrupado(recibido).setScale(2, RoundingMode.UNNECESSARY);
                if (entregado.compareTo(aCobrar) >= 0) {
                    BigDecimal cambio = entregado.subtract(aCobrar);
                    String detalle = cambio.signum() == 0 ? "Efectivo exacto"
                            : "Recibido " + formatoPesos(entregado) + " · Vuelto " + formatoPesos(cambio);
                    if (!observacion.getText().isBlank()) detalle += " · " + observacion.getText().strip();
                    if (detalle.length() <= 255) {
                        efectivoRecibidoRevision = entregado;
                        vueltoRevision = cambio;
                        return detalle;
                    }
                    JOptionPane.showMessageDialog(this, "El detalle de la operación admite hasta 255 caracteres.");
                    continue;
                }
            } catch (IllegalArgumentException | ArithmeticException ex) {
                // El campo conserva el importe ingresado para corregirlo.
            }
            JOptionPane.showMessageDialog(this, "Ingresá un efectivo recibido válido que cubra el importe a cobrar.");
        }
    }

    private void revertirDescuentoMetodoPago() {
        if (descuentoMetodoPagoVenta.signum() == 0 && recargoMetodoPagoVenta.signum() == 0) return;
        BigDecimal totalSinAjuste = MoneyUtil.parse(txtTotalVenta.getText())
                .add(descuentoMetodoPagoVenta).subtract(recargoMetodoPagoVenta);
        BigDecimal descuentoProductos = MoneyUtil.parse(txtDescuentoVenta.getText())
                .subtract(descuentoMetodoPagoVenta);
        txtTotalVenta.setText(formatoPesos(totalSinAjuste));
        txtDescuentoVenta.setText(formatoPesos(descuentoProductos));
        descuentoMetodoPagoVenta = BigDecimal.ZERO;
        recargoMetodoPagoVenta = BigDecimal.ZERO;
        calcularSaldoFormaDePago();
    }

    private void btnRegistrarVentaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRegistrarVentaActionPerformed
        Integer idCliente = obtenerIdClienteVentaSeleccionado();
        // Si no se distribuyó el cobro en varios medios, tomar el medio
        // seleccionado directamente sin exigir pulsar "Agregar".
        DefaultTableModel pagosRegistrados = (DefaultTableModel) tableFormaDePago.getModel();
        if (!dividirPagoVenta.isSelected() && !financiarVenta.isSelected() && pagosRegistrados.getRowCount() == 0) {
            MetodoPagoItem seleccionado = (MetodoPagoItem) jcbMetodoDePago.getSelectedItem();
            BigDecimal importeIngresado;
            try {
                importeIngresado = leerImporteAgrupado(txtMontoFormaDePago);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Ingrese un importe de pago válido.", "Venta", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (seleccionado != null && seleccionado.getIdMetodoPago() != null
                    && seleccionado.getIdMetodoPago() != 0 && importeIngresado != null
                    && importeIngresado.signum() > 0) {
                btnAgregarMetodoPagoActionPerformed(evt);
                if (pagosRegistrados.getRowCount() == 0) return;
            }
        }
        if (dividirPagoVenta.isSelected() && pagosRegistrados.getRowCount() < 2) {
            JOptionPane.showMessageDialog(this, "Agregá los dos medios de pago antes de revisar la venta.");
            return;
        }
        // El pendiente siempre se calcula a partir del total y los pagos,
        // nunca a partir de un valor escrito manualmente en el campo Saldo.
        calcularSaldoFormaDePago();
        BigDecimal pendiente;
        try { pendiente = MoneyUtil.parse(txtSaldoPendiente.getText()); }
        catch (Exception ex) { JOptionPane.showMessageDialog(this, "El saldo pendiente de la venta no es válido."); return; }
        if (pendiente == null || pendiente.signum() < 0) {
            JOptionPane.showMessageDialog(this, "Los medios de pago cargados superan el total de la venta.");
            return;
        }
        BigDecimal montoACuenta = BigDecimal.ZERO;
        if (pendiente.signum() > 0) {
            if (!financiarVenta.isSelected()) {
                JOptionPane.showMessageDialog(this, dividirPagoVenta.isSelected()
                        ? "Completá los pagos con los dos medios elegidos."
                        : "Completá el pago para continuar.");
                return;
            }
            if (idCliente == null) {
                JOptionPane.showMessageDialog(this, "La venta tiene un saldo pendiente de $ " + MoneyUtil.format(pendiente) + ". Complete el pago para continuar.", "Venta", JOptionPane.WARNING_MESSAGE);
                return;
            }
            CuentaCorrienteControlador cuentaC = new CuentaCorrienteControlador();
            if (!cuentaC.cuentaCorrienteActiva(idCliente)) {
                JOptionPane.showMessageDialog(this, "Queda un saldo pendiente de $" + MoneyUtil.format(pendiente)
                        + " y el cliente no posee una Cuenta Corriente activa.", "Venta incompleta", JOptionPane.WARNING_MESSAGE);
                return;
            }
            BigDecimal margen = cuentaC.obtenerMargenDisponible(idCliente);
            if (pendiente.compareTo(margen) > 0) {
                JOptionPane.showMessageDialog(this, "El saldo a financiar supera el límite disponible.\nDisponible: $"
                        + MoneyUtil.formatStandard(margen), "Cuenta Corriente", JOptionPane.WARNING_MESSAGE);
                return;
            }
            montoACuenta = pendiente;
        }

        actualizarResumenPago();
        if (revisarVenta()) {
            // Persistir recibo + items + métodos de pago + movimientos (CAJA / CUENTA CORRIENTE)
            // de forma ATÓMICA en una sola transacción.
            if (!persistirRecibo(montoACuenta)) {
                // persistirRecibo ya muestra el error
                return;
            }
            Long idReciboRegistrado = ultimoIdReciboRegistrado != null
                    ? ultimoIdReciboRegistrado : recibo.getIdRecibo();
            reiniciarFormulario(true);
            actualizarForm();
            if (mostrarDialogoVenta("Venta registrada", mensajeVentaRegistrada(idReciboRegistrado),
                    "Continuar", "Abrir comprobante", null, null, true)) {
                try {
                    Long idReciboLong = idReciboRegistrado;
                    if (idReciboLong == null) {
                        throw new IllegalStateException("No se obtuvo el ID del recibo registrado.");
                    }
                    Integer idRecibo = Math.toIntExact(idReciboLong);
                    AuditoriaLogger.evento("RECIBO_IMPRESION", "idRecibo=" + idReciboLong, usuario);
                    generarReporte(idRecibo);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, "La venta quedó registrada. No se pudo abrir el comprobante: " + ex.getMessage(), "Impresión", JOptionPane.ERROR_MESSAGE);
                }
            }

        }
    }//GEN-LAST:event_btnRegistrarVentaActionPerformed

    private JPanel mensajeVentaRegistrada(Long numero) {
        JPanel panel = new JPanel(new MigLayout("insets 14, wrap", "[grow,fill]"));
        JLabel titulo = new JLabel("Venta registrada correctamente");
        titulo.setFont(titulo.getFont().deriveFont(java.awt.Font.BOLD, 20f));
        panel.add(titulo);
        panel.add(new JLabel("Comprobante N.º " + numero));
        return panel;
    }

    private boolean mostrarDialogoVenta(String titulo, java.awt.Component contenido,
            String textoVolver, String textoConfirmar, JTextField campoInicial) {
        return mostrarDialogoVenta(titulo, contenido, textoVolver, textoConfirmar, campoInicial, null);
    }

    private boolean mostrarDialogoVenta(String titulo, java.awt.Component contenido,
            String textoVolver, String textoConfirmar, JTextField campoInicial, String notaPie) {
        return mostrarDialogoVenta(titulo, contenido, textoVolver, textoConfirmar, campoInicial, notaPie, false);
    }

    private boolean mostrarDialogoVenta(String titulo, java.awt.Component contenido,
            String textoVolver, String textoConfirmar, JTextField campoInicial, String notaPie,
            boolean centrarAcciones) {
        java.awt.Window principal = SwingUtilities.getWindowAncestor(this);
        JDialog dialogo = new JDialog(principal, titulo, java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel panel = new JPanel(new MigLayout("insets 14, fill, wrap", "[grow,fill]", "[grow,fill][]"));
        panel.add(contenido);
        JPanel acciones = new JPanel(new MigLayout("insets 0", centrarAcciones ? "[][]" : "[grow,fill][][]"));
        if (!centrarAcciones) acciones.add(new JLabel(notaPie == null ? "" : notaPie));
        JButton volver = new JButton(textoVolver);
        JButton confirmar = new JButton(textoConfirmar);
        EstiloHibrido.botonesSecundarios(volver);
        EstiloHibrido.botonesPrimarios(confirmar);
        acciones.add(volver, "h 34px!");
        acciones.add(confirmar, "h 34px!");
        panel.add(acciones, centrarAcciones ? "alignx center, gaptop 6" : "growx, gaptop 6");
        boolean[] aceptado = {false};
        volver.addActionListener(e -> dialogo.dispose());
        confirmar.addActionListener(e -> {
            aceptado[0] = true;
            dialogo.dispose();
        });
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialogo.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowOpened(java.awt.event.WindowEvent evento) {
                if (campoInicial != null) {
                    campoInicial.requestFocusInWindow();
                    campoInicial.selectAll();
                } else {
                    volver.requestFocusInWindow();
                }
            }
        });
        dialogo.setContentPane(panel);
        dialogo.pack();
        dialogo.setLocationRelativeTo(principal);
        dialogo.setVisible(true);
        return aceptado[0];
    }

    private boolean revisarVenta() {
        JPanel panel = new JPanel(new MigLayout("insets 4, fillx, wrap", "[grow,fill]16[290!,fill]"));
        JLabel titulo = new JLabel("Revisá tu venta");
        titulo.setFont(titulo.getFont().deriveFont(java.awt.Font.BOLD, 25f));
        panel.add(titulo, "span");
        panel.add(new JLabel("Cliente — " + titularVenta.getText()), "span");
        panel.add(new JLabel("Comprobá los productos y la distribución del pago antes de registrar."),
                "span, gapbottom 10");

        JPanel detalle = new JPanel(new MigLayout("insets 0, fillx, wrap, gapy 12", "[grow,fill]"));
        int productos = tableVentas.getRowCount();
        int pagos = tableFormaDePago.getRowCount();
        detalle.add(tarjetaTablaRevision("Productos", productos + (productos == 1 ? " producto" : " productos"),
                tablaRevision(tableVentas, 0, 1, 5, 2, 3, 4, 6)), "growx");
        detalle.add(tarjetaTablaRevision("Distribución del pago",
                pagos + (pagos == 1 ? " pago ingresado" : " pagos ingresados"),
                tablaRevision(tableFormaDePago, 0, 3, 4, 1, 2)), "growx");
        panel.add(detalle, "w 690:760, aligny top");

        JPanel resumen = tarjetaRevision("[grow,fill][right]");
        BigDecimal totalVenta = MoneyUtil.parse(txtTotalVenta.getText());
        BigDecimal pendiente = MoneyUtil.parse(txtSaldoPendiente.getText());
        JLabel total = new JLabel(formatoPesos(totalVenta));
        total.setFont(total.getFont().deriveFont(java.awt.Font.BOLD, 30f));
        resumen.add(new JLabel("RESUMEN DE LA VENTA"), "span");
        resumen.add(total, "span, gaptop 4");
        resumen.add(new JLabel("Total final"), "span");
        if (descuentoMetodoPagoVenta.signum() > 0 || recargoMetodoPagoVenta.signum() > 0) {
            resumen.add(new javax.swing.JSeparator(), "span, growx, gapy 8");
            resumen.add(new JLabel(recargoMetodoPagoVenta.signum() == 0
                    ? "Antes del descuento por pago" : "Antes del ajuste por pago"));
            resumen.add(new JLabel(formatoPesos(totalVenta.add(descuentoMetodoPagoVenta)
                    .subtract(recargoMetodoPagoVenta))), "right");
            if (descuentoMetodoPagoVenta.signum() > 0) {
                resumen.add(new JLabel("Descuento por pago"));
                JLabel descuento = new JLabel("− " + formatoPesos(descuentoMetodoPagoVenta));
                descuento.setForeground(com.formdev.flatlaf.FlatLaf.isLafDark()
                        ? new java.awt.Color(0x9BD9C3) : new java.awt.Color(0x21634E));
                resumen.add(descuento, "right");
            }
            if (recargoMetodoPagoVenta.signum() > 0) {
                resumen.add(new JLabel("Recargo por pago"));
                resumen.add(new JLabel(formatoPesos(recargoMetodoPagoVenta)), "right");
            }
        }
        resumen.add(new javax.swing.JSeparator(), "span, growx, gapy 8");
        resumen.add(new JLabel("Pagos ingresados"));
        resumen.add(new JLabel(formatoPesos(totalVenta.subtract(pendiente))), "right");
        if (pendiente.signum() > 0) {
            resumen.add(new JLabel(financiarVenta.isSelected() ? "A cuenta corriente" : "Pendiente"));
            resumen.add(new JLabel(formatoPesos(pendiente)), "right");
        }
        if (efectivoRecibidoRevision != null) {
            resumen.add(new javax.swing.JSeparator(), "span, growx, gapy 8");
            resumen.add(new JLabel("Efectivo recibido"));
            resumen.add(new JLabel(formatoPesos(efectivoRecibidoRevision)), "right");
            resumen.add(new JLabel("Vuelto a entregar"), "span");
            JLabel vuelto = new JLabel(formatoPesos(vueltoRevision));
            vuelto.setFont(vuelto.getFont().deriveFont(java.awt.Font.BOLD, 23f));
            vuelto.setForeground(com.formdev.flatlaf.FlatLaf.isLafDark()
                    ? new java.awt.Color(0xF0ACAC) : new java.awt.Color(0x9D343A));
            resumen.add(vuelto, "span");
        }
        panel.add(resumen, "aligny top");
        return mostrarDialogoVenta("Revisar y confirmar venta", panel,
                "Volver a métodos de pago", "Confirmar venta", null,
                "La venta se registra al confirmar.");
    }

    private JPanel tarjetaRevision(String columnas) {
        JPanel tarjeta = new JPanel(new MigLayout("insets 14, fillx, wrap 2", columnas));
        tarjeta.setBackground(tableFormaDePago.getBackground());
        tarjeta.setBorder(javax.swing.BorderFactory.createLineBorder(Objects.requireNonNullElse(
                javax.swing.UIManager.getColor("Separator.foreground"), java.awt.Color.GRAY)));
        return tarjeta;
    }

    private JPanel tarjetaTablaRevision(String nombre, String cantidad, JPanel tabla) {
        JPanel tarjeta = tarjetaRevision("[grow,fill][right]");
        JLabel titulo = new JLabel(nombre);
        EstiloHibrido.titulos(titulo);
        tarjeta.add(titulo);
        tarjeta.add(new JLabel(cantidad));
        tarjeta.add(tabla, "span, growx, gaptop 6");
        return tarjeta;
    }

    private JPanel tablaRevision(JTable origen, int... columnas) {
        DefaultTableModel modelo = new DefaultTableModel();
        boolean esPago = origen == tableFormaDePago;
        String[] encabezados = esPago
                ? new String[]{"Método", "Monto cubierto", "Descuento", "Monto a cobrar", "Descripción"}
                : new String[]{"Código", "Producto", "Cant.", "Precio unit.", "IVA total", "Desc. producto", "Total"};
        for (String encabezado : encabezados) modelo.addColumn(encabezado);
        for (int fila = 0; fila < origen.getRowCount(); fila++) {
            Object[] datos = new Object[columnas.length];
            for (int i = 0; i < columnas.length; i++) datos[i] = origen.getModel().getValueAt(origen.convertRowIndexToModel(fila), columnas[i]);
            modelo.addRow(datos);
        }
        JTable vista = new JTable(modelo) {
            @Override public boolean isCellEditable(int fila, int columna) { return false; }
        };
        vista.setDefaultRenderer(Object.class, new TableGradientCell(-1));
        EstiloHibrido.tablaClientes(vista, -1);
        vista.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        int[] anchos = origen == tableFormaDePago
                ? new int[]{115, 105, 85, 105, 250} : new int[]{55, 155, 42, 95, 85, 92, 95};
        for (int i = 0; i < anchos.length; i++) {
            vista.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        int filasPorPagina = origen == tableVentas ? 4 : 2;
        vista.setFillsViewportHeight(true);
        vista.setPreferredScrollableViewportSize(new java.awt.Dimension(0, vista.getRowHeight() * (esPago ? 3 : filasPorPagina)));
        JScrollPane contenedor = new JScrollPane(vista, JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        JPanel panel = new JPanel(new java.awt.BorderLayout());
        panel.add(contenedor, java.awt.BorderLayout.CENTER);
        if (origen.getRowCount() > filasPorPagina) {
            PaginacionTablas paginas = new PaginacionTablas(vista, new JTextField(), filasPorPagina);
            panel.add(paginas.getControles(), java.awt.BorderLayout.SOUTH);
        }
        return panel;
    }

    private void btnLimpiarPagosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLimpiarPagosActionPerformed
        DefaultTableModel modelo = (DefaultTableModel) tableFormaDePago.getModel();
        modelo.setRowCount(0);
        dividirPagoVenta.setSelected(false);
        dividirPagoVenta.setEnabled(true);
        efectivoRecibidoRevision = null;
        vueltoRevision = null;
        jcbMetodoDePago.setSelectedIndex(0);
        financiarVenta.setSelected(false);
        revertirDescuentoMetodoPago();
        txtSaldoPendiente.setText(MoneyUtil.format(MoneyUtil.parse(txtTotalVenta.getText())));
        txtMontoFormaDePago.setText(MoneyUtil.format(MoneyUtil.parse(txtTotalVenta.getText())));
        actualizarOfertaAjuste();
        actualizarResumenPago();
    }//GEN-LAST:event_btnLimpiarPagosActionPerformed

    private void txtSaldoPendienteMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_txtSaldoPendienteMouseClicked
        txtMontoFormaDePago.setText(txtSaldoPendiente.getText());
    }//GEN-LAST:event_txtSaldoPendienteMouseClicked

    private void btnCancelarCierreCajaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarCierreCajaActionPerformed
        fechaCajaEnCierre = null;
        aperturaIdEnCierre = null;
        volverMenuCaja();
    }//GEN-LAST:event_btnCancelarCierreCajaActionPerformed

    private void btnCancelarRegistroVentaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarRegistroVentaActionPerformed
        reiniciarFormulario();
    }//GEN-LAST:event_btnCancelarRegistroVentaActionPerformed

    private void btnCancelarRegistroVenta1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarRegistroVenta1ActionPerformed
        if (!txtMontoPagoCC.getText().isBlank() && !mostrarDialogoVenta("Cancelar cobro",
                new JLabel("Se descartará el cobro en curso."), "Continuar cobro", "Cancelar cobro", null)) return;
        limpiarClienteParaCobro();
        jpRegistrarCobros.setVisible(false);
        sincronizarVistaCaja();
    }//GEN-LAST:event_btnCancelarRegistroVenta1ActionPerformed

    private void btnRegistrarCobroActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRegistrarCobroActionPerformed
        if (!permisoCobrarCuenta) return;
        if (!"ABIERTA".equals(operarCaja.estadoCaja())) {
            JOptionPane.showMessageDialog(this, "Para registrar un cobro de Cuenta Corriente la caja debe estar ABIERTA.");
            return;
        }
        ClienteItem clienteSeleccionado = (ClienteItem) jcbClienteCobro.getSelectedItem();
        if (clienteSeleccionado == null || clienteSeleccionado.getIdCliente() == null || clienteSeleccionado.getIdCliente() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un cliente válido.");
            return;
        }
        CuentaCorriente cuenta = new CuentaCorrienteControlador().buscarCuentaCorrientePorIdCliente(clienteSeleccionado.getIdCliente());
        if (!MoraCuentaCorrienteService.admiteCobro(cuenta)) {
            JOptionPane.showMessageDialog(this, "El cliente no posee una Cuenta Corriente habilitada para cobros.");
            return;
        }
        BigDecimal monto;
        try { monto = MoneyUtil.parse(txtMontoPagoCC.getText()); }
        catch (Exception ex) { JOptionPane.showMessageDialog(this, "El monto ingresado no es válido."); return; }
        if (monto == null || monto.signum() <= 0) { JOptionPane.showMessageDialog(this, "Debe ingresar un monto mayor a 0."); return; }
        BigDecimal saldoActual = cuenta.getSaldoActual() == null ? BigDecimal.ZERO : cuenta.getSaldoActual();
        BigDecimal deudaActual = saldoActual.signum() < 0 ? saldoActual.abs() : BigDecimal.ZERO;
        if (deudaActual.signum() == 0) {
            JOptionPane.showMessageDialog(this, "La Cuenta Corriente del cliente está al día. No hay deuda para cobrar.");
            return;
        }
        if (monto.compareTo(deudaActual) > 0) {
            JOptionPane.showMessageDialog(this, "El pago no puede superar el saldo adeudado de $"
                    + MoneyUtil.formatStandard(deudaActual) + ".");
            return;
        }

        List<MetodoPago> activos = operandoMetodoPago.obtenerMetodosPagoActivos();
        if (activos != null) {
            activos = activos.stream().filter(mp -> !esMetodoCuentaCorriente(mp.getNombre()))
                    .collect(java.util.stream.Collectors.toList());
        }
        if (activos == null || activos.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay medios de pago activos configurados.");
            return;
        }
        MetodoPago seleccionado = (MetodoPago) JOptionPane.showInputDialog(this,
                "Seleccione cómo se recibió el pago:", "Cobro de Cuenta Corriente",
                JOptionPane.QUESTION_MESSAGE, null, activos.toArray(), activos.get(0));
        if (seleccionado == null) return;
        JPanel revision = new JPanel(new MigLayout("insets 8, fillx, wrap 2, gapy 12", "[grow,fill][right]"));
        revision.add(new JLabel("Cliente:"));
        revision.add(new JLabel(clienteCobroVisible.getText()), "wrap");
        revision.add(new JLabel("Medio de pago:"));
        revision.add(new JLabel(seleccionado.getNombre()), "wrap");
        revision.add(new JLabel("Saldo adeudado:"));
        revision.add(new JLabel(formatoPesos(deudaActual)), "wrap");
        revision.add(new JLabel("Importe a cobrar:"));
        JLabel importeConfirmado = new JLabel(formatoPesos(monto));
        importeConfirmado.setFont(importeConfirmado.getFont().deriveFont(java.awt.Font.BOLD, 22f));
        revision.add(importeConfirmado, "wrap");
        revision.add(new JLabel("Saldo restante:"));
        revision.add(new JLabel(formatoPesos(deudaActual.subtract(monto))), "wrap");
        if (!mostrarDialogoVenta("Revisar y confirmar pago", revision, "Volver", "Confirmar pago", null)) return;

        try {
            String clave = "COBRO-CC-" + java.util.UUID.randomUUID();
            Integer idMov = cobroService.registrarPagoCuentaCorriente(cuenta.getIdCuentaCorriente(),
                    seleccionado.getIdMetodoPago(), monto, usuario, clave);
            actualizarForm();
            JOptionPane.showMessageDialog(this, "Pago registrado correctamente.");
            limpiarClienteParaCobro();
            jpRegistrarCobros.setVisible(false);
            sincronizarVistaCaja();
            int resp = JOptionPane.showConfirmDialog(this, "¿Desea imprimir el comprobante de cobro?",
                    "Comprobante de Cobro", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (resp == JOptionPane.YES_OPTION && idMov != null) {
                java.io.File pdf = comprobantePdf.generarComprobanteCobroCuentaCorrientePdf(idMov);
                comprobantePdf.abrirArchivo(pdf);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo registrar el cobro: " + ex.getMessage(),
                    "Cobro de Cuenta Corriente", JOptionPane.ERROR_MESSAGE);
        }
    }//GEN-LAST:event_btnRegistrarCobroActionPerformed

    /** Validación anticipada; el DAO vuelve a verificar el efectivo bajo bloqueo al guardar. */
    private boolean validarPagosFactura(MetodoPagoItem adicional, BigDecimal importeAdicional) {
        try {
            BigDecimal total = leerImporteProveedor(txtTotalFacturaCompra.getText());
            if(total.signum()<=0)throw new IllegalArgumentException("Ingresá primero un total de factura mayor a cero.");
            BigDecimal pagado = BigDecimal.ZERO, efectivo = BigDecimal.ZERO;
            var modelo = tablePagosCompra.getModel();
            for(int i=0;i<=modelo.getRowCount();i++){
                MetodoPagoItem item;
                BigDecimal monto;
                if(i==modelo.getRowCount()){
                    if(adicional==null)break;
                    item=adicional;monto=importeAdicional;
                }else{
                    if(!(modelo.getValueAt(i,0) instanceof MetodoPagoItem mp))
                        throw new IllegalArgumentException("Hay un medio de pago inválido.");
                    item=mp;
                    Object valor=modelo.getValueAt(i,1);
                    monto=valor instanceof Number n?new BigDecimal(n.toString()):leerImporteProveedor(String.valueOf(valor));
                }
                if(monto==null||monto.signum()<=0)throw new IllegalArgumentException("El importe del pago debe ser mayor a cero.");
                MetodoPago medio=operandoMetodoPago.buscarPorId(item.getIdMetodoPago());
                if(medio==null||!medio.isActivo()||esMetodoCuentaCorriente(medio.getNombre()))
                    throw new IllegalArgumentException("Seleccioná un medio de pago real y activo.");
                pagado=pagado.add(monto);
                if(medio.isAfectaEfectivo())efectivo=efectivo.add(monto);
            }
            if(pagado.compareTo(total)>0)throw new IllegalArgumentException("Los pagos no pueden superar el total de la factura.");
            if(pagado.signum()>0){
                if(!"ABIERTA".equals(operarCaja.estadoCaja()))
                    throw new IllegalStateException("Abrí la Caja antes de registrar pagos. Podés registrar la factura sin pagos.");
                if(efectivo.signum()>0){
                    BigDecimal disponible=new veterinaria.servicio.EgresoCajaService().consultarDisponible().disponible();
                    if(efectivo.compareTo(disponible)>0)
                        throw new IllegalArgumentException("Efectivo insuficiente en Caja.\n\nDisponible: "+MoneyUtil.formatPesos(disponible)
                            +"\nPagos en efectivo: "+MoneyUtil.formatPesos(efectivo)
                            +"\nImporte excedido: "+MoneyUtil.formatPesos(efectivo.subtract(disponible))
                            +"\n\nReducí el pago en efectivo o utilizá otro medio de pago.");
                }
            }
            return true;
        }catch(IllegalArgumentException | IllegalStateException ex){
            String mensaje=ex.getMessage();
            if(mensaje==null||ex.getCause()!=null){
                AppLog.error(FormCajaRegistradora.class,"No se pudieron validar los pagos de factura",ex);
                mensaje="No se pudieron verificar los pagos. Revisá la conexión y volvé a intentar.";
            }
            JOptionPane.showMessageDialog(this,mensaje,"Facturas de proveedores",JOptionPane.WARNING_MESSAGE);
            return false;
        }catch(RuntimeException ex){
            AppLog.error(FormCajaRegistradora.class,"No se pudieron validar los pagos de factura",ex);
            JOptionPane.showMessageDialog(this,"No se pudieron verificar los pagos. Revisá la conexión y volvé a intentar.",
                    "Facturas de proveedores",JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    private void btnRegistrarPagoCompraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRegistrarPagoCompraActionPerformed

        MetodoPagoItem mpSeleccionado = (MetodoPagoItem) jcbMetodoDePagoCompra.getSelectedItem();
        if (mpSeleccionado == null || mpSeleccionado.getIdMetodoPago() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un método de pago.");
            return;
        }
        BigDecimal monto;
        try {
            monto = leerImporteProveedor(txtMontoFacturaCompra.getText());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Monto inválido.");
            return;
        }
        if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
            JOptionPane.showMessageDialog(this, "El monto debe ser mayor a 0.");
            return;
        }

        if(!validarPagosFactura(mpSeleccionado,monto))return;
        DefaultTableModel modelo = (DefaultTableModel) tablePagosCompra.getModel();
        boolean existe = false;
        for (int i = 0; i < modelo.getRowCount(); i++) {
            Object metodoEnTabla = modelo.getValueAt(i, 0);
            MetodoPagoItem mpEnTabla = null;
            if (metodoEnTabla instanceof MetodoPagoItem) {
                mpEnTabla = (MetodoPagoItem) metodoEnTabla;
            }
            if (mpEnTabla != null && mpEnTabla.getIdMetodoPago() == mpSeleccionado.getIdMetodoPago()) {
                Object val = modelo.getValueAt(i, 1);
                BigDecimal actual = BigDecimal.ZERO;
                if (val instanceof Number) {
                    actual = BigDecimal.valueOf(((Number) val).doubleValue());
                } else if (val != null) {
                    try {
                        actual = MoneyUtil.parse(val.toString());
                    } catch (Exception ignore) {
                    }
                }
                modelo.setValueAt(actual.add(monto).doubleValue(), i, 1);
                existe = true;
                break;
            }
        }
        if (!existe) {
            // Guardamos el objeto MetodoPagoItem para conservar el ID.
            // En UI se renderiza via toString() (nombre del método).
            modelo.addRow(new Object[]{mpSeleccionado, monto.doubleValue()});
        }

        // reset método de pago para permitir cargar múltiples pagos
        jcbMetodoDePagoCompra.setSelectedIndex(0);
        txtMontoFacturaCompra.setText("");

    }//GEN-LAST:event_btnRegistrarPagoCompraActionPerformed

    private void btnCancelarCompraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarCompraActionPerformed

        limpiarCompra();
        volverMenuCaja();

    }//GEN-LAST:event_btnCancelarCompraActionPerformed

    private void btnRegistrarCompraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRegistrarCompraActionPerformed
        if(!sesion.puede("FormCajaRegistradora.GUARDAR")) return;
        // Validaciones básicas
        ProveedorItem proveedorSel = (ProveedorItem) jcbProveedorCompra.getSelectedItem();
        if (proveedorSel == null || proveedorSel.getIdProveedor() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un proveedor.");
            return;
        }
        String numeroFactura = (txtNumeroFactura.getText() == null) ? "" : txtNumeroFactura.getText().trim();
        if (numeroFactura.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Debe ingresar el número de factura.");
            return;
        }
        BigDecimal totalFactura;
        try {
            totalFactura = leerImporteProveedor(txtTotalFacturaCompra.getText());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Total de factura inválido.");
            return;
        }
        if (totalFactura == null || totalFactura.compareTo(BigDecimal.ZERO) <= 0) {
            JOptionPane.showMessageDialog(this, "El total de la factura debe ser mayor a 0.");
            return;
        }
        Date fechaFactura = jdcFechaFacturaDeCompra.getDate();
        if (fechaFactura == null) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar la fecha de la factura.");
            return;
        }

        DefaultTableModel modelo = (DefaultTableModel) tablePagosCompra.getModel();
        // Los pagos son dinero realmente entregado. La diferencia contra el total será deuda con el proveedor.
        BigDecimal sumaPagos = BigDecimal.ZERO;

        for (int i = 0; i < modelo.getRowCount(); i++) {
            Object mpObj = modelo.getValueAt(i, 0);
            if (!(mpObj instanceof MetodoPagoItem)) {
                JOptionPane.showMessageDialog(this, "Error interno: método de pago inválido en la tabla.");
                return;
            }
            MetodoPagoItem mp = (MetodoPagoItem) mpObj;
            Object val = modelo.getValueAt(i, 1);
            BigDecimal monto = BigDecimal.ZERO;
            if (val instanceof Number) {
                monto = BigDecimal.valueOf(((Number) val).doubleValue());
            } else if (val != null) {
                try {
                    monto = MoneyUtil.parse(val.toString());
                } catch (Exception ignore) {
                }
            }
            if (monto.compareTo(BigDecimal.ZERO) <= 0) {
                JOptionPane.showMessageDialog(this, "El monto del pago debe ser mayor a 0.");
                return;
            }
            sumaPagos = sumaPagos.add(monto);
            if (esMetodoCuentaCorriente(mp.getNombre())) {
                JOptionPane.showMessageDialog(this, "Cuenta Corriente no es un medio de pago. El importe no pagado se registra automáticamente como deuda del proveedor.");
                return;
            }
        }
        if (sumaPagos.compareTo(totalFactura) > 0) {
            JOptionPane.showMessageDialog(this, "Los pagos no pueden superar el total de la factura.");
            return;
        }
        BigDecimal montoCuentaCorriente = totalFactura.subtract(sumaPagos);
        if(!validarPagosFactura(null,BigDecimal.ZERO))return;

        // Control de duplicidad de factura por proveedor
        try {
            CompraProveedorDAO compraDAOCheck = new CompraProveedorDAO();
            if (compraDAOCheck.existeFacturaProveedor(proveedorSel.getIdProveedor(), numeroFactura)) {
                JOptionPane.showMessageDialog(this,
                        "No se puede registrar la factura.\n\n"
                        + "Ya existe una factura con el número '" + numeroFactura + "' cargada para el proveedor seleccionado.",
                        "Facturas de proveedores",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "No se pudo validar el número de factura. " + ex.getMessage(),
                    "Facturas de proveedores",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Una factura independiente no modifica stock ni debe duplicar una recepción.
        if(recepcionesFactura.isEmpty() && JOptionPane.showConfirmDialog(this,
                "La factura se registrará sin recepción vinculada. ¿Continuar?", "Factura independiente",
                JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        // Confirmación final antes de registrar
        try {
            Object[] opciones = {"Sí", "No"};
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
            String fechaStr = (fechaFactura != null) ? sdf.format(fechaFactura) : ""; 
            String totalStr = MoneyUtil.formatPesos(totalFactura);
            int confirm = JOptionPane.showOptionDialog(
                    this,
                    "¿Confirmar registro de factura?\n\n"
                    + "Proveedor: " + String.valueOf(proveedorSel) + "\n"
                    + "Factura: " + numeroFactura + "\n"
                    + "Fecha: " + fechaStr + "\n\n"
                    + "Total: " + totalStr + "\n"
                    + "Pagado: " + MoneyUtil.formatPesos(sumaPagos) + "\n"
                    + "Saldo pendiente: " + MoneyUtil.formatPesos(montoCuentaCorriente),
                    "Confirmar factura",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE,
                    null,
                    opciones,
                    opciones[0]
            );

            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }
        } catch (Exception ex) {
            AppLog.error(FormCajaRegistradora.class,"No se pudo preparar la confirmación de factura",ex);
            return;
        }

        boolean registrada = false;
        try {
            // Cargar entidades base
            Proveedor proveedor = operandoProveedor.buscarProveedorPorId(proveedorSel.getIdProveedor());
            if (proveedor == null) {
                JOptionPane.showMessageDialog(this, "No se encontró el proveedor seleccionado.");
                return;
            }

            CompraProveedor compra = new CompraProveedor();
            compra.setEstado(CompraProveedorEstado.REGISTRADA);
            compra.setFecha(fechaFactura);
            compra.setNumeroFactura(numeroFactura);
            compra.setTotalFactura(totalFactura);
            // Saldo pendiente = monto que queda a CUENTA CORRIENTE (si se pagó mixto, sólo esa parte)
            compra.setSaldoPendiente(montoCuentaCorriente);
            compra.setProveedor(proveedor);
            compra.setUsuario(usuario);
            compra.getRecepciones().addAll(recepcionesFactura);

            List<CompraProveedorPago> pagos = new ArrayList<>();

            // Crear pagos según tabla
            for (int i = 0; i < modelo.getRowCount(); i++) {
                MetodoPagoItem mpItem = (MetodoPagoItem) modelo.getValueAt(i, 0);
                Object val = modelo.getValueAt(i, 1);

                BigDecimal monto = BigDecimal.ZERO;
                if (val instanceof Number) {
                    monto = BigDecimal.valueOf(((Number) val).doubleValue());
                } else if (val != null) {
                    monto = MoneyUtil.parse(val.toString());
                }

                MetodoPago metodoPago = operandoMetodoPago.buscarPorId(mpItem.getIdMetodoPago());
                if (metodoPago == null) {
                    JOptionPane.showMessageDialog(this, "No se encontró el método de pago seleccionado: " + mpItem.getNombre());
                    return;
                }

                CompraProveedorPago pago = new CompraProveedorPago();
                pago.setMetodoPago(metodoPago);
                pago.setMonto(monto);
                pagos.add(pago);
            }

            compra.setPagos(pagos);

            // Persistencia atómica + movimientos (caja / cuenta corriente) según medios
            CompraProveedorDAO compraDAO = new CompraProveedorDAO();
            CuentaCorrienteProveedorDAO ccpDAO = new CuentaCorrienteProveedorDAO();
            CuentaCorrienteProveedorMovimientoDAO ccpMovDAO = new CuentaCorrienteProveedorMovimientoDAO();

            compraDAO.crearCompraConPagosReales(compra, pagos, montoCuentaCorriente, usuario, ccpDAO, ccpMovDAO);
            registrada = true;
            actualizarForm();
            if(listadoFacturas!=null)listadoFacturas.cargar();

            if (montoCuentaCorriente.signum() > 0 && sumaPagos.signum() > 0) {
                JOptionPane.showMessageDialog(this, "Factura registrada con pago parcial. Saldo pendiente con el proveedor: $" + MoneyUtil.format(montoCuentaCorriente));
                AuditoriaLogger.evento("COMPRA_PROVEEDOR_MIXTA",
                        "proveedorId=" + proveedor.getIdProveedor() + " factura=" + numeroFactura + " total=" + totalFactura + " cc=" + montoCuentaCorriente,
                        usuario);
            } else if (montoCuentaCorriente.signum() > 0) {
                JOptionPane.showMessageDialog(this, "Factura registrada sin pagos. Saldo pendiente: $" + MoneyUtil.format(montoCuentaCorriente));
                AuditoriaLogger.evento("COMPRA_PROVEEDOR_CC",
                        "proveedorId=" + proveedor.getIdProveedor() + " factura=" + numeroFactura + " total=" + totalFactura,
                        usuario);
            } else {
                JOptionPane.showMessageDialog(this, "Factura registrada como pagada. No queda saldo pendiente con el proveedor.");
                AuditoriaLogger.evento("COMPRA_PROVEEDOR_EFECTIVO",
                        "proveedorId=" + proveedor.getIdProveedor() + " factura=" + numeroFactura + " total=" + totalFactura,
                        usuario);
            }

            limpiarCompra();
            volverMenuCaja();

        } catch (Exception ex) {
            AppLog.error(FormCajaRegistradora.class,"Error al registrar o actualizar factura",ex);
            if(registrada){
                JOptionPane.showMessageDialog(this,"La factura fue registrada, pero no se pudo actualizar la pantalla. Consultá el listado antes de volver a operar.",
                        "Facturas de proveedores",JOptionPane.WARNING_MESSAGE);
                limpiarCompra();
                volverMenuCaja();
                return;
            }
            boolean validacion=(ex instanceof IllegalArgumentException || ex instanceof IllegalStateException) && ex.getCause()==null;
            String mensaje=validacion && ex.getMessage()!=null ? ex.getMessage()
                    : "No se pudo registrar la factura. No se completó la operación. Revisá la conexión y consultá el listado antes de reintentar.";
            JOptionPane.showMessageDialog(this,mensaje,"Facturas de proveedores",
                    validacion?JOptionPane.WARNING_MESSAGE:JOptionPane.ERROR_MESSAGE);
            AuditoriaLogger.evento("COMPRA_PROVEEDOR_ERROR", "error=" + ex.getMessage(), usuario);
        }
    }//GEN-LAST:event_btnRegistrarCompraActionPerformed

    private void btnComprasActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnComprasActionPerformed
        if(!sesion.puede("FormCajaRegistradora.GUARDAR")) return;

        String estadoCaja = operarCaja.estadoCaja();
        jpRegistrarCobros.setVisible(false);
        jpRegistrarVentas.setVisible(false);
        jpAperturaCaja.setVisible(false);
        jpCierreCaja.setVisible(false);

        if (!"ABIERTA".equals(estadoCaja)) {
            JOptionPane.showMessageDialog(this,
                    "Caja cerrada: puede registrar una compra totalmente adeudada al proveedor. "
                    + "Para registrar cualquier pago real deberá abrir la Caja.",
                    "Compras", JOptionPane.INFORMATION_MESSAGE);
        }

        limpiarCompra();
        jpRegistrarCompras.setVisible(true);
        this.revalidate();
        this.repaint();

    }//GEN-LAST:event_btnComprasActionPerformed

    private void btnLimpiarPagosComprasActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLimpiarPagosComprasActionPerformed
        DefaultTableModel modelo = (DefaultTableModel) tablePagosCompra.getModel();
        modelo.setRowCount(0);
        if(jcbMetodoDePagoCompra.getItemCount()>0)jcbMetodoDePagoCompra.setSelectedIndex(0);
        txtMontoFacturaCompra.setText("");
    }//GEN-LAST:event_btnLimpiarPagosComprasActionPerformed

    private void limpiarCompra() {
        limpiarRecepcionesFactura();
        if (jcbProveedorCompra.getItemCount() > 0) {
            jcbProveedorCompra.setSelectedIndex(0);
        }
        txtNumeroFactura.setText("");
        txtTotalFacturaCompra.setText("");
        jdcFechaFacturaDeCompra.setDate(new Date());
        if (jcbMetodoDePagoCompra.getItemCount() > 0) {
            jcbMetodoDePagoCompra.setSelectedIndex(0);
        }
        txtMontoFacturaCompra.setText("");
        DefaultTableModel modelo = (DefaultTableModel) tablePagosCompra.getModel();
        modelo.setRowCount(0);
    }

    /** Pantalla de pagos de deuda, accesible incluso cuando no hay saldos pendientes. */
    private void registrarPagoDeudaProveedor() {
        volverMenuCaja();
        List<CuentaCorrienteProveedor> deudas;
        List<MetodoPago> metodos;
        try {
            deudas = new CuentaCorrienteProveedorDAO().listarConDeuda();
            metodos = new ArrayList<>(operandoMetodoPago.obtenerMetodosPagoActivos());
            metodos.removeIf(mp -> esMetodoCuentaCorriente(mp.getNombre()));
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "No se pudieron consultar los pagos: " + ex.getMessage(),
                    "Pagos a proveedores", JOptionPane.ERROR_MESSAGE);
            return;
        }
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(this), "Pagos a proveedores",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel cuerpo = new JPanel(new MigLayout("insets 20, fillx, wrap 1, gapy 14", "[grow,fill]"));
        JLabel titulo = new JLabel("Pagar proveedores");
        titulo.setFont(titulo.getFont().deriveFont(java.awt.Font.BOLD, 23f));
        cuerpo.add(titulo);
        cuerpo.add(new JLabel("Pago de saldos pendientes en cuenta corriente de proveedores."));
        boolean cajaAbierta = "ABIERTA".equals(operarCaja.estadoCaja());
        boolean autorizado = sesion.puede("FormCajaRegistradora.GUARDAR");
        if (deudas.isEmpty()) {
            cuerpo.add(new JLabel("No hay saldos pendientes con proveedores."));
        } else if (!cajaAbierta) {
            cuerpo.add(new JLabel("La caja está cerrada. Abrila antes de registrar un pago."));
        } else if (metodos.isEmpty()) {
            cuerpo.add(new JLabel("No hay medios de pago reales activos."));
        } else if (!autorizado) {
            cuerpo.add(new JLabel("No tenés permiso para registrar pagos."));
        }
        javax.swing.JComboBox<String> proveedores = new javax.swing.JComboBox<>();
        for (CuentaCorrienteProveedor cc : deudas) {
            Proveedor p = cc.getProveedor();
            String nombre = Objects.toString(p.getRazonSocial(), "").strip();
            if (nombre.isEmpty()) nombre = "Proveedor " + p.getIdProveedor();
            proveedores.addItem(nombre + " — Cuenta N.º " + cc.getIdCuentaCorrienteProveedor());
        }
        proveedores.setSelectedIndex(-1);
        javax.swing.JComboBox<MetodoPago> medio = new javax.swing.JComboBox<>(metodos.toArray(new MetodoPago[0]));
        medio.setSelectedIndex(-1);
        javax.swing.JComboBox<CompraProveedor> facturas = new javax.swing.JComboBox<>();
        facturas.setRenderer(new javax.swing.DefaultListCellRenderer(){
            @Override public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> l,Object v,int i,boolean sel,boolean foco){
                super.getListCellRendererComponent(l,v,i,sel,foco);
                if(v instanceof CompraProveedor f)setText(f.getNumeroFactura()+" — "+formatoPesos(f.getSaldoPendiente()));
                return this;
            }
        });
        JTextField saldo = new JTextField();
        JTextField importe = new JTextField();
        JTextField restante = new JTextField();
        configurarCampoInformativo(saldo);
        configurarCampoInformativo(restante);
        importe.setHorizontalAlignment(JTextField.RIGHT);
        configurarImporteFactura(importe);
        JPanel datos = new JPanel(new MigLayout("insets 12, fillx, wrap 2, gapy 12", "[pref]16[0:pref,grow,fill]"));
        datos.putClientProperty("FlatLaf.styleClass", "tarjeta");
        datos.add(new JLabel("Proveedor:"));
        datos.add(proveedores, "growx, hmin 34");
        datos.add(new JLabel("Factura pendiente:"));
        datos.add(facturas,"growx, hmin 34");
        datos.add(new JLabel("Saldo de la factura:"));
        datos.add(saldo, "growx, hmin 34");
        datos.add(new JLabel("Importe a pagar:"));
        datos.add(importe, "growx, hmin 34");
        datos.add(new JLabel("Medio de pago:"));
        datos.add(medio, "growx, hmin 34");
        datos.add(new JLabel("Saldo restante:"));
        datos.add(restante, "growx, hmin 34");
        cuerpo.add(datos, "growx");
        JButton cancelar = new JButton("Cancelar");
        JButton limpiar = new JButton("Limpiar");
        JButton revisar = new JButton("Revisar y confirmar pago");
        EstiloHibrido.botonesSecundarios(cancelar);
        EstiloHibrido.botonesSutiles(limpiar);
        EstiloHibrido.botonesPrimarios(revisar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", cancelar);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiar);
        EstiloHibrido.alturaAcciones(cancelar, limpiar, revisar);
        boolean habilitado = cajaAbierta && autorizado && !deudas.isEmpty() && !metodos.isEmpty();
        proveedores.setEnabled(habilitado);
        medio.setEnabled(habilitado);
        importe.setEnabled(habilitado);
        limpiar.setEnabled(habilitado);
        Runnable actualizar = () -> {
            int i = proveedores.getSelectedIndex();
            CompraProveedor factura=(CompraProveedor)facturas.getSelectedItem();
            saldo.setText(factura==null?"":formatoPesos(factura.getSaldoPendiente()));
            restante.setText("");
            revisar.setEnabled(false);
            if (!habilitado || i < 0 || factura==null) return;
            try {
                BigDecimal valor = leerImporteProveedor(importe.getText());
                BigDecimal pendiente = factura.getSaldoPendiente().subtract(valor);
                restante.setText(formatoPesos(pendiente));
                revisar.setEnabled(valor.signum() > 0 && pendiente.signum() >= 0 && medio.getSelectedItem() != null);
            } catch (IllegalArgumentException ignored) { }
        };
        facturas.setEnabled(false);
        proveedores.addActionListener(e -> {
            facturas.removeAllItems();facturas.setEnabled(false);importe.setText("");
            int i=proveedores.getSelectedIndex();
            if(i>=0)try{
                var pendientes=new CompraProveedorDAO().pendientesPorProveedor(deudas.get(i).getProveedor().getIdProveedor());
                BigDecimal suma=pendientes.stream().map(CompraProveedor::getSaldoPendiente).reduce(BigDecimal.ZERO,BigDecimal::add);
                if(suma.compareTo(deudas.get(i).getSaldoActual())!=0){
                    JOptionPane.showMessageDialog(dialogo,"El saldo de la cuenta no coincide con las facturas. Revisá los movimientos históricos antes de pagar.","Saldo a revisar",JOptionPane.WARNING_MESSAGE);
                }else{
                    for(var f:pendientes)facturas.addItem(f);
                    facturas.setSelectedIndex(-1);facturas.setEnabled(habilitado&&!pendientes.isEmpty());
                }
            }catch(RuntimeException ex){JOptionPane.showMessageDialog(dialogo,ex.getMessage(),"Facturas",JOptionPane.ERROR_MESSAGE);}
            actualizar.run();
        });
        facturas.addActionListener(e->{importe.setText("");actualizar.run();});
        medio.addActionListener(e -> actualizar.run());
        importe.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { actualizar.run(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { actualizar.run(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { actualizar.run(); }
        });
        limpiar.addActionListener(e -> {
            proveedores.setSelectedIndex(-1);
            medio.setSelectedIndex(-1);
            importe.setText("");
            actualizar.run();
            proveedores.requestFocusInWindow();
        });
        cancelar.addActionListener(e -> dialogo.dispose());
        final String clave = "PPR-" + java.util.UUID.randomUUID();
        revisar.addActionListener(e -> {
            if (!revisar.isEnabled() || !sesion.puede("FormCajaRegistradora.GUARDAR")) return;
            int i = proveedores.getSelectedIndex();
            if (i < 0 || !(medio.getSelectedItem() instanceof MetodoPago mp)) return;
            CuentaCorrienteProveedor cc = deudas.get(i);
            CompraProveedor factura=(CompraProveedor)facturas.getSelectedItem();
            if(factura==null)return;
            BigDecimal monto = leerImporteProveedor(importe.getText());
            JPanel resumenPago = new JPanel(new MigLayout("insets 8, fillx, wrap 2, gapy 12", "[grow,fill][right]"));
            resumenPago.add(new JLabel("Proveedor:"));
            resumenPago.add(new JLabel(proveedores.getSelectedItem().toString()), "wrap");
            resumenPago.add(new JLabel("Factura:"));
            resumenPago.add(new JLabel(factura.getNumeroFactura()),"wrap");
            resumenPago.add(new JLabel("Medio de pago:"));
            resumenPago.add(new JLabel(mp.getNombre()), "wrap");
            resumenPago.add(new JLabel("Importe a pagar:"));
            JLabel totalPago = new JLabel(formatoPesos(monto));
            totalPago.setFont(totalPago.getFont().deriveFont(java.awt.Font.BOLD, 22f));
            resumenPago.add(totalPago, "wrap");
            resumenPago.add(new JLabel("Saldo restante:"));
            resumenPago.add(new JLabel(formatoPesos(factura.getSaldoPendiente().subtract(monto))), "wrap");
            // El diálogo de revisión debe pertenecer a esta ventana modal.
            int opcion = JOptionPane.showConfirmDialog(dialogo, resumenPago, "Confirmar pago",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (opcion != JOptionPane.OK_OPTION) return;
            revisar.setEnabled(false);
            try {
                pagoProveedorService.registrarPagoFactura(cc.getIdCuentaCorrienteProveedor(), factura.getIdCompraProveedor(), mp.getIdMetodoPago(), monto, usuario, clave);
                actualizarForm();
                dialogo.dispose();
                JOptionPane.showMessageDialog(this, "Pago registrado correctamente.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialogo, "No se pudo registrar el pago: " + ex.getMessage(),
                        "Pagos a proveedores", JOptionPane.ERROR_MESSAGE);
                actualizar.run();
            }
        });
        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(cancelar);
        acciones.add(limpiar);
        acciones.add(revisar);
        cuerpo.add(acciones, "growx");
        actualizar.run();
        dialogo.setContentPane(cuerpo);
        dialogo.pack();
        dialogo.setMinimumSize(new java.awt.Dimension(620, dialogo.getHeight()));
        dialogo.setSize(Math.max(680, dialogo.getWidth()), dialogo.getHeight());
        dialogo.setLocationRelativeTo(this);
        dialogo.setVisible(true);
        volverMenuCaja();
    }

    private static BigDecimal leerImporteProveedor(String texto) {
        String valor = texto.strip();
        if (!valor.matches("(?:[0-9]+|[0-9]{1,3}(?:\\.[0-9]{3})+)(?:,[0-9]{1,2})?"))
            throw new IllegalArgumentException("Importe inválido.");
        return new BigDecimal(valor.replace(".", "").replace(',', '.'));
    }

    private Integer obtenerIdProductoSeleccionado() {
        return productoVentaId;
    }

    private Integer obtenerIdClienteVentaSeleccionado() {
        return clienteVentaId;
    }

    private void restablecerClienteVenta() {
        clienteVentaId = null;
        titularVenta.setText("Consumidor Final");
    }

    private Integer obtenerCantidadVentaValidada() {
        String raw = txtCantidadVenta.getText();
        if (raw == null) {
            JOptionPane.showMessageDialog(this, "Debe ingresar una cantidad válida.");
            return null;
        }

        raw = raw.trim();
        if (raw.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Debe ingresar una cantidad.");
            return null;
        }
        if (!raw.matches("\\d+")) {
            JOptionPane.showMessageDialog(this, "La cantidad debe ser un número entero positivo.");
            return null;
        }

        try {
            int cantidad = Integer.parseInt(raw);
            if (cantidad <= 0) {
                JOptionPane.showMessageDialog(this, "La cantidad debe ser mayor a 0.");
                return null;
            }
            if (cantidad > 1000000) {
                JOptionPane.showMessageDialog(this, "La cantidad ingresada es demasiado grande.");
                return null;
            }
            return cantidad;
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "La cantidad ingresada no es válida.");
            return null;
        }
    }

    private void cargarMetodoPagoTabla(String medio, BigDecimal monto, String detalle,
            BigDecimal cubierto, BigDecimal descuento) {
        DefaultTableModel modelo = (DefaultTableModel) tableFormaDePago.getModel();
        modelo.addRow(new Object[]{medio, formatoPesos(monto), detalle.isEmpty() ? "—" : detalle,
                formatoPesos(cubierto), formatoPesos(descuento)});
    }

    private boolean persistirRecibo(BigDecimal montoACuenta) {
        recibo.setFecha(new Date());
        recibo.setTipo("Venta");
        Integer idCliente = obtenerIdClienteVentaSeleccionado();
        Cliente cliente = idCliente == null ? null : operandoCliente.buscarPorId(idCliente);
        if (idCliente != null && cliente == null) {
            JOptionPane.showMessageDialog(this, "No se encontró el cliente seleccionado.", "Venta", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        recibo.setCliente(cliente);
        recibo.setUsuario(usuario);
        try {
            recibo.setSubtotalRecibo(MoneyUtil.parse(txtSubtotalVenta.getText()));
            recibo.setTotalDescuento(MoneyUtil.parse(txtDescuentoVenta.getText()));
            recibo.setTotalIva(MoneyUtil.parse(txtIvaVenta.getText()));
            recibo.setTotalRecibo(MoneyUtil.parse(txtTotalVenta.getText()));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Los totales de la venta no son válidos.", "Venta", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        if (listaProductosAVender == null || listaProductosAVender.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Debe agregar al menos un producto a la venta.", "Venta", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        List<ReciboProductos> listaProductos = new ArrayList<>();
        for (VentaProducto vp : listaProductosAVender) {
            ReciboProductos rp = new ReciboProductos();

            Producto productoTemp = operandoProducto.buscarProductoPorId(vp.getIdProducto());
            if (productoTemp == null) {
                JOptionPane.showMessageDialog(this, "No se encontró uno de los productos seleccionados para la venta.", "Venta", JOptionPane.WARNING_MESSAGE);
                return false;
            }
            rp.setProducto(productoTemp);

            rp.setCantidad(vp.getCantidadProducto());

            // ✅ si VentaProducto ya maneja BigDecimal (recomendado con el Punto 2)
            rp.setPrecioUnitario(vp.getPrecioBase());
            rp.setIvaUnitario(vp.getMontoIVAUnitario());
            rp.setDescuentoUnitario(vp.getMontoDescuentoUnitario());
            rp.setGananciaUnitario(vp.getMontoGananciaUnitario());
            rp.setTotalUnitario(vp.getMontoTotalUnitario());

            BigDecimal cantidad = BigDecimal.valueOf(vp.getCantidadProducto());
            BigDecimal totalCantidad = cantidad.multiply(vp.getMontoTotalUnitario());
            rp.setTotalCantidad(totalCantidad);

            rp.setRecibo(recibo);
            listaProductos.add(rp);
        }
        recibo.setProductos(listaProductos);

        List<ReciboMetodoPago> listaMetodosPago = new ArrayList<>();
        DefaultTableModel modeloMetodosPago = (DefaultTableModel) tableFormaDePago.getModel();
        // Reset montos acumulados para soportar pagos mixtos
        movimientoCuentaC.setMonto(BigDecimal.ZERO);
        movimientoEfectivo.setMonto(BigDecimal.ZERO);

        for (int i = 0; i < modeloMetodosPago.getRowCount(); i++) {
            ReciboMetodoPago reciboMetodoPago = new ReciboMetodoPago();

            String nombreMetodoPago = (String) modeloMetodosPago.getValueAt(i, 0);
            MetodoPago metodoPago = operandoMetodoPago.obtenerMetodoDePagoPorNombre(nombreMetodoPago); // ID del método de pago
            if (metodoPago != null) {
                reciboMetodoPago.setMetodoPago(metodoPago);
                reciboMetodoPago.setMonto(MoneyUtil.parse(modeloMetodosPago.getValueAt(i, 1).toString()));

                String detalle = Objects.toString(modeloMetodosPago.getValueAt(i, 2), "");
                if (!detalle.isBlank() && !"—".equals(detalle)) reciboMetodoPago.setReferencia(detalle);
                reciboMetodoPago.setRecibo(recibo); // Asignar el recibo
                listaMetodosPago.add(reciboMetodoPago);
            }
        }
        if (listaMetodosPago.isEmpty() && (montoACuenta == null || montoACuenta.signum() == 0)) {
            JOptionPane.showMessageDialog(this, "Debe agregar un medio de pago o financiar el saldo en Cuenta Corriente.", "Venta", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        recibo.setMetodosPago(listaMetodosPago);

        // Persistir el recibo con sus relaciones + generar movimientos de forma atómica
        veterinaria.servicio.CajaRegistradoraTxService svc = new veterinaria.servicio.CajaRegistradoraTxService();
        veterinaria.servicio.CajaRegistradoraTxService.ResultadoVenta res
                = svc.registrarVenta(recibo, listaProductos, listaMetodosPago, montoACuenta, usuario);

        if (!res.isOk()) {
            JOptionPane.showMessageDialog(this,
                    "Error al registrar la venta: " + res.getError(),
                    "Venta",
                    JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (descuentoMetodoPagoVenta.signum() > 0 || recargoMetodoPagoVenta.signum() > 0) {
            try {
                AuditoriaLogger.evento("AJUSTE_METODO_PAGO",
                        "idRecibo=" + res.getIdRecibo() + " descuento=$"
                        + MoneyUtil.format(descuentoMetodoPagoVenta) + " recargo=$"
                        + MoneyUtil.format(recargoMetodoPagoVenta), usuario);
            } catch (Exception ex) {
                AppLog.warning(FormCajaRegistradora.class,
                        "No se pudo registrar auditoría de descuento de método de pago", ex);
            }
        }
        ultimoIdReciboRegistrado = res.getIdRecibo();
        if (ultimoIdReciboRegistrado != null) {
            recibo.setIdRecibo(ultimoIdReciboRegistrado);
        }

        // Auditoría mínima
        try {
            Long id = res.getIdRecibo();
            AuditoriaLogger.evento(
                    "VENTA_REGISTRADA",
                    "idRecibo=" + id + " total=" + recibo.getTotalRecibo() + " clienteId=" + (recibo.getCliente() != null ? recibo.getCliente().getIdCliente() : null),
                    usuario
            );
        } catch (Exception ignore) {
        }

        // Asegurar que el ID quede disponible para impresión
        // (en general ya queda seteado por JPA, pero usamos el retorno por robustez)
        try {
            if (res.getIdRecibo() != null) {
                // No hay setter público en la entidad, así que solo aseguramos usar res.getIdRecibo() donde haga falta.
            }
        } catch (Exception ignore) {
        }

        return true;
    }

    private void calcularSaldoFormaDePago() {
        DefaultTableModel modeloMetodosPago = (DefaultTableModel) tableFormaDePago.getModel();
        BigDecimal acumulaMontoPago = BigDecimal.ZERO;
        BigDecimal totalVenta;
        try {
            totalVenta = MoneyUtil.parse(txtTotalVenta.getText());
        } catch (Exception ex) {
            totalVenta = BigDecimal.ZERO;
        }

        for (int i = 0; i < modeloMetodosPago.getRowCount(); i++) {
            Object montoObj = modeloMetodosPago.getValueAt(i, 1);
            try {
                BigDecimal monto = (montoObj instanceof Number)
                        ? BigDecimal.valueOf(((Number) montoObj).doubleValue())
                        : MoneyUtil.parse(String.valueOf(montoObj));
                acumulaMontoPago = acumulaMontoPago.add(monto);
            } catch (Exception ignore) {
            }
        }
        BigDecimal saldo = totalVenta.subtract(acumulaMontoPago);
        txtSaldoPendiente.setText(MoneyUtil.format(saldo));
        txtSaldoPendiente.setForeground(javax.swing.UIManager.getColor("TextField.foreground"));
        txtMontoFormaDePago.setText(MoneyUtil.format(saldo));
    }

    private Boolean validarStockProducto(Integer stockProducto, Integer cantidad, Integer idProducto) {
        // Si se permite stock negativo, no se bloquea la venta
        boolean permitirNegativo = configService.getBoolean(ConfiguracionService.KEY_VENTAS_PERMITIR_STOCK_NEGATIVO,
                ConfiguracionService.DEFAULT_VENTAS_PERMITIR_STOCK_NEGATIVO != 0);
        if (permitirNegativo) {
            return true;
        }
        if (cantidad == null || cantidad <= 0) {
            return false;
        }
        if (stockProducto == null) {
            return false;
        }
        int acumulaProductos = 0;
        for (VentaProducto productoBucle : listaProductosAVender) {
            if (Objects.equals(productoBucle.getIdProducto(), idProducto) && productoBucle.getCantidadProducto() != null) {
                acumulaProductos += productoBucle.getCantidadProducto();
            }
        }
        int limite = acumulaProductos + cantidad;
        return limite <= stockProducto;
    }


private void seleccionarMetodoPagoDefault() {
    try {
        int idDefault = configService.getInt(ConfiguracionService.KEY_VENTAS_METODO_PAGO_DEFAULT_ID,
                ConfiguracionService.DEFAULT_VENTAS_METODO_PAGO_DEFAULT_ID);
        if (idDefault <= 0) return;

        for (int i = 0; i < jcbMetodoDePago.getItemCount(); i++) {
            MetodoPagoItem it = (MetodoPagoItem) jcbMetodoDePago.getItemAt(i);
            if (it != null && it.getIdMetodoPago() == idDefault) {
                jcbMetodoDePago.setSelectedIndex(i);
                break;
            }
        }
    } catch (Exception ignored) {}
}

private BigDecimal obtenerPorcentajeGananciaProducto(Producto producto) {
    // 1) rubro específico si existe
    try {
        if (producto != null && producto.getRubro() != null && !producto.getRubro().trim().isEmpty()) {
            Rubro r = operandoRubro.buscarPorNombre(producto.getRubro().trim());
            if (r != null && r.getPorcentajeGanancia() != null) {
                return r.getPorcentajeGanancia();
            }
        }
    } catch (Exception ignored) {}

    // 2) fallback global
    int global = configService.getInt(ConfiguracionService.KEY_VENTAS_PORC_GANANCIA_GLOBAL,
            ConfiguracionService.DEFAULT_VENTAS_PORC_GANANCIA_GLOBAL);
    return BigDecimal.valueOf(global);
}

    private void reiniciarFormulario() {
        reiniciarFormulario(false);
    }

    private void reiniciarFormulario(boolean continuarEnVentas) {
        jpRegistrarVentas.setVisible(continuarEnVentas);
        pasosVenta.show(jpRegistrarVentas, "productos");
        btnConfirmarVenta.setEnabled(true);
        btnLimpiarVenta.setEnabled(true);
        tableVentas.setEnabled(true);
        txtCantidadVenta.setEnabled(true);
        btnAgregarProductoVenta.setEnabled(true);
        restablecerProductoVenta();
        restablecerClienteVenta();
        limpiarClienteParaCobro();
        txtCantidadVenta.setText("1");
        txtSubtotalVenta.setText("");
        txtDescuentoVenta.setText("");
        txtIvaVenta.setText("");
        txtTotalVenta.setText("");
        descuentoMetodoPagoVenta = BigDecimal.ZERO;
        recargoMetodoPagoVenta = BigDecimal.ZERO;
        txtSaldoPendiente.setText("");
        txtMontoFormaDePago.setText("");
        txtSaldoCuentaCorriente.setText("");
        txtMontoPagoCC.setText("");
        ((DefaultTableModel) tableVentas.getModel()).setRowCount(0);
        ((DefaultTableModel) tableFormaDePago.getModel()).setRowCount(0);
        ((DefaultTableModel) tableCuentaCorriente.getModel()).setRowCount(0);
        movimientoCuentaC = new CuentaCorrienteMovimiento();
        producto = new Producto();
        listaProductosAVender = new ArrayList<>();
        productoAVender = new VentaProducto();
        recibo = new Recibo();
        ultimoIdReciboRegistrado = null;
        financiarVenta.setSelected(false);
        dividirPagoVenta.setSelected(false);
        dividirPagoVenta.setEnabled(true);
        efectivoRecibidoRevision = null;
        vueltoRevision = null;
        jcbMetodoDePago.setSelectedIndex(0);
        totalResumenPago.setText("");
        ingresadoResumenPago.setText("");
        pendienteResumenPago.setText("");
        etiquetaPendientePago.setText("Pendiente:");
        sincronizarVistaCaja();
    }

    private void cargarDatosComboBoxes() {
        List<Cliente> listaClientes = operandoCliente.buscarTodosLosClientes();
        ClienteItem clienteItem = new ClienteItem(0, "Consumidor Final");
        jcbClienteCobro.addItem(clienteItem);

        for (Cliente cliente : listaClientes) {
            String nombreApellido = cliente.getPersona().getNombre() + " " + cliente.getPersona().getApellido();
            clienteItem = new ClienteItem(cliente.getIdCliente(), nombreApellido);
            jcbClienteCobro.addItem(clienteItem);
        }


        // Cargar Proveedores (Compras)
        List<Proveedor> listaProveedores = operandoProveedor.buscarTodosLosProveedores();
        ProveedorItem proveedorItem = new ProveedorItem(0, "Seleccionar Proveedor");
        jcbProveedorCompra.addItem(proveedorItem);
        for (Proveedor proveedor : listaProveedores) {
            String nombre = java.util.Objects.toString(proveedor.getRazonSocial(),"").strip();
            if(nombre.isEmpty()&&proveedor.getPersona()!=null)nombre=(java.util.Objects.toString(proveedor.getPersona().getNombre(),"")+" "+java.util.Objects.toString(proveedor.getPersona().getApellido(),"")).strip();
            if(nombre.isEmpty())nombre="Proveedor "+proveedor.getIdProveedor();
            proveedorItem = new ProveedorItem(proveedor.getIdProveedor(), nombre);
            jcbProveedorCompra.addItem(proveedorItem);
        }

        // Cargar Medios de Pago
        List<MetodoPago> listaMetodoPagos = operandoMetodoPago.obtenerMetodosPagoActivos();
        MetodoPagoItem metodoPagoItem = new MetodoPagoItem(0, "Seleccionar");
        jcbMetodoDePago.addItem(metodoPagoItem);  // Añadir opción por defecto

        boolean existeEfectivo = listaMetodoPagos.stream()
                .anyMatch(mp -> mp != null && "efectivo".equalsIgnoreCase(mp.getNombre().trim()));
        for (MetodoPago metodoPago : listaMetodoPagos) {
            String nombre = metodoPago.getNombre();
            // No mostrar dos opciones de efectivo, aunque persista el registro histórico.
            if (existeEfectivo && "pago efectivo".equalsIgnoreCase(nombre.trim())) continue;
            // Cuenta Corriente es financiación/deuda, no un medio de pago real.
            if (esMetodoCuentaCorriente(nombre) || "otro".equalsIgnoreCase(nombre.trim())) continue;
            metodoPagoItem = new MetodoPagoItem(metodoPago.getIdMetodoPago(), nombre);
            jcbMetodoDePago.addItem(metodoPagoItem);
        }
        seleccionarMetodoPagoDefault();
                jcbClienteCobro.addActionListener(e -> onClienteCCSeleccionado());

        // Compras: mostrar únicamente medios de pago reales. La diferencia queda como deuda del proveedor.
        jcbMetodoDePagoCompra.removeAllItems();
        jcbMetodoDePagoCompra.addItem(new MetodoPagoItem(0, "Seleccionar"));
        for (MetodoPago mp : listaMetodoPagos) {
            if (mp != null && existeEfectivo && "pago efectivo".equalsIgnoreCase(mp.getNombre().trim())) continue;
            if (mp != null && !esMetodoCuentaCorriente(mp.getNombre())) {
                jcbMetodoDePagoCompra.addItem(new MetodoPagoItem(mp.getIdMetodoPago(), mp.getNombre()));
            }
        }
        jcbMetodoDePagoCompra.setSelectedIndex(0);
        jcbMetodoDePagoCompra.setEnabled(jcbMetodoDePagoCompra.getItemCount() > 1);

        // El pago es opcional: no sugerir ni registrar un importe automáticamente.
    }

    private boolean esMetodoCuentaCorriente(String nombre) {
        if (nombre == null) return false;
        String n = java.text.Normalizer.normalize(nombre.trim().toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.contains("cuenta corriente") || n.contains("cta cte");
    }

    private void avisarSesionCajaExistente() {
        if (avisoEntradaCajaProcesado || !isShowing()) return;
        avisoEntradaCajaProcesado = true;
        if (sesion == null || sesion.getUsuario() == null || !sesion.puede("FormCajaRegistradora")) return;
        try {
            var abierta = new veterinaria.servicio.CajaSesionService().obtenerSesionAbierta();
            if (abierta == null) return;
            String fecha = abierta.getFechaApertura() == null ? ""
                    : " desde el " + new java.text.SimpleDateFormat("dd/MM/yyyy 'a las' HH:mm").format(abierta.getFechaApertura());
            JOptionPane.showMessageDialog(this,
                    "Ya existe una sesión de caja abierta" + fecha + ".\n"
                    + "Continuarás trabajando en la misma caja. No se abrirá una nueva.",
                    "Sesión de caja existente", JOptionPane.INFORMATION_MESSAGE);
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo consultar el estado de la caja.",
                    "Caja", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void actualizarForm() {
        fechaHora();
        lblUsuario.setText(Application.getNombreApellidoUsuarioLogeado());
        String estado = operarCaja.estadoCaja();
        lblEstadoCaja.setText(estado);
        if (!"ABIERTA".equals(estado)) {
            efectivoDisponibleCaja.setText("Efectivo disponible en caja: —");
            return;
        }
        try {
            BigDecimal disponible = operarCaja.obtenerEfectivoEsperadoSesionAbierta();
            efectivoDisponibleCaja.setText("Efectivo disponible en caja: " + formatoPesos(disponible));
        } catch (RuntimeException ex) {
            efectivoDisponibleCaja.setText("Efectivo disponible en caja: sin datos");
        }
    }

    private void fechaHora() {
        SimpleDateFormat formatoFecha = new SimpleDateFormat("dd/MM/yyyy");
        lblFechaActual.setText(formatoFecha.format(new Date()));

        SimpleDateFormat formatoHora = new SimpleDateFormat("HH:mm:ss");
        lblHoraActual.setText(formatoHora.format(new Date()));

        if (relojTimer == null) {
            relojTimer = new Timer(1000, e -> lblHoraActual.setText(formatoHora.format(new Date())));
            relojTimer.start();
        }
    }

    private static BigDecimal porcentajeProducto(String valor, String campo, String nombreProducto,
            boolean obligatorio) {
        String dato = valor == null ? "" : valor.trim();
        if (dato.isEmpty()) {
            if (!obligatorio) return BigDecimal.ZERO;
            throw new IllegalArgumentException("El producto \"" + nombreProducto
                    + "\" no tiene un porcentaje de IVA válido. Corrija el IVA en Productos antes de vender.");
        }
        // Solo se admiten porcentajes numéricos, con coma o punto decimal.
        // No convertir textos como "Seleccionar % IVA" en cero: ocultaría un error de carga.
        if (!dato.matches("[0-9]+([.,][0-9]+)?")) {
            throw new IllegalArgumentException("El producto \"" + nombreProducto + "\" tiene "
                    + campo + " inválido (\"" + dato + "\"). Corríjalo en Productos antes de vender.");
        }
        BigDecimal porcentaje = new BigDecimal(dato.replace(',', '.'));
        if (porcentaje.compareTo(BigDecimal.ZERO) < 0
                || porcentaje.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("El porcentaje de " + campo
                    + " del producto \"" + nombreProducto + "\" debe estar entre 0 y 100.");
        }
        return porcentaje;
    }

    private void calcularMontosProductoUnitario(VentaProducto productoAVender, Integer idProducto,
            Integer cantidadVenta, boolean aplicarDescuento) {

        producto = operandoProducto.buscarProductoPorId(idProducto);
        if (producto == null) {
            throw new IllegalArgumentException("No se encontró el producto seleccionado.");
        }

        calcularMontosProductoUnitario(productoAVender, producto, cantidadVenta, aplicarDescuento);
    }

    private void calcularMontosProductoUnitario(VentaProducto productoAVender, Producto producto,
            int cantidadVenta, boolean aplicarDescuento) {
        productoAVender.setIdProducto(producto.getIdProducto());
        productoAVender.setCantidadProducto(cantidadVenta);

        // Precio base
        BigDecimal precio = MoneyUtil.of(producto.getPrecioCosto());

        // Porcentajes (ej: "21" -> 0.21)
        BigDecimal porDescuento = aplicarDescuento
                ? porcentajeProducto(producto.getDescuento(), "descuento", producto.getNombre(), false).movePointLeft(2)
                : BigDecimal.ZERO;

        int decVentas = configService.getInt(ConfiguracionService.KEY_VENTAS_DECIMALES, ConfiguracionService.DEFAULT_VENTAS_DECIMALES);
        RoundingMode rmVentas = configService.getRoundingModeVentas();

        BigDecimal porIva = porcentajeProducto(producto.getIva(), "IVA", producto.getNombre(), true)
                .movePointLeft(2);

        BigDecimal porGanancia = obtenerPorcentajeGananciaProducto(producto)
                .divide(BigDecimal.valueOf(100)); // ej: 40 -> 0.40

        // Cálculos unitarios: costo + ganancia = precio de venta antes de impuestos.
        // El descuento reduce la base imponible antes de aplicar IVA.
        BigDecimal gananciaUnitario = precio.multiply(porGanancia);
        BigDecimal precioVentaAntesIva = precio.add(gananciaUnitario);
        BigDecimal descuentoUnitario = precioVentaAntesIva.multiply(porDescuento);
        BigDecimal baseImponible = precioVentaAntesIva.subtract(descuentoUnitario);
        BigDecimal ivaUnitario = baseImponible.multiply(porIva);

        // Redondear los componentes unitarios conforme a Configuración.
        // Mantener la identidad subtotal - descuento + IVA = total.
        gananciaUnitario = gananciaUnitario.setScale(decVentas, rmVentas);
        precioVentaAntesIva = precio.add(gananciaUnitario);
        descuentoUnitario = precioVentaAntesIva.multiply(porDescuento).setScale(decVentas, rmVentas);
        baseImponible = precioVentaAntesIva.subtract(descuentoUnitario);
        ivaUnitario = baseImponible.multiply(porIva).setScale(decVentas, rmVentas);
        BigDecimal totalUnitario = baseImponible.add(ivaUnitario).setScale(decVentas, rmVentas);

        // Setters (AHORA COINCIDEN LOS TIPOS)
        productoAVender.setPrecioBase(precio);
        productoAVender.setMontoDescuentoUnitario(descuentoUnitario);
        productoAVender.setMontoIVAUnitario(ivaUnitario);
        productoAVender.setMontoGananciaUnitario(gananciaUnitario);
        productoAVender.setMontoTotalUnitario(totalUnitario);
    }

    private void controlarProductosIgualesEnTabla() {
        boolean productoExistente = false;
        for (VentaProducto productoLista : listaProductosAVender) {
            if (Objects.equals(productoLista.getIdProducto(), productoAVender.getIdProducto())) {
                productoLista.setCantidadProducto(productoLista.getCantidadProducto() + productoAVender.getCantidadProducto());
                productoExistente = true;
                break;
            }
        }

        if (!productoExistente) {
            VentaProducto nuevoProducto = new VentaProducto(
                    productoAVender.getIdProducto(),
                    productoAVender.getCantidadProducto(),
                    productoAVender.getPrecioBase(),
                    productoAVender.getMontoDescuentoUnitario(),
                    productoAVender.getMontoIVAUnitario(),
                    productoAVender.getMontoGananciaUnitario(),
                    productoAVender.getMontoTotalUnitario()
            );
            listaProductosAVender.add(nuevoProducto);
        }
    }

    private static String formatoPesos(BigDecimal importe) {
        return "$ " + MoneyUtil.format(importe);
    }

    private void cargarProductosEnTabla(List<VentaProducto> listaProductos) {
        DefaultTableModel modelo = (DefaultTableModel) tableVentas.getModel();
        modelo.setRowCount(0);
        BigDecimal acumulaSubTotal = BigDecimal.ZERO;
        BigDecimal acumulaDescuento = BigDecimal.ZERO;
        BigDecimal acumulaIva = BigDecimal.ZERO;
        BigDecimal acumulaTotalTabla = BigDecimal.ZERO;

        for (VentaProducto productoCarga : listaProductos) {
            Producto producto = operandoProducto.buscarProductoPorId(productoCarga.getIdProducto());
            if (producto == null) {
                AppLog.warning(FormCajaRegistradora.class, "Producto no encontrado al cargar tabla de ventas. id=" + productoCarga.getIdProducto());
                continue;
            }

            BigDecimal cantidad = BigDecimal.valueOf(productoCarga.getCantidadProducto());

            // Montos unitarios desde VentaProducto (ya BigDecimal)
            BigDecimal totalUnitario = productoCarga.getMontoTotalUnitario();
            BigDecimal ivaUnitario = productoCarga.getMontoIVAUnitario();
            BigDecimal descuentoUnitario = productoCarga.getMontoDescuentoUnitario();
            BigDecimal gananciaUnitario = productoCarga.getMontoGananciaUnitario();

            BigDecimal precioBase = BigDecimal.valueOf(producto.getPrecioCosto());

            BigDecimal totalProducto = totalUnitario.multiply(cantidad);
            BigDecimal totalIva = ivaUnitario.multiply(cantidad);
            BigDecimal totalDescuento = descuentoUnitario.multiply(cantidad);

            // Subtotal = (precio base + ganancia) * cantidad
            BigDecimal subTotalProducto = precioBase.add(gananciaUnitario).multiply(cantidad);

            acumulaSubTotal = acumulaSubTotal.add(subTotalProducto);
            acumulaDescuento = acumulaDescuento.add(totalDescuento);
            acumulaIva = acumulaIva.add(totalIva);
            acumulaTotalTabla = acumulaTotalTabla.add(totalProducto);

            Object[] fila = new Object[]{
                producto.getCodigo(),
                producto.getNombre(),
                formatoPesos(precioBase.add(gananciaUnitario)),
                formatoPesos(totalIva),
                formatoPesos(totalDescuento),
                productoCarga.getCantidadProducto(),
                formatoPesos(totalProducto),
                producto.getStock()
            };

            modelo.addRow(fila);
        }

// Mostrar montos formateados (usa tu MoneyUtil del Punto 2)
        txtSubtotalVenta.setText(formatoPesos(acumulaSubTotal));
        txtDescuentoVenta.setText(formatoPesos(acumulaDescuento));
        txtIvaVenta.setText(formatoPesos(acumulaIva));
        txtTotalVenta.setText(formatoPesos(acumulaTotalTabla));

        operandoTablas.asegurarSeleccionUnica(tableVentas);
    }

    
private void generarReporte(Integer idRecibo) {
        // Reemplazo Jasper -> PDFBox (ComprobantePdfService)
        try {
            java.io.File pdf = comprobantePdf.generarReciboVentaPdf(idRecibo.longValue());

            boolean imprimirAuto = configService.getBoolean(
                    ConfiguracionService.KEY_VENTAS_IMPRIMIR_COMPROBANTE_AUTOMATICO,
                    ConfiguracionService.DEFAULT_VENTAS_IMPRIMIR_COMPROBANTE_AUTOMATICO != 0
            );
            boolean abrirPdf = configService.getBoolean(
                    ConfiguracionService.KEY_VENTAS_ABRIR_COMPROBANTE_PDF,
                    ConfiguracionService.DEFAULT_VENTAS_ABRIR_COMPROBANTE_PDF != 0
            );

            if (imprimirAuto) {
                try {
                    comprobantePdf.imprimirArchivo(pdf,
                            veterinaria.reportes.core.ReporteTipo.RECIBO_VENTA,
                            new veterinaria.reportes.core.ReporteRequest().put("idRecibo", idRecibo.longValue()));
                } catch (Exception e) {
                    // No abortar por falla de impresión; dejamos el PDF generado.
                    AppLog.warning(FormCajaRegistradora.class, "No se pudo imprimir automáticamente: " + e.getMessage(), e);
                }
            }
            if (abrirPdf) {
                comprobantePdf.abrirArchivo(pdf);
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "No se pudo generar/abrir el comprobante PDF. " + ex.getMessage(),
                    "Comprobante",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onClienteCCSeleccionado() {
        clienteCobroVisible.setText("");
        txtMontoPagoCC.setText("");
        actualizarAccionesCobro(false);
        ClienteItem clienteSeleccionado = (ClienteItem) jcbClienteCobro.getSelectedItem();
        if (clienteSeleccionado == null || clienteSeleccionado.getIdCliente() == null || clienteSeleccionado.getIdCliente() == 0) {
            txtSaldoCuentaCorriente.setText("");
            ((DefaultTableModel) tableCuentaCorriente.getModel()).setRowCount(0);
            return;
        }

        Cliente cliente = operandoCliente.buscarPorId(clienteSeleccionado.getIdCliente());
        if (cliente == null) {
            txtSaldoCuentaCorriente.setText("");
            ((DefaultTableModel) tableCuentaCorriente.getModel()).setRowCount(0);
            JOptionPane.showMessageDialog(this, "No se encontró el cliente seleccionado.");
            return;
        }

        CuentaCorrienteDAO operandoCC = new CuentaCorrienteDAO();
        CuentaCorriente cuentaCorriente = operandoCC.buscarPorIdCliente(cliente.getIdCliente());
        if (cuentaCorriente == null) {
            txtSaldoCuentaCorriente.setText("");
            ((DefaultTableModel) tableCuentaCorriente.getModel()).setRowCount(0);
            JOptionPane.showMessageDialog(this, "El cliente seleccionado no posee Cuenta Corriente.");
            return;
        }

        try {
            cuentaCorriente = new MoraCuentaCorrienteService()
                    .revisarCuenta(cuentaCorriente.getIdCuentaCorriente(), java.time.LocalDate.now());
        } catch (RuntimeException ex) {
            txtSaldoCuentaCorriente.setText("");
            ((DefaultTableModel) tableCuentaCorriente.getModel()).setRowCount(0);
            JOptionPane.showMessageDialog(this, ex.getMessage(), "No se pudo consultar la cuenta",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (!MoraCuentaCorrienteService.admiteCobro(cuentaCorriente)) {
            txtSaldoCuentaCorriente.setText("");
            ((DefaultTableModel) tableCuentaCorriente.getModel()).setRowCount(0);
            JOptionPane.showMessageDialog(this, "Cuenta Inactiva!");
            return;
        }

        int idCuentaCorriente = cuentaCorriente.getIdCuentaCorriente();
        AppLog.info(FormCajaRegistradora.class, "ID CUENTA CORRIENTE: " + idCuentaCorriente);
        Calendar calendar = Calendar.getInstance();
        calendar.set(2000, Calendar.JANUARY, 1, 0, 0, 0);
        Date fechaDesde = calendar.getTime();
        java.util.Date fechaHasta = new Date();
        java.sql.Date sqlFechaDesde = (fechaDesde != null) ? new java.sql.Date(fechaDesde.getTime()) : null;
        java.sql.Date sqlFechaHasta = (fechaHasta != null) ? new java.sql.Date(fechaHasta.getTime()) : null;
        movimientosCC = operarCCMovimientos.obtenerMovimientosEnRango(idCuentaCorriente, sqlFechaDesde, sqlFechaHasta);
        cargarCCenTabla(movimientosCC);
        CuentaCorrienteMovimientoDAO operandoMovimientosCC = new CuentaCorrienteMovimientoDAO();
        BigDecimal creditos = operandoMovimientosCC.sumarCreditos(idCuentaCorriente);
        BigDecimal debitos = operandoMovimientosCC.sumarDebitos(idCuentaCorriente);
        BigDecimal saldoInterno = cuentaCorriente.getSaldoActual() != null
                ? cuentaCorriente.getSaldoActual() : creditos.subtract(debitos);
        clienteCobroVisible.setText(clienteSeleccionado.toString());
        if (saldoInterno.signum() < 0) {
            txtSaldoCuentaCorriente.setText("Saldo adeudado: " + formatoPesos(saldoInterno.abs()));
        } else if (saldoInterno.signum() > 0) {
            txtSaldoCuentaCorriente.setText("Saldo a favor: " + formatoPesos(saldoInterno));
        } else {
            txtSaldoCuentaCorriente.setText("Al día");
        }
        actualizarAccionesCobro(saldoInterno.signum() < 0);
    }

    private void cargarCCenTabla(List<CuentaCorrienteMovimiento> movimientos) {
        DefaultTableModel modelo = (DefaultTableModel) tableCuentaCorriente.getModel();
        modelo.setRowCount(0);
        AppLog.info(FormCajaRegistradora.class, "Cargando movimientos en tabla Cobros Cuenta Corriente..");
        AppLog.info(FormCajaRegistradora.class, "Movimientos: " + movimientos.size());
        for (CuentaCorrienteMovimiento movimiento : movimientos) {
            Object[] fila = new Object[]{
                movimiento.getIdMovimiento(),
                movimiento.getDescripcion(),
                movimiento.getTipoMovimiento(),
                movimiento.getFechaMovimiento(),
                movimiento.getMonto(),};
            modelo.addRow(fila);
        }
        tableCuentaCorriente.repaint();
        tableCuentaCorriente.revalidate();
        operarTabla.asegurarSeleccionUnica(tableCuentaCorriente);
    }

    private void cierreDeCajaDiario() {
        if (!"ABIERTA".equals(operarCaja.estadoCaja())) {
            JOptionPane.showMessageDialog(this, "No existe una sesión de caja abierta.", "Cierre de caja", JOptionPane.WARNING_MESSAGE);
            return;
        }
        jpRegistrarCobros.setVisible(false); jpAperturaCaja.setVisible(false);
        jpRegistrarVentas.setVisible(false); jpRegistrarCompras.setVisible(false); jpCierreCaja.setVisible(true);
        BigDecimal esperado = operarCaja.obtenerEfectivoEsperadoSesionAbierta();
        txtIngresoCierreCaja.setText(MoneyUtil.format(esperado));
        txtMontoCierreCaja.setText("");
        actualizarDiferenciaCierre();
        txtIngresoCierreCaja.setEditable(false);
        txtEgresosCierreCaja.setEditable(false);
        txtMontoCierreCaja.requestFocusInWindow();
    }

    private Date truncDate(Date d) {
        if (d == null) {
            return null;
        }
        Calendar cal = Calendar.getInstance();
        cal.setTime(d);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }
    
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnAbrirCaja;
    private javax.swing.JButton btnAgregarMetodoPago;
    private javax.swing.JButton btnAgregarProductoVenta;
    private javax.swing.JButton btnCancelarAperturaCaja;
    private javax.swing.JButton btnCancelarCierreCaja;
    private javax.swing.JButton btnCancelarCompra;
    private javax.swing.JButton btnCancelarRegistroVenta;
    private javax.swing.JButton btnCancelarRegistroVenta1;
    private javax.swing.JButton btnCerrarCaja;
    private javax.swing.JButton btnCobros;
    private javax.swing.JButton btnCompras;
    private javax.swing.JButton btnPagosProveedores;
    private javax.swing.JButton btnConfirmarVenta;
    private javax.swing.JButton btnLimpiarPagos;
    private javax.swing.JButton btnLimpiarPagosCompras;
    private javax.swing.JButton btnLimpiarVenta;
    private javax.swing.JButton btnRegistrarAperturaCaja;
    private javax.swing.JButton btnRegistrarCierreCaja;
    private javax.swing.JButton btnRegistrarCobro;
    private javax.swing.JButton btnRegistrarCompra;
    private javax.swing.JButton btnRegistrarPagoCompra;
    private javax.swing.JButton btnRegistrarVenta;
    private javax.swing.JButton btnVentas;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator10;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator3;
    private javax.swing.JSeparator jSeparator4;
    private javax.swing.JSeparator jSeparator5;
    private javax.swing.JSeparator jSeparator7;
    private javax.swing.JSeparator jSeparator8;
    private javax.swing.JSeparator jSeparator9;
    private javax.swing.JComboBox<ClienteItem> jcbClienteCobro;
    private javax.swing.JComboBox<ClienteItem> jcbClienteVenta;
    private javax.swing.JComboBox<MetodoPagoItem> jcbMetodoDePago;
    private javax.swing.JComboBox<MetodoPagoItem> jcbMetodoDePagoCompra;
    private javax.swing.JComboBox<ProductoItem> jcbProductoVenta;
    private javax.swing.JComboBox<ProveedorItem> jcbProveedorCompra;
    private com.toedter.calendar.JDateChooser jdcFechaFacturaDeCompra;
    private javax.swing.JPanel jpAperturaCaja;
    private javax.swing.JPanel jpCierreCaja;
    private javax.swing.JPanel jpFormaDePago;
    private javax.swing.JPanel jpHadear;
    private javax.swing.JPanel jpInfoCaja;
    private javax.swing.JPanel jpRegistrarCobros;
    private javax.swing.JPanel jpRegistrarCompras;
    private javax.swing.JPanel jpRegistrarVentas;
    private javax.swing.JLabel lbApertura;
    private javax.swing.JLabel lbCajaRegistradora;
    private javax.swing.JLabel lbCantidad;
    private javax.swing.JLabel lbCierreCaja;
    private javax.swing.JLabel lbCliente;
    private javax.swing.JLabel lbCliente1;
    private javax.swing.JLabel lbCompras;
    private javax.swing.JLabel lbDescuento;
    private javax.swing.JLabel lbEgreso;
    private javax.swing.JLabel lbEstadoCajaDesc;
    private javax.swing.JLabel lbFechaDesc;
    private javax.swing.JLabel lbFechaFacturaCompra;
    private javax.swing.JLabel lbFormaDePago;
    private javax.swing.JLabel lbFormaDePago1;
    private javax.swing.JLabel lbFormaDePago2;
    private javax.swing.JLabel lbFormaDePagoCompra;
    private javax.swing.JLabel lbIngreso;
    private javax.swing.JLabel lbIva;
    private javax.swing.JLabel lbMontoCompra;
    private javax.swing.JLabel lbMontoDesc;
    private javax.swing.JLabel lbMontoDesc1;
    private javax.swing.JLabel lbMontoDesc2;
    private javax.swing.JLabel lbMontoDesc3;
    private javax.swing.JLabel lbMontoFinal;
    private javax.swing.JLabel lbMontoInicial;
    private javax.swing.JLabel lbNumeroFactura;
    private javax.swing.JLabel lbNumeroFacturaCompra;
    private javax.swing.JLabel lbProducto;
    private javax.swing.JLabel lbProveedorCompra;
    private javax.swing.JLabel lbSignoPeso;
    private javax.swing.JLabel lbSignoPeso1;
    private javax.swing.JLabel lbSignoPeso2;
    private javax.swing.JLabel lbSignoPeso3;
    private javax.swing.JLabel lbSignoPeso4;
    private javax.swing.JLabel lbSignoPeso5;
    private javax.swing.JLabel lbSignoPeso6;
    private javax.swing.JLabel lbSignoPeso8;
    private javax.swing.JLabel lbSignoPesoCompra;
    private javax.swing.JLabel lbSingoP;
    private javax.swing.JLabel lbSubTotal;
    private javax.swing.JLabel lbTotal;
    private javax.swing.JLabel lbTotalFacturaCompra;
    private javax.swing.JLabel lbUsuarioDesc;
    private javax.swing.JLabel lblEstadoCaja;
    private javax.swing.JLabel lblFechaActual;
    private javax.swing.JLabel lblHoraActual;
    private javax.swing.JLabel lblUsuario;
    private javax.swing.JScrollPane scroll1;
    private javax.swing.JScrollPane scroll2;
    private javax.swing.JScrollPane scroll3;
    private javax.swing.JScrollPane scroll4;
    private javax.swing.JTable tableCuentaCorriente;
    private javax.swing.JTable tableFormaDePago;
    private javax.swing.JTable tablePagosCompra;
    private javax.swing.JTable tableVentas;
    private javax.swing.JTextField txtCantidadVenta;
    private javax.swing.JTextField txtDescuentoVenta;
    private javax.swing.JTextField txtEgresosCierreCaja;
    private javax.swing.JTextField txtIngresoCierreCaja;
    private javax.swing.JTextField txtIvaVenta;
    private javax.swing.JTextField txtMontoCierreCaja;
    private javax.swing.JTextField txtMontoFacturaCompra;
    private javax.swing.JTextField txtMontoFormaDePago;
    private javax.swing.JTextField txtMontoInicialCaja;
    private javax.swing.JTextField txtMontoPagoCC;
    private javax.swing.JTextField txtNumeroFactura;
    private javax.swing.JTextField txtSaldoCuentaCorriente;
    private javax.swing.JTextField txtSaldoPendiente;
    private javax.swing.JTextField txtSubtotalVenta;
    private javax.swing.JTextField txtTotalFacturaCompra;
    private javax.swing.JTextField txtTotalVenta;
    // End of variables declaration//GEN-END:variables

}
