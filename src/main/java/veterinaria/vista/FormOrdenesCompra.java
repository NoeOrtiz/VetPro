
package veterinaria.vista;

import veterinaria.util.ui.EstiloHibrido;
import com.toedter.calendar.JDateChooser;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ItemEvent;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.ReporteEjecutor;
import veterinaria.reportes.pdf.ReporteSelectorUtil;
import java.text.NumberFormat;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import veterinaria.util.PaginacionTablas;
import veterinaria.vista.table.TableGradientCell;
import veterinaria.vista.table.TableGradientCheckBoxRenderer;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JOptionPane;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import veterinaria.controlador.CompraOrdenControlador;
import veterinaria.controlador.ProductoControlador;
import veterinaria.controlador.ProveedorControlador;
import veterinaria.entidad.CompraOrden;
import veterinaria.entidad.CompraOrdenEstado;
import veterinaria.entidad.CompraOrdenItem;
import veterinaria.entidad.Producto;
import veterinaria.entidad.Proveedor;
import veterinaria.entidad.util.ProductoItem;
import veterinaria.entidad.util.ProveedorItem;
import veterinaria.util.PermisoUI;
import veterinaria.vista.application.Application;

public class FormOrdenesCompra extends javax.swing.JPanel implements veterinaria.util.ui.ConfiguracionEditable {
    @Override public boolean confirmarSalidaBorrador(){return !(modoEdicion && jpRegistrarPedidos.isShowing())||veterinaria.util.ui.ConfiguracionEditable.confirmar(this);}


    // ===== Dependencias (patrón existente del proyecto) =====
    private final CompraOrdenControlador ordenCtrl = new CompraOrdenControlador();
    private final ProveedorControlador proveedorCtrl = new ProveedorControlador();
    private final ProductoControlador productoCtrl = new ProductoControlador();

    // ===== Estado del formulario =====
    private CompraOrden ordenEnEdicion = null; // null = no hay orden cargada
    private boolean modoEdicion = false;

    
    // ===== Selección / Preview =====
// ===== Formatos =====
    private final SimpleDateFormat fmtFecha = new SimpleDateFormat("dd/MM/yyyy", new Locale("es", "AR"));
    private final NumberFormat moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-AR"));
    private final JButton limpiarBusqueda = new JButton("Limpiar");
    private static final String ESTADO_BORRADOR = "Borrador";
    private final JButton verOrden = new JButton("Ver OC");
    private final JButton imprimirListado = new JButton("Imprimir listado");
    private final JButton editarLinea = new JButton("Editar línea");
    private final JButton buscarProveedorOrden = new JButton("Buscar proveedor");
    private final JButton altaProveedorOrden = new JButton("Nuevo proveedor");
    private final JTextField proveedorElegido = new JTextField();
    private final JTextField unidadProducto = new JTextField();
    private PaginacionTablas paginasItems;
    private final JButton buscarProductoOrden = new JButton("Buscar producto");
    private final JTextField productoElegido = new JTextField();
    private Integer productoElegidoId;
    private final JButton imprimirOrden = new JButton("Imprimir OC");
    private final JButton btnHistorial = new JButton("Historial");
    private final JButton historialListado = new JButton("Historial");
    private final List<JComponent> controlesEdicionLinea = new ArrayList<>();
    private javax.swing.table.TableColumn columnaSeleccionLinea;
    private JPanel tarjetaProductosEditor, espacioProductosEditor, pieProductosEditor;
    private final JButton guardarYConfirmar = new JButton("Guardar y enviar a aprobación");
    private final JButton cerrarParcial = new JButton("Cerrar parcial");
    private final JButton flujoDetalle = new JButton();
    private final JTextField observaciones = new JTextField();
    private final JTextField costoUnitario = new JTextField();
    private final JLabel estadoEditor = new JLabel(ESTADO_BORRADOR) {
        @Override
        protected void paintComponent(java.awt.Graphics grafico) {
            java.awt.Graphics2D g = (java.awt.Graphics2D) grafico.create();
            try {
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(colorEstado(getText(), true));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            } finally {
                g.dispose();
            }
            super.paintComponent(grafico);
        }
    };
    private final JLabel totalEditor = new JLabel();
    private final JLabel resumenEditor = new JLabel();
    private JPanel filaBusqueda;
    private JPanel filaAcciones;
    private PaginacionTablas paginas;
    private final java.awt.CardLayout tarjetasOrden = new java.awt.CardLayout();
    private final JPanel vistasOrden = new JPanel(tarjetasOrden);
    private boolean permisoNueva;
    private boolean permisoGuardar;
    private boolean restableciendoFiltro;
    private boolean permisoEditar;
    private boolean permisoAnular;
    private boolean permisoConfirmar;

    public FormOrdenesCompra() {
        initComponents();
        configurarPresentacion();
        PermisoUI.aplicar(this);
        permisoNueva = btnNuevaOrdenCompra.isEnabled();
        permisoGuardar = btnGuardarOrden.isEnabled();
        permisoEditar = btnEditarOrdenPedido.isEnabled();
        permisoAnular = btnEliminarOrdenPedido.isVisible();
        permisoConfirmar = btnConfirmarOrden.isEnabled();
        postInit();
    }

    private void postInit() {
        // UX
        mostrarListado();
        tableOrdenesDeCompras.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableOrdenPedido.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Selección automática + acciones por click/selección
        initTableSelectionBehaviors();

        // Combos + listeners
        initCombos();
        initListeners();

        // Cargar lista
        cargarListaOrdenes();
        setModoEdicion(false);
    }

    // =======================
    // Inicialización de UI
    // =======================
    private void initCombos() {
        // Filtro estados
        DefaultComboBoxModel<String> mFiltro = new DefaultComboBoxModel<>();
        mFiltro.addElement("Todos");
        for (CompraOrdenEstado estado : CompraOrdenEstado.values()) {
            if (estado != CompraOrdenEstado.CONFIRMADA) mFiltro.addElement(estado.etiqueta());
        }
        jcbFiltarEstadoOrden.setModel(mFiltro); 

        // Proveedores
        DefaultComboBoxModel<ProveedorItem> mProv = new DefaultComboBoxModel<>();
        mProv.addElement(new ProveedorItem(null, "Seleccionar Proveedor"));
        for (Proveedor p : proveedorCtrl.buscarTodosLosProveedores()) {
            String rs = (p.getRazonSocial() != null && !p.getRazonSocial().isBlank())
                    ? p.getRazonSocial()
                    : (p.getPersona() != null ? (p.getPersona().getNombre() + " " + p.getPersona().getApellido()) : "Proveedor " + p.getIdProveedor());
            mProv.addElement(new ProveedorItem(p.getIdProveedor(), rs));
        }
        jcbProveedor.setModel(mProv);

        actualizarProveedorYProductos();
    }

    private void initListeners() {
        jcbFiltarEstadoOrden.addItemListener(e -> {
            if (!restableciendoFiltro && e.getStateChange() == ItemEvent.SELECTED) cargarListaOrdenes();
        });
        limpiarBusqueda.addActionListener(e -> {
            restableciendoFiltro = true;
            try {
                paginas.limpiarBusqueda();
                jcbFiltarEstadoOrden.setSelectedIndex(0);
            } finally {
                restableciendoFiltro = false;
            }
            cargarListaOrdenes();
            txtBusquedaOrdenCompra.requestFocusInWindow();
        });
        verOrden.addActionListener(e -> abrirOrden(getIdOrdenSeleccionadaEnLista()));
        imprimirListado.addActionListener(e -> imprimirOrdenes());
        editarLinea.addActionListener(e -> editarLineaSeleccionada());
        buscarProveedorOrden.addActionListener(e -> abrirSelectorProveedor());
        altaProveedorOrden.addActionListener(e -> abrirAltaProveedor());
        buscarProductoOrden.addActionListener(e -> abrirSelectorProducto());
        jcbProveedor.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) actualizarProveedorYProductos();
        });
        imprimirOrden.addActionListener(e -> imprimirDetalleOrden());
        btnHistorial.addActionListener(e -> abrirHistorial(ordenEnEdicion));
        historialListado.addActionListener(e -> {
            Integer id = getIdOrdenSeleccionadaEnLista();
            if (id != null) abrirHistorial(ordenCtrl.buscarPorId(id));
        });
        guardarYConfirmar.addActionListener(e -> guardarOrden(true));
        cerrarParcial.addActionListener(e -> cerrarOrdenParcial());
        flujoDetalle.addActionListener(e -> {
            if (ordenEnEdicion != null && !modoEdicion) avanzarOrden(ordenEnEdicion.getIdCompraOrden());
        });



    }


    private void initTableSelectionBehaviors() {
        veterinaria.util.GestorTablas.instalarSeleccion(tableOrdenesDeCompras, this::onOrdenListaSeleccionada);
        tableOrdenesDeCompras.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evento) {
                if (evento.getClickCount() != 2 || !SwingUtilities.isLeftMouseButton(evento)) return;
                int filaVista = tableOrdenesDeCompras.rowAtPoint(evento.getPoint());
                int columnaVista = tableOrdenesDeCompras.columnAtPoint(evento.getPoint());
                if (filaVista < 0 || columnaVista < 0
                        || tableOrdenesDeCompras.convertColumnIndexToModel(columnaVista) == 0) return;
                int filaModelo = tableOrdenesDeCompras.convertRowIndexToModel(filaVista);
                abrirOrden((Integer) tableOrdenesDeCompras.getModel().getValueAt(filaModelo, 1));
            }
        });

        // 2) Tabla de items (productos) de la orden: al clickear, seleccionar fila y rellenar combos + cantidad
        tableOrdenPedido.setRowSelectionAllowed(true);
        tableOrdenPedido.setColumnSelectionAllowed(false);
        tableOrdenPedido.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onItemOrdenSeleccionado();
            }
        });
        tableOrdenPedido.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int row = tableOrdenPedido.rowAtPoint(e.getPoint());
                if (row >= 0 && modoEdicion) {
                    if (tableOrdenPedido.columnAtPoint(e.getPoint()) > 0) {
                        tableOrdenPedido.setValueAt(Boolean.TRUE, row, 0);
                    }
                    tableOrdenPedido.setRowSelectionInterval(row, row);
                }
            }
        });

        // Estado inicial de botones
        onOrdenListaSeleccionada();
    }

    private void onOrdenListaSeleccionada() {
        int vista = new veterinaria.util.ManejoTablas().comprobarElementoSeleccionado(tableOrdenesDeCompras);
        boolean seleccionado = vista >= 0;
        CompraOrdenEstado estado = seleccionado ? (CompraOrdenEstado) tableOrdenesDeCompras.getModel()
                .getValueAt(tableOrdenesDeCompras.convertRowIndexToModel(vista), 10) : null;
        CompraOrdenEstado siguiente = estado == null ? null : estado.siguienteAntesDeRecepcion();
        verOrden.setEnabled(seleccionado);
        historialListado.setEnabled(seleccionado);
        btnEditarOrdenPedido.setEnabled(estado == CompraOrdenEstado.BORRADOR && permisoEditar);
        btnEliminarOrdenPedido.setEnabled(estado != null && estado.admiteAnulacion() && permisoAnular);
        actualizarBotonFlujo(btnConfirmarOrden, siguiente);
        btnConfirmarOrden.setEnabled(siguiente != null && permisoConfirmar);
        cerrarParcial.setVisible(estado == CompraOrdenEstado.REC_PARCIAL);
        cerrarParcial.setEnabled(permisoConfirmar);
        imprimirListado.setEnabled(tableOrdenesDeCompras.getRowCount() > 0);
    }

    /**
     * Modo "preview": al seleccionar una orden en la lista, se carga en el panel
     * para visualizar detalles sin entrar en edición. Si la orden es BORRADOR,
     * se habilitan los botones Editar/Confirmar (según reglas); si no, quedan deshabilitados.
     */
    private void abrirOrden(Integer id) {
        if (id == null) return;
        CompraOrden orden = ordenCtrl.buscarPorId(id);
        if (orden == null) {
            JOptionPane.showMessageDialog(this, "No se encontró la orden seleccionada.");
            return;
        }
        mostrarPreview(orden);
    }

    private void mostrarPreview(CompraOrden o) {
        if (o == null) return;

        mostrarEditor("Orden " + o.getNumeroOrden());

        // Cargar la orden en el formulario en modo solo lectura
        this.ordenEnEdicion = o;
        setModoEdicion(false);

        cargarOrdenEnFormulario(o);

        // En preview, no se debería poder modificar valores desde el teclado aunque estén disabled
        txtNumeroOrden.setEditable(false);
        btnCancelarOrden.setText("Cerrar");
        btnCancelarOrden.setEnabled(true);
        CompraOrdenEstado estado = o.getEstado();
        boolean mostrarFlujo = permisoConfirmar && (estado == CompraOrdenEstado.BORRADOR
                || estado == CompraOrdenEstado.PEND_APROBACION);
        if (mostrarFlujo) actualizarBotonFlujo(flujoDetalle, estado.siguienteAntesDeRecepcion());
        flujoDetalle.setVisible(mostrarFlujo);
    }


    private void onItemOrdenSeleccionado() {
        if (!modoEdicion) return;
        int row = tableOrdenPedido.getSelectedRow();
        editarLinea.setEnabled(row >= 0 && !isOrdenConfirmada());
        if (row < 0) return;

        // Columnas esperadas en tabla de items: [0]=sel, [1]=codigo, [2]=producto, [3]=cantidad, ...
        String codigo = safe(tableOrdenPedido.getValueAt(row, 1), "");
        String nombre = safe(tableOrdenPedido.getValueAt(row, 2), "");
        int cantidad = parseIntSafe(tableOrdenPedido.getValueAt(row, 3));

        // Rellenar cantidad
        txtCantidadProducto.setText(cantidad > 0 ? String.valueOf(cantidad) : "");

        // Seleccionar el producto de la línea sin modificar el rubro del proveedor.
        Producto p = buscarProductoPorCodigoONombre(codigo, nombre);
        mostrarProductoElegido(p);
        costoUnitario.setText(moneda.format(parseBigDecimalSafe(tableOrdenPedido.getValueAt(row, 4))));
    }

    private Producto buscarProductoPorCodigoONombre(String codigo, String nombre) {
        List<Producto> productos = productoCtrl.buscarTodosLosProductos();
        if (codigo != null && !codigo.isBlank()) {
            for (Producto p : productos) {
                if (p.getCodigo() != null && p.getCodigo().trim().equalsIgnoreCase(codigo.trim())) {
                    return p;
                }
            }
        }
        if (nombre != null && !nombre.isBlank()) {
            for (Producto p : productos) {
                if (p.getNombre() != null && p.getNombre().trim().equalsIgnoreCase(nombre.trim())) {
                    return p;
                }
            }
        }
        return null;
    }

    // Acciones principales
    private void btnNuevaOrdenCompraActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnNuevaOrdenCompraActionPerformed
        crearNuevaOrden();
    }//GEN-LAST:event_btnNuevaOrdenCompraActionPerformed

    private void btnEliminarOrdenPedidoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEliminarOrdenPedidoActionPerformed
        anularOrdenSeleccionada();
    }//GEN-LAST:event_btnEliminarOrdenPedidoActionPerformed

    private void btnGuardarOrdenActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnGuardarOrdenActionPerformed
        guardarOrden(false);
    }//GEN-LAST:event_btnGuardarOrdenActionPerformed

    private void btnCancelarOrdenActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarOrdenActionPerformed
        cancelarEdicion();
    }//GEN-LAST:event_btnCancelarOrdenActionPerformed

    private void btnLimpiarOrdenActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLimpiarOrdenActionPerformed
        limpiarFormularioEdicion();
    }//GEN-LAST:event_btnLimpiarOrdenActionPerformed

    private void btnQuitarProductoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnQuitarProductoActionPerformed
        quitarItemsSeleccionados();
    }//GEN-LAST:event_btnQuitarProductoActionPerformed

    private void btnAgregarProductoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnAgregarProductoActionPerformed
        agregarProductoALaOrden();
    }//GEN-LAST:event_btnAgregarProductoActionPerformed

    // =======================
    // Lógica de negocio
    // =======================

    private void crearNuevaOrden() {
        ordenEnEdicion = new CompraOrden();
        ordenEnEdicion.setEstado(CompraOrdenEstado.BORRADOR);
        ordenEnEdicion.setFechaPedido(new Date());

        mostrarEditor("Nueva orden de compra");
        limpiarFormularioEdicion();

        // Defaults
        jdcFechaPedido.setDate(new Date());
        txtNumeroOrden.putClientProperty("JTextField.placeholderText", "Automático al guardar");
        txtNumeroOrden.setEditable(true);

        setModoEdicion(true);
        aplicarBloqueoPorEstado();
        SwingUtilities.invokeLater(buscarProveedorOrden::requestFocusInWindow);
        revalidate();
        repaint();
    }

    private void editarOrdenSeleccionada() {
        Integer id = getIdOrdenSeleccionadaEnLista();
        if (id == null) {
            JOptionPane.showMessageDialog(this, "Seleccioná una orden de la lista.");
            return;
        }

        CompraOrden o = ordenCtrl.buscarPorId(id);
        if (o == null) {
            JOptionPane.showMessageDialog(this, "No se encontró la orden seleccionada.");
            return;
        }

        // Regla: solo se puede editar una orden en BORRADOR
        if (o.getEstado() != null && o.getEstado() != CompraOrdenEstado.BORRADOR) {
            JOptionPane.showMessageDialog(this, "Solo se puede editar una orden pendiente de confirmar.");
            return;
        }

        ordenEnEdicion = o;
        mostrarEditor("Editar orden de compra");
        cargarOrdenEnFormulario(o);
        setModoEdicion(true);
        aplicarBloqueoPorEstado();
    }

    private void anularOrdenSeleccionada() {
        Integer id = getIdOrdenSeleccionadaEnLista();
        if (id == null) {
            JOptionPane.showMessageDialog(this, "Seleccioná una orden de la lista.");
            return;
        }

        CompraOrden o = ordenCtrl.buscarPorId(id);
        if (o == null) {
            JOptionPane.showMessageDialog(this, "No se encontró la orden seleccionada.");
            return;
        }
        if (o.getEstado() == null || !o.getEstado().admiteAnulacion()) {
            JOptionPane.showMessageDialog(this, "La orden no se puede anular en su estado actual.");
            return;
        }

        int ok = JOptionPane.showConfirmDialog(
                this,
                "¿Anular la orden seleccionada?\n(No se borrará: quedará como ANULADA)",
                "Confirmar",
                JOptionPane.YES_NO_OPTION
        );
        if (ok != JOptionPane.YES_OPTION) return;

        boolean r = ordenCtrl.anular(id);
        if (!r) {
            JOptionPane.showMessageDialog(this, "No se pudo anular. Verificá si la orden tiene recepciones o cambió de estado.");
            return;
        }
        cargarListaOrdenes();
        JOptionPane.showMessageDialog(this, "Orden anulada.");
    }

    private String accionEstado(CompraOrdenEstado destino) {
        return switch (destino) {
            case PEND_APROBACION -> "Enviar a aprobación";
            case APROBADA -> "Revisar aprobación";
            case ENVIADA -> "Marcar como enviada";
            default -> destino.etiqueta();
        };
    }

    private void actualizarBotonFlujo(JButton boton, CompraOrdenEstado destino) {
        boton.setText(destino == null ? "Enviar a aprobación" : accionEstado(destino));
        String icono = destino == CompraOrdenEstado.APROBADA ? "revisar_aprobacion.svg" : "enviar.svg";
        EstiloHibrido.estilizarAccionOperacion(boton, icono);
        Object estilo = boton.getClientProperty("FlatLaf.style");
        if (estilo instanceof String s) {
            boton.putClientProperty("FlatLaf.style", s.replace("margin: 4,12,4,12", "margin: 4,17,4,17"));
        }
        dimensionarAccionesOC(boton);
        boton.revalidate();
    }

    private void dimensionarAccionesOC(JButton... botones) {
        int alto = com.formdev.flatlaf.util.UIScale.scale(EstiloHibrido.ALTO_BOTON_ACCION);
        for (JButton boton : botones) {
            boton.setPreferredSize(null);
            Dimension natural = boton.getUI().getPreferredSize(boton);
            int ancho = Math.max(natural.width, com.formdev.flatlaf.util.UIScale.scale(84));
            if (boton == btnConfirmarOrden || boton == flujoDetalle) {
                int texto = boton.getFontMetrics(boton.getFont()).stringWidth("Marcar como enviada");
                ancho = Math.max(ancho, texto + com.formdev.flatlaf.util.UIScale.scale(48));
            }
            boton.setPreferredSize(new Dimension(ancho, alto));
        }
    }

    private void confirmarOrdenSeleccionada() {
        avanzarOrden(getIdOrdenSeleccionadaEnLista());
    }

    private void avanzarOrden(Integer id) {
        if (!permisoConfirmar || id == null) return;
        CompraOrden orden = ordenCtrl.buscarPorId(id);
        if (orden == null || orden.getEstado() == null) return;
        CompraOrdenEstado siguiente = orden.getEstado().siguienteAntesDeRecepcion();
        if (siguiente == null) return;
        if (orden.getEstado() == CompraOrdenEstado.PEND_APROBACION) {
            mostrarPreview(orden);
            revisarAprobacion(orden);
            return;
        }

        String detalle = accionEstado(siguiente);
        if (siguiente == CompraOrdenEstado.ENVIADA) {
            String canal = JOptionPane.showInputDialog(this,
                    "Registrá por qué canal se hizo el pedido al proveedor. Podés dejarlo vacío.",
                    detalle, JOptionPane.QUESTION_MESSAGE);
            if (canal == null) return;
            if (canal.trim().length() > 255) {
                JOptionPane.showMessageDialog(this, "El canal admite hasta 255 caracteres.");
                return;
            }
            detalle = canal.isBlank() ? "Pedido marcado como enviado" : "Canal: " + canal.trim();
        } else if (JOptionPane.showConfirmDialog(this,
                "¿" + detalle + " la orden " + orden.getNumeroOrden() + "?",
                detalle, JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        aplicarTransicion(id, siguiente, detalle);
    }

    private void revisarAprobacion(CompraOrden orden) {
        var productos = java.util.Objects.requireNonNullElse(orden.getItems(), List.<CompraOrdenItem>of());
        BigDecimal total = BigDecimal.ZERO;
        for (CompraOrdenItem item : productos) {
            int cantidad = java.util.Objects.requireNonNullElse(item.getCantidad(), 0);
            total = total.add(java.util.Objects.requireNonNullElse(item.getSubtotal(),
                    java.util.Objects.requireNonNullElse(item.getCostoUnitario(), BigDecimal.ZERO)
                            .multiply(BigDecimal.valueOf(cantidad))));
        }

        String proveedor = orden.getProveedor() == null ? "Sin proveedor"
                : safe(orden.getProveedor().getRazonSocial(), "Sin proveedor");
        Object[] opciones = {"Aprobar orden", "Devolver a borrador", "Cancelar"};
        JPanel resumen = new JPanel(new MigLayout("insets 0, wrap 1, gapy 5"));
        resumen.add(new JLabel(proveedor + " — " + productos.size() + (productos.size() == 1 ? " producto" : " productos")));
        resumen.add(new JLabel("Total: " + moneda.format(total)));
        int opcion = JOptionPane.showOptionDialog(this, resumen, "Revisar " + orden.getNumeroOrden(),
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[2]);
        if (opcion == 0) {
            aplicarTransicion(orden.getIdCompraOrden(), CompraOrdenEstado.APROBADA, "Orden aprobada");
        } else if (opcion == 1) {
            aplicarTransicion(orden.getIdCompraOrden(), CompraOrdenEstado.BORRADOR, "Orden devuelta a borrador");
        }
    }

    private void cerrarOrdenParcial() {
        if (!permisoConfirmar) return;
        Integer id = getIdOrdenSeleccionadaEnLista();
        if (id == null) return;
        String motivo = JOptionPane.showInputDialog(this,
                "Quedarán unidades pendientes sin recepcionar. Indicá el motivo del cierre parcial.",
                "Cerrar orden parcialmente", JOptionPane.QUESTION_MESSAGE);
        if (motivo == null) return;
        if (motivo.isBlank() || motivo.trim().length() > 255) {
            JOptionPane.showMessageDialog(this, "Ingresá un motivo de hasta 255 caracteres.");
            return;
        }
        aplicarTransicion(id, CompraOrdenEstado.CERRADA_PARCIAL, motivo.trim());
    }

    private void aplicarTransicion(Integer id, CompraOrdenEstado destino, String detalle) {
        if (ordenCtrl.cambiarEstado(id, destino, detalle)) {
            boolean detalleAbierto = ordenEnEdicion != null
                    && id.equals(ordenEnEdicion.getIdCompraOrden()) && jpRegistrarPedidos.isShowing();
            cargarListaOrdenes();
            if (detalleAbierto) {
                CompraOrden actualizada = ordenCtrl.buscarPorId(id);
                if (actualizada != null) mostrarPreview(actualizada);
                else mostrarListado();
            }
        } else {
            JOptionPane.showMessageDialog(this, "No se pudo cambiar el estado. Actualizá el listado y revisá la orden.");
        }
    }

    private void guardarOrden(boolean confirmar) {
        if (!permisoGuardar || (confirmar && !permisoConfirmar)) return;
        if (!modoEdicion || ordenEnEdicion == null) {
            JOptionPane.showMessageDialog(this, "No hay una orden en edición.");
            return;
        }

        if (ordenEnEdicion.getIdCompraOrden() != null && isOrdenConfirmada()) {
            JOptionPane.showMessageDialog(this, "La orden está CONFIRMADA y no se puede modificar.\nSi necesitás corregir, anulá y creá una nueva.");
            return;
        }

        // Validaciones cabecera
        ProveedorItem provItem = (ProveedorItem) jcbProveedor.getSelectedItem();
        if (provItem == null || provItem.getIdProveedor() == null) {
            JOptionPane.showMessageDialog(this, "Seleccioná un proveedor.");
            return;
        }
        Date fecha = safeDate(jdcFechaPedido);
        if (fecha == null) {
            fecha = new Date();
            jdcFechaPedido.setDate(fecha);
        }

        String numero = txtNumeroOrden.getText() != null ? txtNumeroOrden.getText().trim() : "";
        if (numero.isBlank()) {
            numero = ordenCtrl.sugerirProximoNumero();
            txtNumeroOrden.setText(numero);
        }

        // Validar número único
        Integer idExcluida = ordenEnEdicion.getIdCompraOrden();
        if (ordenCtrl.existeNumeroOrden(numero, idExcluida)) {
            JOptionPane.showMessageDialog(this, "El número de orden ya existe.\nElegí otro o dejá vacío para autogenerar.");
            return;
        }

        // Ítems desde la tabla
        List<CompraOrdenItem> items = construirItemsDesdeTabla();
        if (items.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Agregá al menos 1 producto a la orden.");
            return;
        }

        // Cargar entidad
        Proveedor proveedor = proveedorCtrl.buscarProveedorPorId(provItem.getIdProveedor());
        if (proveedor == null) {
            JOptionPane.showMessageDialog(this, "Proveedor inválido.");
            return;
        }

        if (confirmar && JOptionPane.showConfirmDialog(this,
                "¿Guardar y enviar la orden a aprobación? Después del envío a aprobación no podrás editarla.",
                "Enviar a aprobación", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        ordenEnEdicion.setNumeroOrden(numero);
        ordenEnEdicion.setFechaPedido(fecha);
        CompraOrdenEstado estadoAnterior = ordenEnEdicion.getEstado();
        ordenEnEdicion.setEstado(confirmar ? CompraOrdenEstado.PEND_APROBACION : CompraOrdenEstado.BORRADOR);
        ordenEnEdicion.setProveedor(proveedor);
        ordenEnEdicion.setObservacion(observaciones.getText().trim());

        // Asociar items
        for (CompraOrdenItem it : items) {
            it.setOrden(ordenEnEdicion);
        }
        ordenEnEdicion.setItems(items);

        boolean ok;
        if (ordenEnEdicion.getIdCompraOrden() == null) {
            ok = ordenCtrl.crear(ordenEnEdicion);
        } else {
            ok = ordenCtrl.actualizar(ordenEnEdicion);
        }

        if (!ok) {
            ordenEnEdicion.setEstado(estadoAnterior);
            JOptionPane.showMessageDialog(this, "No se pudo guardar la orden.");
            return;
        }

        JOptionPane.showMessageDialog(this, confirmar ? "Orden guardada y pendiente de aprobación." : "Orden guardada como borrador.");
        cargarListaOrdenes();
        setModoEdicion(false);
        ordenEnEdicion = null;
        mostrarListado();
    }

    private void cancelarEdicion() {
        if (modoEdicion) {
            int ok = JOptionPane.showConfirmDialog(this, "¿Cancelar la edición?\nSe perderán cambios no guardados.", "Confirmar", JOptionPane.YES_NO_OPTION);
            if (ok != JOptionPane.YES_OPTION) return;
        }

        setModoEdicion(false);
        ordenEnEdicion = null;
        mostrarListado();
        limpiarFormularioEdicion();
    }

    private void agregarProductoALaOrden() {
        if (!modoEdicion || ordenEnEdicion == null) {
            JOptionPane.showMessageDialog(this, "Primero creá o editá una orden.");
            return;
        }
        if (isOrdenConfirmada()) {
            JOptionPane.showMessageDialog(this, "La orden está CONFIRMADA y no se puede modificar.");
            return;
        }

        if (productoElegidoId == null) {
            JOptionPane.showMessageDialog(this, "Seleccioná un producto.");
            return;
        }

        int cantidad;
        try {
            cantidad = Integer.parseInt(txtCantidadProducto.getText().trim());
            if (cantidad <= 0) throw new NumberFormatException();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Cantidad inválida.");
            return;
        }

        Producto producto = productoCtrl.buscarProductoPorId(productoElegidoId);
        if (producto == null || "Inactivo".equalsIgnoreCase(safe(producto.getEstado(), "").trim())) {
            JOptionPane.showMessageDialog(this, "Producto inválido o inactivo.");
            return;
        }

        BigDecimal costo = parseBigDecimalSafe(costoUnitario.getText());
        if (costo.signum() <= 0) {
            JOptionPane.showMessageDialog(this, "Ingresá un costo unitario mayor a cero.");
            costoUnitario.requestFocusInWindow();
            return;
        }

        agregarOAcumularItemEnTabla(producto, cantidad, costo);
        recalcularSubtotalesYTotal();
        txtCantidadProducto.setText("");
    }

    private void editarLineaSeleccionada() {
        int fila = tableOrdenPedido.getSelectedRow();
        if (fila < 0 || !modoEdicion || isOrdenConfirmada()) return;
        int cantidad = parseIntSafe(txtCantidadProducto.getText());
        BigDecimal costo = parseBigDecimalSafe(costoUnitario.getText());
        if (cantidad <= 0 || costo.signum() <= 0) {
            JOptionPane.showMessageDialog(this, "Ingresá una cantidad y un costo unitario mayores a cero.");
            return;
        }
        DefaultTableModel modelo = (DefaultTableModel) tableOrdenPedido.getModel();
        fila = tableOrdenPedido.convertRowIndexToModel(fila);
        modelo.setValueAt(cantidad, fila, 3);
        modelo.setValueAt(costo, fila, 4);
        recalcularSubtotalesYTotal();
    }

    private void quitarItemsSeleccionados() {
        if (!modoEdicion || ordenEnEdicion == null) {
            JOptionPane.showMessageDialog(this, "No hay una orden en edición.");
            return;
        }
        if (isOrdenConfirmada()) {
            JOptionPane.showMessageDialog(this, "La orden está CONFIRMADA y no se puede modificar.");
            return;
        }

        DefaultTableModel model = (DefaultTableModel) tableOrdenPedido.getModel();
        boolean quitado = false;
        int seleccion = tableOrdenPedido.getSelectedRow();
        if (seleccion >= 0) seleccion = tableOrdenPedido.convertRowIndexToModel(seleccion);
        for (int i = model.getRowCount() - 1; i >= 0; i--) {
            Boolean sel = (Boolean) model.getValueAt(i, 0);
            if (Boolean.TRUE.equals(sel)) {
                model.removeRow(i);
                quitado = true;
            }
        }
        if (!quitado && seleccion >= 0) model.removeRow(seleccion);
        recalcularSubtotalesYTotal();
    }

    // =======================
    // Helpers UI/Modelo
    // =======================

    private void cargarListaOrdenes() {
        String estado = (String) jcbFiltarEstadoOrden.getSelectedItem();
        String filtro = java.util.Arrays.stream(CompraOrdenEstado.values())
                .filter(it -> it.etiqueta().equals(estado)).findFirst().map(Enum::name).orElse(null);
        List<CompraOrden> ordenes = ordenCtrl.listarOrdenes(filtro);
        paginas.limpiarSeleccion();
        DefaultTableModel model = (DefaultTableModel) tableOrdenesDeCompras.getModel();
        model.setRowCount(0);

        for (CompraOrden orden : ordenes) {
            Proveedor proveedor = orden.getProveedor();
            int unidades = 0;
            int productos = 0;
            BigDecimal total = BigDecimal.ZERO;
            if (orden.getItems() != null) {
                for (CompraOrdenItem item : orden.getItems()) {
                    productos++;
                    int cantidad = java.util.Objects.requireNonNullElse(item.getCantidad(), 0);
                    unidades += cantidad;
                    total = total.add(java.util.Objects.requireNonNullElse(item.getSubtotal(),
                            java.util.Objects.requireNonNullElse(item.getCostoUnitario(), BigDecimal.ZERO)
                                    .multiply(BigDecimal.valueOf(cantidad))));
                }
            }
            model.addRow(new Object[]{false, orden.getIdCompraOrden(),
                proveedor == null ? "—" : proveedor.getRazonSocial(), productos, unidades,
                textoEstado(orden.getEstado()), orden.getFechaPedido() == null ? "" : fmtFecha.format(orden.getFechaPedido()),
                orden.getNumeroOrden(), moneda.format(total), proveedor == null ? "" : proveedor.getCuit(), orden.getEstado()});
        }
        paginas.actualizar();
        onOrdenListaSeleccionada();
    }

    private String textoEstado(CompraOrdenEstado estado) {
        if (estado == null) return "—";
        return estado.etiqueta();
    }

    private void mostrarEditor(String titulo) {
        flujoDetalle.setVisible(false);
        lbInternaciones.setText(titulo);
        filaBusqueda.setVisible(false);
        filaAcciones.setVisible(false);
        tarjetasOrden.show(vistasOrden, "editor");
    }

    private void mostrarListado() {
        flujoDetalle.setVisible(false);
        lbInternaciones.setText("Gestión de órdenes de compra");
        filaBusqueda.setVisible(true);
        filaAcciones.setVisible(true);
        tarjetasOrden.show(vistasOrden, "listado");
    }

    private void imprimirOrdenes() {
        JComboBox<String> alcance = new JComboBox<>(new String[]{"Resultados de la búsqueda y filtro actual", "Todas las órdenes"});
        var configuracion = ReporteSelectorUtil.configurar(this, "Configurar informe de órdenes de compra", "Alcance:", alcance, true);
        if (configuracion == null) return;
        boolean todas = configuracion.indiceAlcance() == 1;
        List<String[]> filas = new ArrayList<>();
        var datos = tableOrdenesDeCompras.getModel();
        String consulta = txtBusquedaOrdenCompra.getText();
        int[] columnas = {7, 2, 9, 3, 4, 8, 5, 6};
        if (todas) {
            for (CompraOrden orden : ordenCtrl.listarOrdenes(null)) {
                int productos = 0, unidades = 0;
                BigDecimal total = BigDecimal.ZERO;
                if (orden.getItems() != null) for (CompraOrdenItem item : orden.getItems()) {
                    productos++;
                    int cantidad = java.util.Objects.requireNonNullElse(item.getCantidad(), 0);
                    unidades += cantidad;
                    total = total.add(java.util.Objects.requireNonNullElse(item.getSubtotal(),
                            java.util.Objects.requireNonNullElse(item.getCostoUnitario(), BigDecimal.ZERO).multiply(BigDecimal.valueOf(cantidad))));
                }
                Proveedor p = orden.getProveedor();
                filas.add(new String[]{safe(orden.getNumeroOrden(), ""), p == null ? "" : safe(p.getRazonSocial(), ""),
                    p == null ? "" : safe(p.getCuit(), ""), String.valueOf(productos), String.valueOf(unidades), moneda.format(total),
                    textoEstado(orden.getEstado()), orden.getFechaPedido() == null ? "" : fmtFecha.format(orden.getFechaPedido())});
            }
        } else for (int fila = 0; fila < datos.getRowCount(); fila++) {
            final int indice = fila;
            if (!consulta.isBlank() && !java.util.stream.IntStream.of(7, 2, 9).anyMatch(columna ->
                    veterinaria.util.ManejoTablas.coincideBusqueda(datos.getValueAt(indice, columna), consulta, true))) continue;
            String[] valores = new String[columnas.length];
            for (int i = 0; i < columnas.length; i++) valores[i] = safe(datos.getValueAt(fila, columnas[i]), "");
            filas.add(valores);
        }
        if (filas.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay órdenes para imprimir.");
            return;
        }
        ReporteRequest req = new ReporteRequest()
                .put("filas", filas)
                .put("estadoFiltro", todas ? "Todos" : safe(jcbFiltarEstadoOrden.getSelectedItem(), "Todos"))
                .put("busqueda", todas ? "" : consulta)
                .put("emisor", Application.getNombreApellidoUsuarioLogeado())
                .put("FORMATO_REPORTE", configuracion.formato());
        ReporteEjecutor.ejecutarConAviso(this, ReporteTipo.COMPRA_ORDEN_LISTADO, req);
    }

    private void abrirHistorial(CompraOrden orden) {
        if (orden == null || orden.getIdCompraOrden() == null) return;
        List<veterinaria.entidad.Auditoria> cambios;
        try {
            cambios = ordenCtrl.historial(orden.getIdCompraOrden());
        } catch (RuntimeException ex) {
            veterinaria.util.AppLog.error(FormOrdenesCompra.class, "No se pudo cargar el historial", ex);
            JOptionPane.showMessageDialog(this, "No se pudo consultar el historial de la orden.");
            return;
        }

        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(this), "Historial de la orden",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel contenido = new JPanel(new MigLayout("insets 14 16, fillx, wrap 1, gapy 8", "[0:pref,grow,fill]"));
        JLabel titulo = new JLabel("Orden " + orden.getNumeroOrden());
        EstiloHibrido.tituloPrincipal(titulo);
        contenido.add(titulo);
        if (orden.getFechaPedido() != null) contenido.add(new JLabel(fmtFecha.format(orden.getFechaPedido())));
        JPanel tarjeta = new JPanel(new MigLayout("insets 12, fillx, wrap 1, gapy 8", "[0:pref,grow,fill]"));
        tarjeta.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel seccion = new JLabel("Cambios de estado");
        EstiloHibrido.titulos(seccion);
        tarjeta.add(seccion);

        if (cambios.isEmpty()) {
            tarjeta.add(new JLabel("Esta orden todavía no tiene cambios de estado registrados."));
        } else {
            var formato = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
            for (var cambio : cambios) {
                String fecha = cambio.getFechaHora() == null ? "—" : cambio.getFechaHora().format(formato);
                String estado = textoEstado(CompraOrdenEstado.valueOf(cambio.getDatosDespues()));
                var usuario = cambio.getUsuario();
                String operador = usuario == null ? "Sin usuario registrado" : usuario.getNombreUsuario();
                JTextArea evento = FormProducto.textoFichaProducto(fecha + " — " + estado + " — " + operador);
                evento.setForeground(colorEstado(estado, false));
                tarjeta.add(evento, "growx, wmin 0");
                if (cambio.getDescripcion() != null && !cambio.getDescripcion().isBlank()) {
                    tarjeta.add(FormProducto.textoFichaProducto(cambio.getDescripcion()), "growx, gapbottom 4");
                }
            }
        }
        contenido.add(tarjeta, "growx");

        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.add(contenido, BorderLayout.NORTH);
        JScrollPane ventana = new JScrollPane(cuerpo);
        ventana.setBorder(BorderFactory.createEmptyBorder());
        ventana.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        JButton cerrar = new JButton("Cerrar");
        EstiloHibrido.botonesPrimarios(cerrar);
        EstiloHibrido.alturaAcciones(cerrar);
        cerrar.addActionListener(e -> dialogo.dispose());
        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(cerrar);
        JTabbedPane pestanas = new JTabbedPane();
        pestanas.addTab("Cambios de estado", ventana);
        pestanas.addTab("Mercadería recibida", panelRecepcionesHistorial(orden));
        dialogo.add(pestanas, BorderLayout.CENTER);
        dialogo.add(acciones, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(cerrar);
        var area = EstiloHibrido.areaUtilDialogo(dialogo);
        dialogo.pack();
        dialogo.setSize(Math.min(area.width - 32, com.formdev.flatlaf.util.UIScale.scale(920)),
                Math.min(area.height - 40, Math.max(430, dialogo.getHeight())));
        EstiloHibrido.centrarDialogo(dialogo);
        dialogo.setVisible(true);
    }

    private JPanel panelRecepcionesHistorial(CompraOrden orden) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        var controlador = new veterinaria.controlador.CompraRecepcionControlador();
        List<veterinaria.entidad.CompraRecepcion> recepciones;
        try {
            recepciones = controlador.buscarPorOrden(orden.getIdCompraOrden());
        } catch (RuntimeException ex) {
            veterinaria.util.AppLog.error(FormOrdenesCompra.class, "No se pudieron consultar las recepciones", ex);
            panel.add(new JLabel("No se pudo consultar la mercadería recibida."), BorderLayout.NORTH);
            return panel;
        }
        if (recepciones.isEmpty()) {
            panel.add(new JLabel("Esta orden todavía no registra recepciones."), BorderLayout.NORTH);
            return panel;
        }
        DefaultTableModel modelo = new DefaultTableModel(new String[]{"Fecha de recepción", "Remito", "Producto", "Cantidad", "Estado"}, 0) {
            @Override public boolean isCellEditable(int fila, int columna) { return false; }
        };
        SimpleDateFormat fechaHora = new SimpleDateFormat("dd/MM/yyyy HH:mm");
        int unidades = 0;
        for (var recepcion : recepciones) {
            boolean anulada = recepcion.getEstado() == veterinaria.entidad.CompraRecepcionEstado.ANULADA;
            for (var item : recepcion.getItems()) {
                int cantidad = java.util.Objects.requireNonNullElse(item.getCantidadRecibida(), 0);
                if (!anulada) unidades += cantidad;
                modelo.addRow(new Object[]{recepcion.getFecha() == null ? "" : fechaHora.format(recepcion.getFecha()),
                        safe(recepcion.getNumeroRemito(), ""), item.getProducto() == null ? "" : safe(item.getProducto().getNombre(), ""),
                        cantidad, anulada ? "Anulada" : "Confirmada"});
            }
        }
        panel.add(new JLabel("Unidades recibidas vigentes: " + unidades + "  |  Las recepciones anuladas no suman al total."), BorderLayout.NORTH);
        JTable tabla = new JTable(modelo);
        EstiloHibrido.tablaClientes(tabla, -1);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        int[] anchos = {155, 120, 290, 85, 110};
        for (int i = 0; i < anchos.length; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
            tabla.getColumnModel().getColumn(i).setCellRenderer(new TableGradientCell(-1));
        }
        var altura = EstiloHibrido.envolverColumna(tabla, 2);
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        panel.add(EstiloHibrido.tablaRedondeada(scroll), BorderLayout.CENTER);
        var pag = new PaginacionTablas(tabla, new JTextField(), 8, 0, 1, 2);
        pag.preservarRenderizadoresPersonalizados();
        pag.activarFilasMultilinea(altura);
        panel.add(pag.getControles(), BorderLayout.SOUTH);
        return panel;
    }

    private void imprimirDetalleOrden() {
        if (ordenEnEdicion == null || ordenEnEdicion.getIdCompraOrden() == null || modoEdicion) return;
        var formato = ReporteSelectorUtil.solicitarFormatoCombo(this, "Configurar informe de orden de compra");
        if (formato == null) return;
        List<String[]> filas = new ArrayList<>();
        var datos = tableOrdenPedido.getModel();
        BigDecimal total = BigDecimal.ZERO;
        for (int fila = 0; fila < datos.getRowCount(); fila++) {
            BigDecimal subtotal = parseBigDecimalSafe(datos.getValueAt(fila, 5));
            total = total.add(subtotal);
            filas.add(new String[]{safe(datos.getValueAt(fila, 1), ""),
                safe(datos.getValueAt(fila, 2), ""), safe(datos.getValueAt(fila, 3), ""),
                moneda.format(parseBigDecimalSafe(datos.getValueAt(fila, 4))), moneda.format(subtotal)});
        }
        Proveedor proveedor = ordenEnEdicion.getProveedor();
        ReporteRequest req = new ReporteRequest()
                .put("numero", safe(ordenEnEdicion.getNumeroOrden(), ""))
                .put("estado", textoEstado(ordenEnEdicion.getEstado()))
                .put("fecha", ordenEnEdicion.getFechaPedido() == null ? "" : fmtFecha.format(ordenEnEdicion.getFechaPedido()))
                .put("proveedor", proveedor == null ? "" : safe(proveedor.getRazonSocial(), ""))
                .put("cuit", proveedor == null ? "" : safe(proveedor.getCuit(), ""))
                .put("observaciones", safe(ordenEnEdicion.getObservacion(), ""))
                .put("filas", filas)
                .put("total", moneda.format(total))
                .put("emisor", Application.getNombreApellidoUsuarioLogeado())
                .put("FORMATO_REPORTE", formato);
        ReporteEjecutor.ejecutarConAviso(this, ReporteTipo.COMPRA_ORDEN, req);
    }

    private boolean puedeCrearProveedor() {
        var sesion = Application.getSesionUsuario();
        return sesion != null && sesion.getUsuario() != null
                && sesion.puede("FormProveedores")
                && sesion.puede("FormProveedores.NUEVO")
                && sesion.puede("FormProveedores.GUARDAR");
    }

    private void abrirAltaProveedor() {
        if (!modoEdicion || isOrdenConfirmada() || !puedeCrearProveedor()) return;
        // Conservar esta misma instancia: fecha, observaciones, líneas y selección.
        String estadoAnterior = Application.consultarEstadoUsuario();
        FormProveedores alta = new FormProveedores();
        if (!alta.iniciarAltaDesdeOrden(creado -> {
            Application.actualizarEstadoUsuario(estadoAnterior);
            if (creado != null && creado.getIdProveedor() != null) {
                cambiarProveedorOrden(creado.getIdProveedor());
            }
            Application.mostrarFormularioEnMenu(this, 7, 2);
            SwingUtilities.invokeLater(buscarProveedorOrden::requestFocusInWindow);
        })) return;
        Application.mostrarFormularioEnMenu(alta, 7, 1);
    }

    private void abrirSelectorProveedor() {
        var selector = veterinaria.vista.componentes.SelectorTitularInforme.proveedoresParaCompra();
        selector.addPropertyChangeListener("titular", evento -> {
            if (evento.getNewValue() instanceof Integer id) {
                cambiarProveedorOrden(id);
            }
        });
        selector.abrirDesde(this);
    }

    private void abrirSelectorProducto() {
        if (!modoEdicion || isOrdenConfirmada() || !buscarProductoOrden.isEnabled()) return;
        try {
            // A diferencia de ventas, compras debe ofrecer también productos con stock cero.
            ProveedorItem proveedor = (ProveedorItem) jcbProveedor.getSelectedItem();
            if (proveedor == null || proveedor.getIdProveedor() == null) return;
            List<Producto> productos = productoCtrl.buscarActivosPorProveedor(proveedor.getIdProveedor());
            veterinaria.vista.componentes.SelectorProductoCompra.abrir(this, productos, proveedor.toString(), seleccionado -> {
                mostrarProductoElegido(seleccionado);
                txtCantidadProducto.setText("");
                costoUnitario.setText(seleccionado.getPrecioCosto() == null ? "" : moneda.format(seleccionado.getPrecioCosto()));
                SwingUtilities.invokeLater(txtCantidadProducto::requestFocusInWindow);
            });
        } catch (RuntimeException ex) {
            veterinaria.util.AppLog.error(FormOrdenesCompra.class, "No se pudo cargar el catálogo de compra", ex);
            JOptionPane.showMessageDialog(this, "No se pudo cargar el catálogo de productos.",
                    "Buscar producto", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void mostrarProductoElegido(Producto producto) {
        productoElegidoId = producto == null ? null : producto.getIdProducto();
        String texto = producto == null ? "" : safe(producto.getCodigo(), "") + " - " + safe(producto.getNombre(), "");
        productoElegido.setText(texto);
        productoElegido.setToolTipText(texto.isBlank() ? null : texto);
        unidadProducto.setText(producto == null ? "" : safe(producto.getUmedida(), ""));
    }

    private void cargarOrdenEnFormulario(CompraOrden o) {
        limpiarFormularioEdicion();

        txtNumeroOrden.setText(o.getNumeroOrden());
        observaciones.setText(o.getObservacion());
        actualizarEstadoEditor(textoEstado(o.getEstado()));
        txtNumeroOrden.setEditable(false); // recomendación: número fijo al editar
        jdcFechaPedido.setDate(o.getFechaPedido());
        // proveedor
        if (o.getProveedor() != null) {
            seleccionarProveedorEnCombo(o.getProveedor().getIdProveedor());
        }

        // items
        DefaultTableModel model = (DefaultTableModel) tableOrdenPedido.getModel();
        model.setRowCount(0);
        if (o.getItems() != null) {
            for (CompraOrdenItem it : o.getItems()) {
                Producto p = it.getProducto();
                model.addRow(new Object[]{
                    false,
                    p != null ? p.getCodigo() : "",
                    p != null ? p.getNombre() : "",
                    it.getCantidad(),
                    it.getCostoUnitario() != null ? it.getCostoUnitario() : BigDecimal.ZERO,
                    it.getSubtotal() != null ? it.getSubtotal() : BigDecimal.ZERO
                });
            }
        }
        recalcularSubtotalesYTotal();
    }

    private void limpiarFormularioEdicion() {
        boolean ordenGuardada = ordenEnEdicion != null && ordenEnEdicion.getIdCompraOrden() != null;
        txtNumeroOrden.setText(ordenGuardada ? ordenEnEdicion.getNumeroOrden() : "");
        observaciones.setText("");
        costoUnitario.setText("");
        actualizarEstadoEditor(ESTADO_BORRADOR);
        txtNumeroOrden.setEditable(ordenEnEdicion == null || ordenEnEdicion.getIdCompraOrden() == null);
        jdcFechaPedido.setDate(new Date());
        jcbProveedor.setSelectedIndex(0);
        txtCantidadProducto.setText("");
        actualizarProveedorYProductos();
        mostrarProductoElegido(null);
        DefaultTableModel model = (DefaultTableModel) tableOrdenPedido.getModel();
        model.setRowCount(0);
        recalcularSubtotalesYTotal();
    }

    private void setModoEdicion(boolean enabled) {
        this.modoEdicion = enabled;

        // Header
        btnNuevaOrdenCompra.setEnabled(permisoNueva);

        // Panel edición
        btnGuardarOrden.setEnabled(enabled && permisoGuardar);
        guardarYConfirmar.setEnabled(enabled && permisoGuardar && permisoConfirmar);
        btnCancelarOrden.setText("Cancelar");
        btnCancelarOrden.setEnabled(enabled);
        observaciones.setEditable(enabled);
        observaciones.setEnabled(enabled);
        observaciones.setFocusable(enabled);
        buscarProveedorOrden.setEnabled(enabled);
        altaProveedorOrden.setEnabled(enabled && puedeCrearProveedor());
        buscarProductoOrden.setEnabled(enabled);
        boolean guardada = ordenEnEdicion != null && ordenEnEdicion.getIdCompraOrden() != null;
        imprimirOrden.setEnabled(!enabled && guardada);
        btnHistorial.setEnabled(guardada);
        boolean soloLectura = !enabled && guardada;
        btnHistorial.setVisible(!soloLectura || !isOrdenConfirmada());
        btnLimpiarOrden.setVisible(!soloLectura);
        btnGuardarOrden.setVisible(!soloLectura);
        guardarYConfirmar.setVisible(!soloLectura);
        // Mantener el mismo formulario en consulta y edición: controles visibles, pero bloqueados.
        buscarProveedorOrden.setVisible(true);
        altaProveedorOrden.setVisible(puedeCrearProveedor());
        for (JComponent control : controlesEdicionLinea) control.setVisible(true);
        if (tableOrdenPedido.isEditing()) tableOrdenPedido.getCellEditor().cancelCellEditing();
        tableOrdenPedido.setEnabled(!soloLectura);
        tableOrdenPedido.setFocusable(!soloLectura);
        if (soloLectura) veterinaria.util.GestorTablas.limpiarSeleccion(tableOrdenPedido);
        ajustarPresentacionConsulta(soloLectura);
        costoUnitario.setEnabled(enabled);
        btnLimpiarOrden.setEnabled(enabled);
        btnAgregarProducto.setEnabled(enabled);
        btnQuitarProducto.setEnabled(enabled);
        editarLinea.setEnabled(enabled && tableOrdenPedido.getSelectedRow() >= 0);
        txtNumeroOrden.setEnabled(enabled);
        jdcFechaPedido.setEnabled(enabled);
        jcbProveedor.setEnabled(enabled);
        proveedorElegido.setEnabled(enabled);
        unidadProducto.setEnabled(enabled);
        txtNumeroOrden.setFocusable(enabled && txtNumeroOrden.isEditable());
        jdcFechaPedido.getDateEditor().getUiComponent().setFocusable(enabled);
        actualizarDisponibilidadProductos();
    }

    /** La consulta mantiene la estructura del editor, con tarjeta compacta y total debajo del resumen. */
    private void ajustarPresentacionConsulta(boolean consulta) {
        if (espacioProductosEditor == null || pieProductosEditor == null) return;
        espacioProductosEditor.remove(tarjetaProductosEditor);
        espacioProductosEditor.add(tarjetaProductosEditor, consulta ? BorderLayout.NORTH : BorderLayout.CENTER);
        pieProductosEditor.removeAll();
        if (consulta) {
            pieProductosEditor.add(resumenEditor, "cell 0 0");
            pieProductosEditor.add(totalEditor, "cell 0 1");
            pieProductosEditor.add(paginasItems.getControles(), "cell 1 0 1 2, align center");
        } else {
            pieProductosEditor.add(resumenEditor);
            pieProductosEditor.add(paginasItems.getControles(), "align center");
            pieProductosEditor.add(totalEditor, "align right");
        }
        espacioProductosEditor.revalidate();
        espacioProductosEditor.repaint();
    }

    private void aplicarBloqueoPorEstado() {
        if (!modoEdicion) return;

        boolean bloqueada = isOrdenConfirmada();

        // Si está confirmada/cerrada/anulada: bloquear edición completa
        txtNumeroOrden.setEnabled(!bloqueada);
        jdcFechaPedido.setEnabled(!bloqueada);
        jcbProveedor.setEnabled(!bloqueada);
        altaProveedorOrden.setEnabled(!bloqueada && puedeCrearProveedor());
        btnAgregarProducto.setEnabled(!bloqueada);
        btnQuitarProducto.setEnabled(!bloqueada);
        observaciones.setEnabled(!bloqueada);
        observaciones.setEditable(!bloqueada);
        observaciones.setFocusable(!bloqueada);
        proveedorElegido.setEnabled(!bloqueada);
        unidadProducto.setEnabled(!bloqueada);
        txtNumeroOrden.setFocusable(!bloqueada && txtNumeroOrden.isEditable());
        jdcFechaPedido.getDateEditor().getUiComponent().setFocusable(!bloqueada);
        buscarProveedorOrden.setEnabled(!bloqueada);
        actualizarDisponibilidadProductos();

        // Guardar habilitado solo si está en BORRADOR (o si es una nueva sin ID aún)
        boolean nuevaSinId = (ordenEnEdicion != null && ordenEnEdicion.getIdCompraOrden() == null);
        btnGuardarOrden.setEnabled(permisoGuardar && (!bloqueada || nuevaSinId));
        guardarYConfirmar.setEnabled(btnGuardarOrden.isEnabled() && permisoConfirmar);
    }

    private boolean isOrdenConfirmada() {
        if (ordenEnEdicion == null || ordenEnEdicion.getEstado() == null) return false;
        CompraOrdenEstado e = ordenEnEdicion.getEstado();
        return e != CompraOrdenEstado.BORRADOR;
    }

    private Integer getIdOrdenSeleccionadaEnLista() {
        int vista = new veterinaria.util.ManejoTablas().comprobarElementoSeleccionado(tableOrdenesDeCompras);
        if (vista < 0) return null;
        int fila = tableOrdenesDeCompras.convertRowIndexToModel(vista);
        return (Integer) tableOrdenesDeCompras.getModel().getValueAt(fila, 1);
    }

    private void cambiarProveedorOrden(Integer id) {
        ProveedorItem anterior = (ProveedorItem) jcbProveedor.getSelectedItem();
        if (anterior != null && java.util.Objects.equals(anterior.getIdProveedor(), id)) return;
        if (tableOrdenPedido.getModel().getRowCount() > 0) {
            int respuesta = JOptionPane.showConfirmDialog(this,
                    "La orden ya contiene productos. ¿Cambiar el proveedor y quitar las líneas cargadas?",
                    "Cambiar proveedor", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (respuesta != JOptionPane.YES_OPTION) return;
            ((DefaultTableModel) tableOrdenPedido.getModel()).setRowCount(0);
            recalcularSubtotalesYTotal();
        }
        seleccionarProveedorEnCombo(id);
    }

    private void seleccionarProveedorEnCombo(Integer idProveedor) {
        if (idProveedor == null) {
            jcbProveedor.setSelectedIndex(0);
            return;
        }
        for (int i = 1; i < jcbProveedor.getItemCount(); i++) {
            ProveedorItem item = jcbProveedor.getItemAt(i);
            if (idProveedor.equals(item.getIdProveedor())) {
                jcbProveedor.setSelectedIndex(i);
                return;
            }
        }
        Proveedor p = proveedorCtrl.buscarProveedorPorId(idProveedor);
        if (p == null) return;
        ProveedorItem item = new ProveedorItem(idProveedor, safe(p.getRazonSocial(), "Proveedor " + idProveedor));
        jcbProveedor.addItem(item);
        jcbProveedor.setSelectedItem(item);
    }

    private void actualizarProveedorYProductos() {
        ProveedorItem item = (ProveedorItem) jcbProveedor.getSelectedItem();
        Integer id = item == null ? null : item.getIdProveedor();
        proveedorElegido.setText(id == null ? "" : item.toString());
        proveedorElegido.setToolTipText(id == null ? null : item.toString());

        mostrarProductoElegido(null);
        costoUnitario.setText("");
        actualizarDisponibilidadProductos();
    }

    private void actualizarDisponibilidadProductos() {
        ProveedorItem item = (ProveedorItem) jcbProveedor.getSelectedItem();
        boolean disponible = modoEdicion && !isOrdenConfirmada()
                && item != null && item.getIdProveedor() != null;
        productoElegido.setEnabled(disponible);
        unidadProducto.setEnabled(disponible);
        buscarProductoOrden.setEnabled(disponible);
        txtCantidadProducto.setEnabled(disponible);
        costoUnitario.setEnabled(disponible);
        btnAgregarProducto.setEnabled(disponible);
    }

    private void agregarOAcumularItemEnTabla(Producto producto, int cantidad, BigDecimal costo) {
        DefaultTableModel model = (DefaultTableModel) tableOrdenPedido.getModel();

        // Buscar si ya existe por código
        for (int i = 0; i < model.getRowCount(); i++) {
            Object cod = model.getValueAt(i, 1);
            if (cod != null && cod.toString().equalsIgnoreCase(safe(producto.getCodigo(), ""))) {
                int cantActual = parseIntSafe(model.getValueAt(i, 3));
                int nueva = cantActual + cantidad;
                model.setValueAt(nueva, i, 3);
                model.setValueAt(costo, i, 4); // si cambió costo, lo actualizamos
                BigDecimal subtotal = costo.multiply(BigDecimal.valueOf(nueva));
                model.setValueAt(subtotal, i, 5);
                return;
            }
        }

        BigDecimal subtotal = costo.multiply(BigDecimal.valueOf(cantidad));
        model.addRow(new Object[]{
            false,
            producto.getCodigo(),
            producto.getNombre(),
            cantidad,
            costo,
            subtotal
        });
    }

    private void recalcularSubtotalesYTotal() {
        DefaultTableModel model = (DefaultTableModel) tableOrdenPedido.getModel();
        BigDecimal total = BigDecimal.ZERO;
        int unidades = 0;
        for (int i = 0; i < model.getRowCount(); i++) {
            int cant = parseIntSafe(model.getValueAt(i, 3));
            BigDecimal costo = parseBigDecimalSafe(model.getValueAt(i, 4));
            unidades += cant;
            BigDecimal sub = costo.multiply(BigDecimal.valueOf(cant));
            model.setValueAt(sub, i, 5);
            total = total.add(sub);
        }
        resumenEditor.setText(model.getRowCount() + " productos — " + unidades + " unidades");
        totalEditor.setText("Total: " + moneda.format(total));
    }

    private List<CompraOrdenItem> construirItemsDesdeTabla() {
        DefaultTableModel model = (DefaultTableModel) tableOrdenPedido.getModel();
        Map<String, CompraOrdenItem> porCodigo = new LinkedHashMap<>();

        for (int i = 0; i < model.getRowCount(); i++) {
            String codigo = safe(model.getValueAt(i, 1), "").trim();
            if (codigo.isBlank()) continue;
            String desc = safe(model.getValueAt(i, 2), "");
            int cant = parseIntSafe(model.getValueAt(i, 3));
            BigDecimal costo = parseBigDecimalSafe(model.getValueAt(i, 4));

            if (cant <= 0 || costo.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            Producto producto = buscarProductoPorCodigo(codigo);
            if (producto == null) {
                // fallback: buscar por nombre
                producto = buscarProductoPorNombre(desc);
            }
            if (producto == null) {
                // Si no existe, se descarta para evitar FK inválida
                continue;
            }

            CompraOrdenItem it = new CompraOrdenItem();
            it.setProducto(producto);
            it.setCantidad(cant);
            it.setCostoUnitario(costo);
            it.setSubtotal(costo.multiply(BigDecimal.valueOf(cant)));

            porCodigo.put(codigo, it);
        }

        return new ArrayList<>(porCodigo.values());
    }

    private Producto buscarProductoPorCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) return null;
        for (Producto p : productoCtrl.buscarTodosLosProductos()) {
            if (p.getCodigo() != null && p.getCodigo().equalsIgnoreCase(codigo.trim())) {
                return p;
            }
        }
        return null;
    }

    private Producto buscarProductoPorNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) return null;
        for (Producto p : productoCtrl.buscarTodosLosProductos()) {
            if (p.getNombre() != null && p.getNombre().equalsIgnoreCase(nombre.trim())) {
                return p;
            }
        }
        return null;
    }

    private static Date safeDate(JDateChooser dc) {
        try {
            return dc.getDate();
        } catch (Exception e) {
            return null;
        }
    }

    private static String safe(Object v, String def) {
        if (v == null) return def;
        String s = v.toString();
        return s != null ? s : def;
    }

    private static int parseIntSafe(Object v) {
        if (v == null) return 0;
        try {
            if (v instanceof Integer) return (Integer) v;
            return Integer.parseInt(v.toString().trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static BigDecimal parseBigDecimalSafe(Object v) {
        if (v == null) return BigDecimal.ZERO;
        try {
            if (v instanceof BigDecimal) return (BigDecimal) v;
            String texto = v.toString().replace("$", "").replaceAll("[\\s\\u00A0\\u202F]", "");
            if (texto.contains(",")) texto = texto.replace(".", "").replace(",", ".");
            return new BigDecimal(texto);
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    // =======================
    // NetBeans UI (generated)
    // =======================

    private void configurarPresentacion() {
        lbInternaciones.setText("Gestión de órdenes de compra");
        EstiloHibrido.tituloPrincipal(lbInternaciones);
        txtBusquedaOrdenCompra.putClientProperty("JTextField.placeholderText", "Número de orden, proveedor o CUIT");
        btnNuevaOrdenCompra.setText("Nueva OC");
        btnEliminarOrdenPedido.setText("Anular");
        btnGuardarOrden.setText("Guardar");
        btnLimpiarOrden.setText("Limpiar campos");
        btnAgregarProducto.setText("Agregar");
        btnQuitarProducto.setText("Quitar");
        EstiloHibrido.botonesPrimarios(btnNuevaOrdenCompra, guardarYConfirmar);
        EstiloHibrido.estilizarAccionOperacion(btnGuardarOrden, "guardar_disquete.svg");
        EstiloHibrido.botonesSecundarios(btnAgregarProducto, btnCancelarOrden, btnQuitarProducto, editarLinea);
        EstiloHibrido.estilizarAccionOperacion(verOrden, "ver_recibo.svg");
        EstiloHibrido.estilizarAccionOperacion(btnEditarOrdenPedido, "editar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(btnConfirmarOrden, "guardar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(imprimirListado, "imprimir_recibo.svg");
        EstiloHibrido.botonesPeligro(btnEliminarOrdenPedido);
        EstiloHibrido.iconosBoton("desactivar_usuario.svg", btnEliminarOrdenPedido);
        EstiloHibrido.botonesSutiles(limpiarBusqueda, btnLimpiarOrden);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiarBusqueda, btnLimpiarOrden);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", btnNuevaOrdenCompra, btnAgregarProducto);
        EstiloHibrido.iconosBoton("editar_usuario.svg", editarLinea);
        EstiloHibrido.iconosBoton("enviar.svg", guardarYConfirmar);
        EstiloHibrido.estilizarAccionOperacion(btnAgregarProducto, "nuevo_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(btnQuitarProducto, "desactivar_usuario.svg");
        EstiloHibrido.alturaAcciones(btnNuevaOrdenCompra, btnGuardarOrden, btnConfirmarOrden, limpiarBusqueda,
                verOrden, imprimirListado, btnEditarOrdenPedido, btnEliminarOrdenPedido, btnAgregarProducto,
                btnCancelarOrden, btnQuitarProducto, editarLinea, btnLimpiarOrden,
                buscarProveedorOrden, altaProveedorOrden, buscarProductoOrden, imprimirOrden, guardarYConfirmar);
        EstiloHibrido.botonesPrimarios(altaProveedorOrden, buscarProveedorOrden, buscarProductoOrden);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", altaProveedorOrden);
        EstiloHibrido.iconosBoton("buscar_primario.svg", buscarProveedorOrden, buscarProductoOrden);
        EstiloHibrido.estilizarAccionOperacion(imprimirOrden, "imprimir_recibo.svg");
        EstiloHibrido.estilizarAccionOperacion(btnHistorial, "movimientos_stock.svg");
        EstiloHibrido.estilizarAccionOperacion(historialListado, "movimientos_stock.svg");
        EstiloHibrido.estilizarAccionOperacion(cerrarParcial, "guardar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(flujoDetalle, "guardar_usuario.svg");
        EstiloHibrido.alturaAcciones(flujoDetalle);
        EstiloHibrido.alturaAcciones(btnHistorial, historialListado, cerrarParcial);
        dimensionarAccionesOC(btnNuevaOrdenCompra, verOrden, historialListado, btnEditarOrdenPedido,
                btnEliminarOrdenPedido, btnConfirmarOrden, cerrarParcial, imprimirListado, limpiarBusqueda,
                btnAgregarProducto, editarLinea, btnQuitarProducto, buscarProveedorOrden, altaProveedorOrden, buscarProductoOrden);
        configurarListadoOrdenes();
        configurarEditorOrden();

        removeAll();
        setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        setLayout(new BorderLayout(0, 8));
        add(jpHeader, BorderLayout.NORTH);
        vistasOrden.add(jpListaProcedimientos3, "listado");
        vistasOrden.add(jpRegistrarPedidos, "editor");
        add(vistasOrden, BorderLayout.CENTER);
    }

    private void configurarListadoOrdenes() {
        jpHeader.removeAll();
        jpHeader.setLayout(new MigLayout("insets 0, fillx, wrap 1, gapy 7, hidemode 3", "[grow,fill]"));
        JPanel encabezado = new JPanel(new BorderLayout(8, 0));
        encabezado.setOpaque(false);
        encabezado.add(lbInternaciones, BorderLayout.CENTER);
        encabezado.add(flujoDetalle, BorderLayout.EAST);
        flujoDetalle.setVisible(false);
        jpHeader.add(encabezado);
        filaBusqueda = new JPanel(new MigLayout("insets 0 0 0 8, fillx", "[][0:pref,grow,fill][]"));
        filaBusqueda.add(new JLabel("Buscar orden:"));
        filaBusqueda.add(txtBusquedaOrdenCompra, "h 34!");
        filaBusqueda.add(btnNuevaOrdenCompra);
        jpHeader.add(filaBusqueda);

        filaAcciones = new JPanel(new BorderLayout(6, 0));
        JPanel filtros = new JPanel(new MigLayout("insets 0, gapx 0, novisualpadding", "[]8[140:175:190,fill]16[pref!]"));
        filtros.add(lbFiltarEstadoOrden);
        filtros.add(jcbFiltarEstadoOrden, "h 34!");
        filtros.add(limpiarBusqueda, "h 34!");
        filaAcciones.add(filtros, BorderLayout.WEST);
        JPanel acciones = EstiloHibrido.filaAcciones();
        for (JButton boton : new JButton[]{verOrden, historialListado, btnEditarOrdenPedido, btnEliminarOrdenPedido,
                btnConfirmarOrden, cerrarParcial, imprimirListado}) acciones.add(boton);
        filaAcciones.add(acciones, BorderLayout.CENTER);
        jpHeader.add(filaAcciones);

        tableOrdenesDeCompras.setModel(new DefaultTableModel(new String[]{"Seleccionar", "ID", "Proveedor",
            "Productos", "Unidades", "Estado", "Fecha del pedido", "N.º de orden", "Total", "CUIT", "Estado interno"}, 0) {
            @Override public Class<?> getColumnClass(int col) {
                return col == 0 ? Boolean.class : col == 1 || col == 3 || col == 4 ? Integer.class : String.class;
            }
            @Override public boolean isCellEditable(int fila, int col) { return col == 0; }
        });
        new veterinaria.util.ManejoTablas().asegurarSeleccionUnica(tableOrdenesDeCompras);
        var columnas = tableOrdenesDeCompras.getColumnModel();
        columnas.removeColumn(columnas.getColumn(10));
        columnas.removeColumn(columnas.getColumn(1));
        tableOrdenesDeCompras.moveColumn(tableOrdenesDeCompras.convertColumnIndexToView(7), 1);
        tableOrdenesDeCompras.moveColumn(tableOrdenesDeCompras.convertColumnIndexToView(8), 5);
        tableOrdenesDeCompras.setMinimumSize(null);
        tableOrdenesDeCompras.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        if (tableOrdenesDeCompras instanceof veterinaria.vista.table.AutoTable tabla) {
            tabla.setAjustarAnchoAutomaticamente(false);
            tabla.setAjustarAlturaAutomaticamente(false);
            tabla.setIgnorarActualizacionesCheckbox(true);
        }
        tableOrdenesDeCompras.putClientProperty("vetpro.seleccion.rapida", Boolean.TRUE);
        EstiloHibrido.tablaClientes(tableOrdenesDeCompras, -1);
        columnas.getColumn(0).setCellRenderer(new TableGradientCheckBoxRenderer());
        columnas.getColumn(0).setMinWidth(88);
        int[] anchos = {88, 102, 220, 86, 82, 104, 165, 128, 110};
        var cabecera = tableOrdenesDeCompras.getTableHeader();
        var fuenteCabecera = cabecera.getFontMetrics(cabecera.getFont().deriveFont(java.awt.Font.BOLD));
        for (int i = 0; i < anchos.length; i++) {
            var col = columnas.getColumn(i);
            int minimo = fuenteCabecera.stringWidth(String.valueOf(col.getHeaderValue())) + 22;
            col.setMinWidth(Math.max(col.getMinWidth(), minimo));
            col.setPreferredWidth(Math.max(anchos[i], minimo));
        }
        var columnaEstado = columnas.getColumn(tableOrdenesDeCompras.convertColumnIndexToView(5));
        int anchoEstado = tableOrdenesDeCompras.getFontMetrics(tableOrdenesDeCompras.getFont())
                .stringWidth(CompraOrdenEstado.PEND_APROBACION.etiqueta()) + 24;
        columnaEstado.setMinWidth(anchoEstado);
        columnaEstado.setPreferredWidth(Math.max(columnaEstado.getPreferredWidth(), anchoEstado));
        columnaEstado.setCellRenderer(new TableGradientCell(0) {
            private String estado;

            @Override public java.awt.Component getTableCellRendererComponent(JTable tabla, Object valor,
                    boolean seleccionado, boolean foco, int fila, int columna) {
                super.getTableCellRendererComponent(tabla, "", seleccionado, foco, fila, columna);
                estado = String.valueOf(valor);
                return this;
            }

            @Override protected void paintComponent(java.awt.Graphics grafico) {
                super.paintComponent(grafico);
                if (estado == null || estado.isBlank()) return;
                java.awt.Graphics2D g = (java.awt.Graphics2D) grafico.create();
                try {
                    g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                            java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                    var fm = g.getFontMetrics(getFont());
                    int ancho = fm.stringWidth(estado) + 16;
                    int alto = fm.getHeight() + 6;
                    int x = (getWidth() - ancho) / 2;
                    int y = (getHeight() - alto) / 2;
                    g.setColor(colorEstado(estado, true));
                    g.fillRoundRect(x, y, ancho, alto, alto, alto);
                    g.setColor(colorEstado(estado, false));
                    g.setFont(getFont());
                    g.drawString(estado, x + 8, y + 3 + fm.getAscent());
                } finally {
                    g.dispose();
                }
            }
        });
        scroll3.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll3.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll3.setWheelScrollingEnabled(false);
        paginas = new PaginacionTablas(tableOrdenesDeCompras, txtBusquedaOrdenCompra, 15, 7, 2, 9);
        paginas.preservarRenderizadoresPersonalizados();
        paginas.activarBusquedaPorPrefijo();
        paginas.activarOrdenGlobal();
        var altura = EstiloHibrido.envolverColumnaAjustada(tableOrdenesDeCompras,
                tableOrdenesDeCompras.convertColumnIndexToView(2), txtBusquedaOrdenCompra);
        EstiloHibrido.envolverColumnaAjustada(tableOrdenesDeCompras, tableOrdenesDeCompras.convertColumnIndexToView(7),
                txtBusquedaOrdenCompra);
        EstiloHibrido.envolverColumnaAjustada(tableOrdenesDeCompras, tableOrdenesDeCompras.convertColumnIndexToView(9),
                txtBusquedaOrdenCompra);
        paginas.activarFilasMultilinea(altura);
        tableOrdenesDeCompras.getRowSorter().addRowSorterListener(e -> SwingUtilities.invokeLater(this::onOrdenListaSeleccionada));

        jpListaProcedimientos3.removeAll();
        jpListaProcedimientos3.setLayout(new BorderLayout(0, 6));
        jpListaProcedimientos3.add(EstiloHibrido.tablaRedondeada(scroll3), BorderLayout.CENTER);
        jpListaProcedimientos3.add(paginas.getControles(), BorderLayout.SOUTH);
    }

    private void configurarEditorOrden() {
        jpRegistrarPedidos.removeAll();
        jpRegistrarPedidos.setLayout(new BorderLayout(0, 8));
        JPanel datos = FormProducto.tarjetaEditor("Datos de la orden");
        datos.add(campoOrden("N.º de orden", txtNumeroOrden), "growx");
        jdcFechaPedido.setDateFormatString("dd/MM/yyyy");
        datos.add(campoOrden("Fecha del pedido: *", jdcFechaPedido), "growx");
        estadoEditor.setOpaque(false);
        actualizarEstadoEditor(ESTADO_BORRADOR);
        estadoEditor.setFont(estadoEditor.getFont().deriveFont(java.awt.Font.BOLD));
        estadoEditor.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        datos.add(estadoEditor, "w pref!, alignx left, aligny center");
        proveedorElegido.setEditable(false);
        proveedorElegido.setFocusable(false);
        proveedorElegido.putClientProperty("JTextField.placeholderText", "Seleccionar proveedor");
        datos.add(campoOrden("Proveedor: *", conBusqueda(proveedorElegido, buscarProveedorOrden, altaProveedorOrden)), "span 2, growx");
        ((javax.swing.text.AbstractDocument) observaciones.getDocument()).setDocumentFilter(new javax.swing.text.DocumentFilter() {
            @Override public void replace(FilterBypass fb, int offset, int length, String texto,
                    javax.swing.text.AttributeSet atributos) throws javax.swing.text.BadLocationException {
                if (fb.getDocument().getLength() - length + (texto == null ? 0 : texto.length()) <= 255) {
                    super.replace(fb, offset, length, texto, atributos);
                }
            }
            @Override public void insertString(FilterBypass fb, int offset, String texto,
                    javax.swing.text.AttributeSet atributos) throws javax.swing.text.BadLocationException {
                replace(fb, offset, 0, texto, atributos);
            }
        });
        datos.add(campoOrden("Observaciones", observaciones), "growx");

        JPanel productos = FormProducto.tarjetaEditor("Productos");
        tarjetaProductosEditor = productos;
        // La tarjeta de líneas aprovecha el ancho: producto, unidad, cantidad y costo.
        java.awt.Component encabezadoProductos = productos.getComponent(0);
        productos.remove(encabezadoProductos);
        productos.setLayout(new MigLayout("insets 8 12, fill, wrap 4, gapx 12, gapy 6, hidemode 3",
                "[0:pref,grow 60,fill][95:120:145,fill][80:105:135,fill][115:145:180,fill]",
                "[][][][grow,fill][]"));
        productos.add(encabezadoProductos, "span 4, growx, wrap");
        unidadProducto.setEditable(false);
        unidadProducto.setFocusable(false);
        productoElegido.setEditable(false);
        productoElegido.setFocusable(false);
        productoElegido.putClientProperty("JTextField.placeholderText", "Seleccionar producto");
        for (JPanel control : List.of(campoOrden("Producto: *", conBusqueda(productoElegido, buscarProductoOrden)),
                campoOrden("Unidad de medida", unidadProducto), campoOrden("Cantidad: *", txtCantidadProducto),
                campoOrden("Costo unitario: *", costoUnitario))) {
            controlesEdicionLinea.add(control);
            productos.add(control, "growx, hidemode 3");
        }
        JPanel lineas = EstiloHibrido.filaAcciones();
        lineas.add(btnAgregarProducto);
        lineas.add(editarLinea);
        lineas.add(btnQuitarProducto);
        JPanel opcionesLinea = new JPanel(new BorderLayout(10, 0));
        opcionesLinea.setOpaque(false);
        opcionesLinea.add(lineas, BorderLayout.CENTER);
        controlesEdicionLinea.add(opcionesLinea);
        productos.add(opcionesLinea, "span 4, growx, hidemode 3");
        EstiloHibrido.tablaClientes(tableOrdenPedido, -1);
        tableOrdenPedido.setMinimumSize(null);
        tableOrdenPedido.setPreferredSize(null);
        if (tableOrdenPedido instanceof veterinaria.vista.table.AutoTable tabla) {
            tabla.setAjustarAnchoAutomaticamente(false);
            tabla.setAjustarAlturaAutomaticamente(false);
            tabla.setIgnorarActualizacionesCheckbox(true);
        }
        var columnasItems = tableOrdenPedido.getColumnModel();
        columnaSeleccionLinea = columnasItems.getColumn(0);
        columnaSeleccionLinea.setCellRenderer(new TableGradientCheckBoxRenderer());
        for (int i = 1; i < columnasItems.getColumnCount(); i++) {
            columnasItems.getColumn(i).setCellRenderer(new TableGradientCell(0) {
                @Override public java.awt.Component getTableCellRendererComponent(JTable tabla, Object valor,
                        boolean seleccionada, boolean foco, int fila, int columna) {
                    int modelo = tabla.convertColumnIndexToModel(columna);
                    Object texto = valor != null && (modelo == 4 || modelo == 5)
                            ? moneda.format(parseBigDecimalSafe(valor)) : valor;
                    return super.getTableCellRendererComponent(tabla, texto, seleccionada, foco, fila, columna);
                }
            });
        }
        new veterinaria.util.ManejoTablas().asegurarSeleccionUnica(tableOrdenPedido);
        tableOrdenPedido.getModel().addTableModelListener(e -> {
            if (e.getColumn() == 0) tableOrdenPedido.repaint();
        });
        scroll4.setPreferredSize(new Dimension(0, 110));
        scroll4.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll4.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll4.setWheelScrollingEnabled(false);
        paginasItems = new PaginacionTablas(tableOrdenPedido, new JTextField(), 8, 1, 2);
        paginasItems.preservarRenderizadoresPersonalizados();
        paginasItems.activarTamanoAdaptable();
        productos.add(EstiloHibrido.tablaRedondeada(scroll4), "span 4, grow, hmin 65");
        JPanel resumen = new JPanel(new MigLayout("insets 0, fillx", "[][grow][]"));
        pieProductosEditor = resumen;
        resumen.setOpaque(false);
        paginasItems.getControles().setOpaque(false);
        resumen.add(resumenEditor);
        resumen.add(paginasItems.getControles(), "align center");
        EstiloHibrido.titulos(totalEditor);
        resumen.add(totalEditor, "align right");
        productos.add(resumen, "span 4, growx");
        recalcularSubtotalesYTotal();

        JPanel cuerpo = new JPanel(new BorderLayout(0, 8));
        cuerpo.add(datos, BorderLayout.NORTH);
        espacioProductosEditor = new JPanel(new BorderLayout());
        espacioProductosEditor.setOpaque(false);
        espacioProductosEditor.add(productos, BorderLayout.CENTER);
        cuerpo.add(espacioProductosEditor, BorderLayout.CENTER);
        JPanel pie = EstiloHibrido.filaAcciones();
        pie.add(btnHistorial);
        pie.add(imprimirOrden);
        pie.add(btnLimpiarOrden);
        pie.add(btnCancelarOrden);
        pie.add(btnGuardarOrden);
        pie.add(guardarYConfirmar);
        dimensionarAccionesOC(btnHistorial, imprimirOrden, btnLimpiarOrden, btnCancelarOrden, btnGuardarOrden, guardarYConfirmar);

        jpRegistrarPedidos.add(cuerpo, BorderLayout.CENTER);
        jpRegistrarPedidos.add(pie, BorderLayout.SOUTH);
    }

    private void actualizarEstadoEditor(String estado) {
        estadoEditor.setText(estado);
        estadoEditor.setBackground(colorEstado(estado, true));
        estadoEditor.setForeground(colorEstado(estado, false));
    }

    static java.awt.Color colorEstado(String estado, boolean fondo) {
        String tipo = switch (estado) {
            case "Anulada" -> "error";
            case ESTADO_BORRADOR, "Recepción parcial" -> "warning";
            case "Aprobada", "Cerrada", "Cerrada — parcial" -> "ok";
            default -> "info";
        };
        var color = UIManager.getColor("App.status." + tipo + (fondo ? ".background" : ".foreground"));
        if (color != null) return color;
        boolean oscuro = com.formdev.flatlaf.FlatLaf.isLafDark();
        int rgb = fondo ? (oscuro ? 0x1C3D5C : 0xDFEDFA) : (oscuro ? 0xA9D5F5 : 0x185481);
        return new java.awt.Color(rgb);
    }

    private JPanel conBusqueda(JComponent combo, JButton buscar, JButton... adicionales) {
        JPanel fila = new JPanel(new BorderLayout(8, 0));
        fila.setOpaque(false);
        fila.add(combo, BorderLayout.CENTER);
        if (adicionales.length == 0) {
            fila.add(buscar, BorderLayout.EAST);
        } else {
            JPanel acciones = new JPanel(new MigLayout("insets 0, gapx 8, hidemode 3", "[]"));
            acciones.setOpaque(false);
            acciones.add(buscar);
            for (JButton boton : adicionales) acciones.add(boton);
            fila.add(acciones, BorderLayout.EAST);
        }
        return fila;
    }

    private JPanel campoOrden(String campo, JComponent entrada) {
        JPanel panel = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 4", "[0:pref,grow,fill]"));
        panel.setOpaque(false);
        JLabel rotulo = new JLabel(campo);
        rotulo.setLabelFor(entrada);
        panel.add(rotulo);
        panel.add(entrada, "h 34!, growx, wmin 0");
        return panel;
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jpHeader = new javax.swing.JPanel();
        lbInternaciones = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        lbBusquedaOrdenCompra = new javax.swing.JLabel();
        lbBuscar = new javax.swing.JLabel();
        txtBusquedaOrdenCompra = new javax.swing.JTextField();
        btnNuevaOrdenCompra = new javax.swing.JButton();
        btnEditarOrdenPedido = new javax.swing.JButton();
        btnEliminarOrdenPedido = new javax.swing.JButton();
        jSeparator2 = new javax.swing.JSeparator();
        jcbFiltarEstadoOrden = new javax.swing.JComboBox<>();
        lbFiltarEstadoOrden = new javax.swing.JLabel();
        btnConfirmarOrden = new javax.swing.JButton();
        jpRegistrarPedidos = new javax.swing.JPanel();
        lbRegistarIngresos = new javax.swing.JLabel();
        jSeparator4 = new javax.swing.JSeparator();
        jcbProveedor = new javax.swing.JComboBox<>();
        lbProveedor = new javax.swing.JLabel();
        lbCantidad = new javax.swing.JLabel();
        txtCantidadProducto = new javax.swing.JTextField();
        btnGuardarOrden = new javax.swing.JButton();
        btnCancelarOrden = new javax.swing.JButton();
        btnLimpiarOrden = new javax.swing.JButton();
        jSeparator5 = new javax.swing.JSeparator();
        lbFechaPedido = new javax.swing.JLabel();
        jdcFechaPedido = new com.toedter.calendar.JDateChooser();
        scroll4 = new javax.swing.JScrollPane();
        tableOrdenPedido = new veterinaria.vista.table.AutoTable();
        btnQuitarProducto = new javax.swing.JButton();
        txtNumeroOrden = new javax.swing.JTextField();
        lbNumeroOrden = new javax.swing.JLabel();
        jcbCategoriaProducto = new javax.swing.JComboBox<>();
        jcbProductoProducto = new javax.swing.JComboBox<>();
        lbCategoriaProducto = new javax.swing.JLabel();
        lbProductoProducto = new javax.swing.JLabel();
        btnAgregarProducto = new javax.swing.JButton();
        jSeparator6 = new javax.swing.JSeparator();
        jpListaProcedimientos3 = new javax.swing.JPanel();
        lbListaDeOrdenes = new javax.swing.JLabel();
        jSeparator8 = new javax.swing.JSeparator();
        scroll3 = new javax.swing.JScrollPane();
        tableOrdenesDeCompras = new veterinaria.vista.table.AutoTable();

        lbInternaciones.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbInternaciones.setText("Lista de Órdenes de Compra");

        lbBusquedaOrdenCompra.setText("BUSCAR PEDIDO");

        lbBuscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/veterinaria/icon/png/search.png"))); // NOI18N

        btnNuevaOrdenCompra.setText("Nueva");
        btnNuevaOrdenCompra.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnNuevaOrdenCompraActionPerformed(evt);
            }
        });

        btnEditarOrdenPedido.setText("Editar");
        btnEditarOrdenPedido.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnEditarOrdenPedidoActionPerformed(evt);
            }
        });

        btnEliminarOrdenPedido.setText("Eliminar");
        btnEliminarOrdenPedido.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnEliminarOrdenPedidoActionPerformed(evt);
            }
        });

        jcbFiltarEstadoOrden.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Estado" }));

        lbFiltarEstadoOrden.setText("Estado:");

        btnConfirmarOrden.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        btnConfirmarOrden.setText("Confirmar");
        btnConfirmarOrden.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnConfirmarOrdenActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpHeaderLayout = new javax.swing.GroupLayout(jpHeader);
        jpHeader.setLayout(jpHeaderLayout);
        jpHeaderLayout.setHorizontalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGap(19, 19, 19)
                        .addComponent(lbInternaciones))
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGap(21, 21, 21)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addComponent(lbBusquedaOrdenCompra)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(btnNuevaOrdenCompra, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(btnEditarOrdenPedido, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(5, 5, 5)
                                .addComponent(btnEliminarOrdenPedido, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addGap(4, 4, 4)
                                .addComponent(lbBuscar)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtBusquedaOrdenCompra, javax.swing.GroupLayout.PREFERRED_SIZE, 152, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(lbFiltarEstadoOrden)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jcbFiltarEstadoOrden, javax.swing.GroupLayout.PREFERRED_SIZE, 164, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(btnConfirmarOrden))))
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator1)
                            .addComponent(jSeparator2))))
                .addContainerGap())
        );
        jpHeaderLayout.setVerticalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addComponent(lbInternaciones)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(lbBusquedaOrdenCompra))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(btnNuevaOrdenCompra)
                        .addComponent(btnEditarOrdenPedido)
                        .addComponent(btnEliminarOrdenPedido)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(txtBusquedaOrdenCompra, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(jcbFiltarEstadoOrden, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(lbFiltarEstadoOrden)
                        .addComponent(btnConfirmarOrden))
                    .addComponent(lbBuscar))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        lbRegistarIngresos.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbRegistarIngresos.setText("Nueva Orden de Compra");

        lbProveedor.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbProveedor.setText("Proveedor:");

        lbCantidad.setText("Cantidad:");

        btnGuardarOrden.setText("Guardar Orden");
        btnGuardarOrden.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnGuardarOrdenActionPerformed(evt);
            }
        });

        btnCancelarOrden.setText("Cancelar");
        btnCancelarOrden.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCancelarOrdenActionPerformed(evt);
            }
        });

        btnLimpiarOrden.setText("Limpiar");
        btnLimpiarOrden.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnLimpiarOrdenActionPerformed(evt);
            }
        });

        lbFechaPedido.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbFechaPedido.setText("Fecha de Pedido:");

        scroll4.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableOrdenPedido.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "Código", "Descripción", "Cantidad", "Costo Unitario", "Subtotal"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                true, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return modoEdicion && canEdit [columnIndex];
            }
        });
        tableOrdenPedido.setMinimumSize(new java.awt.Dimension(848, 220));
        tableOrdenPedido.setPreferredSize(new java.awt.Dimension(848, 220));
        tableOrdenPedido.getTableHeader().setReorderingAllowed(false);
        scroll4.setViewportView(tableOrdenPedido);

        btnQuitarProducto.setText("Quitar Producto");
        btnQuitarProducto.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnQuitarProductoActionPerformed(evt);
            }
        });

        lbNumeroOrden.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbNumeroOrden.setText("Nº Orden:");

        jcbCategoriaProducto.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Elije Categoría" }));

        lbCategoriaProducto.setText("Categoría:");

        lbProductoProducto.setText("Producto:");

        btnAgregarProducto.setText("Agregar Producto");
        btnAgregarProducto.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnAgregarProductoActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpRegistrarPedidosLayout = new javax.swing.GroupLayout(jpRegistrarPedidos);
        jpRegistrarPedidos.setLayout(jpRegistrarPedidosLayout);
        jpRegistrarPedidosLayout.setHorizontalGroup(
            jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator5)
                    .addComponent(scroll4, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                        .addComponent(lbCategoriaProducto)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbCategoriaProducto, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 53, Short.MAX_VALUE)
                        .addComponent(lbProductoProducto)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbProductoProducto, javax.swing.GroupLayout.PREFERRED_SIZE, 165, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(lbCantidad)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtCantidadProducto, javax.swing.GroupLayout.PREFERRED_SIZE, 102, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 54, Short.MAX_VALUE)
                        .addComponent(btnAgregarProducto))
                    .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                        .addGap(15, 15, 15)
                        .addComponent(lbRegistarIngresos)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator4)
                            .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                                .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                                        .addComponent(lbNumeroOrden)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(txtNumeroOrden, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(53, 53, 53)
                                        .addComponent(lbFechaPedido)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(jdcFechaPedido, javax.swing.GroupLayout.PREFERRED_SIZE, 115, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                                        .addComponent(lbProveedor)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(jcbProveedor, 0, 565, Short.MAX_VALUE)))
                                .addGap(0, 0, Short.MAX_VALUE))))
                    .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                        .addComponent(btnQuitarProducto)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnGuardarOrden, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(btnCancelarOrden, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(12, 12, 12)
                        .addComponent(btnLimpiarOrden, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
            .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(jSeparator6)
                    .addContainerGap()))
        );
        jpRegistrarPedidosLayout.setVerticalGroup(
            jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpRegistrarPedidosLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbRegistarIngresos)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                        .addComponent(jSeparator4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(txtNumeroOrden, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbNumeroOrden)
                            .addComponent(lbFechaPedido)))
                    .addComponent(jdcFechaPedido, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbProveedor)
                    .addComponent(jcbProveedor, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(18, 18, 18)
                .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(txtCantidadProducto, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbCantidad)
                    .addComponent(jcbCategoriaProducto, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jcbProductoProducto, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbCategoriaProducto)
                    .addComponent(lbProductoProducto)
                    .addComponent(btnAgregarProducto))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll4, javax.swing.GroupLayout.PREFERRED_SIZE, 114, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addComponent(jSeparator5, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                        .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(btnLimpiarOrden)
                            .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(btnGuardarOrden)
                                .addComponent(btnCancelarOrden)
                                .addComponent(btnQuitarProducto)))
                        .addGap(0, 25, Short.MAX_VALUE)))
                .addContainerGap())
            .addGroup(jpRegistrarPedidosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpRegistrarPedidosLayout.createSequentialGroup()
                    .addGap(95, 95, 95)
                    .addComponent(jSeparator6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap(214, Short.MAX_VALUE)))
        );

        lbListaDeOrdenes.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbListaDeOrdenes.setText("Lista de Ordenes de Compras");

        scroll3.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableOrdenesDeCompras.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "ID", "Proveedor", "Productos", "Cantidad", "Estado", "Fecha de Pedido"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                true, false, false, false, false, true, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableOrdenesDeCompras.setMinimumSize(new java.awt.Dimension(848, 0));
        tableOrdenesDeCompras.setPreferredSize(null);
        tableOrdenesDeCompras.getTableHeader().setReorderingAllowed(false);
        scroll3.setViewportView(tableOrdenesDeCompras);
        if (tableOrdenesDeCompras.getColumnModel().getColumnCount() > 0) {
            tableOrdenesDeCompras.getColumnModel().getColumn(6).setHeaderValue("Fecha de Pedido");
        }

        javax.swing.GroupLayout jpListaProcedimientos3Layout = new javax.swing.GroupLayout(jpListaProcedimientos3);
        jpListaProcedimientos3.setLayout(jpListaProcedimientos3Layout);
        jpListaProcedimientos3Layout.setHorizontalGroup(
            jpListaProcedimientos3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaProcedimientos3Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpListaProcedimientos3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpListaProcedimientos3Layout.createSequentialGroup()
                        .addGap(11, 11, 11)
                        .addComponent(lbListaDeOrdenes)
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(jpListaProcedimientos3Layout.createSequentialGroup()
                        .addComponent(jSeparator8)
                        .addGap(6, 6, 6))))
            .addComponent(scroll3)
        );
        jpListaProcedimientos3Layout.setVerticalGroup(
            jpListaProcedimientos3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaProcedimientos3Layout.createSequentialGroup()
                .addComponent(lbListaDeOrdenes)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator8, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll3, javax.swing.GroupLayout.DEFAULT_SIZE, 37, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jpHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpRegistrarPedidos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpListaProcedimientos3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jpHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpRegistrarPedidos, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpListaProcedimientos3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnConfirmarOrdenActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnConfirmarOrdenActionPerformed
        confirmarOrdenSeleccionada();
    }//GEN-LAST:event_btnConfirmarOrdenActionPerformed

    private void btnEditarOrdenPedidoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEditarOrdenPedidoActionPerformed
        editarOrdenSeleccionada();
    }//GEN-LAST:event_btnEditarOrdenPedidoActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnAgregarProducto;
    private javax.swing.JButton btnCancelarOrden;
    private javax.swing.JButton btnConfirmarOrden;
    private javax.swing.JButton btnEditarOrdenPedido;
    private javax.swing.JButton btnEliminarOrdenPedido;
    private javax.swing.JButton btnGuardarOrden;
    private javax.swing.JButton btnLimpiarOrden;
    private javax.swing.JButton btnNuevaOrdenCompra;
    private javax.swing.JButton btnQuitarProducto;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator4;
    private javax.swing.JSeparator jSeparator5;
    private javax.swing.JSeparator jSeparator6;
    private javax.swing.JSeparator jSeparator8;
    private javax.swing.JComboBox<String> jcbCategoriaProducto;
    private javax.swing.JComboBox<String> jcbFiltarEstadoOrden;
    private javax.swing.JComboBox<ProductoItem> jcbProductoProducto;
    private javax.swing.JComboBox<ProveedorItem> jcbProveedor;
    private com.toedter.calendar.JDateChooser jdcFechaPedido;
    private javax.swing.JPanel jpHeader;
    private javax.swing.JPanel jpListaProcedimientos3;
    private javax.swing.JPanel jpRegistrarPedidos;
    private javax.swing.JLabel lbBuscar;
    private javax.swing.JLabel lbBusquedaOrdenCompra;
    private javax.swing.JLabel lbCantidad;
    private javax.swing.JLabel lbCategoriaProducto;
    private javax.swing.JLabel lbFechaPedido;
    private javax.swing.JLabel lbFiltarEstadoOrden;
    private javax.swing.JLabel lbInternaciones;
    private javax.swing.JLabel lbListaDeOrdenes;
    private javax.swing.JLabel lbNumeroOrden;
    private javax.swing.JLabel lbProductoProducto;
    private javax.swing.JLabel lbProveedor;
    private javax.swing.JLabel lbRegistarIngresos;
    private javax.swing.JScrollPane scroll3;
    private javax.swing.JScrollPane scroll4;
    private javax.swing.JTable tableOrdenPedido;
    private javax.swing.JTable tableOrdenesDeCompras;
    private javax.swing.JTextField txtBusquedaOrdenCompra;
    private javax.swing.JTextField txtCantidadProducto;
    private javax.swing.JTextField txtNumeroOrden;
    // End of variables declaration//GEN-END:variables
}
