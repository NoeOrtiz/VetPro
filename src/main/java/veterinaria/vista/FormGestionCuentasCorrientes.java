
package veterinaria.vista;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dialog;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.MoneyUtil;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.table.TableGradientCell;
import net.miginfocom.swing.MigLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import veterinaria.controlador.ClienteControlador;
import veterinaria.controlador.CuentaCorrienteControlador;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.CuentaCorriente;
import veterinaria.util.ManejoTablas;
import veterinaria.util.SesionUsuario;
import veterinaria.vista.application.Application;
import veterinaria.util.PermisoUI;

import veterinaria.servicio.MoraCuentaCorrienteService;

public class FormGestionCuentasCorrientes extends javax.swing.JPanel {
    private SesionUsuario sesion = Application.getSesionUsuario();

    private final ClienteControlador operarClientes = new ClienteControlador();
    private final CuentaCorrienteControlador operarCuentaCorriente = new CuentaCorrienteControlador();
    private final ManejoTablas operarTabla = new ManejoTablas();
    private CuentaCorriente cuentaCorriente = new CuentaCorriente();
    private Cliente cliente = new Cliente();
    private final javax.swing.JComboBox<String> filtroEstado = new javax.swing.JComboBox<>(
            new String[]{"Activas", "Todas", "Inactivas", "Suspendidas"});
    private final JTextField titular = new JTextField();
    private final JButton buscarCliente = new JButton("Buscar");
    private PaginacionTablas paginasCuentas;
    private boolean permitirCambiarEstado;
    private boolean permitirRecalculoMasivo = false;
    
    public FormGestionCuentasCorrientes() {
        initComponents();
        PermisoUI.aplicar(this);
        // Permisos por RBAC (sin hardcodear rol)
        String permActualizar = "FormGestionCuentasCorrientes.ACTUALIZAR_SALDOS";
        permitirRecalculoMasivo = (sesion != null && sesion.puede(permActualizar));
        jpDatosCuentaCorriente.setVisible(false);
        configurarPresentacionSaldos();
        configurarFiltroEstado();
        configurarFormulario();
        buscarCliente.getAccessibleContext().setAccessibleName("Buscar cliente");
        addHierarchyListener(evento -> {
            if ((evento.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0
                    && txtBusqueda.isShowing()) {
                SwingUtilities.invokeLater(txtBusqueda::requestFocusInWindow);
            }
        });
        cargarInicialAsync();
    }

    private void configurarFiltroEstado() {
        filtroEstado.setToolTipText("Filtrar cuentas por estado");
        filtroEstado.setFont(txtBusqueda.getFont());
        filtroEstado.setPreferredSize(new java.awt.Dimension(145, 28));
        txtBusqueda.setToolTipText("Buscar por cliente o número de cuenta");
        txtBusqueda.setFont(jcbCliente.getFont());
        lbUsuarioBusqueda.setFont(lbCliente.getFont());
        filtroEstado.addActionListener(e -> cargarCuentasCorrientesEnTablaAsync());
        // Al pulsar cualquier celda se selecciona esa cuenta; no es necesario
        // acertar en el pequeño checkbox para poder editarla.
        tableCCClientes.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tableCCClientes.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                int filaVista = tableCCClientes.rowAtPoint(e.getPoint());
                if (filaVista < 0) {
                    return;
                }
                int filaModelo = tableCCClientes.convertRowIndexToModel(filaVista);
                javax.swing.table.TableModel modelo = tableCCClientes.getModel();
                for (int i = 0; i < modelo.getRowCount(); i++) {
                    if (Boolean.TRUE.equals(modelo.getValueAt(i, 0)) && i != filaModelo) {
                        modelo.setValueAt(false, i, 0);
                    }
                }
                modelo.setValueAt(true, filaModelo, 0);
                tableCCClientes.setRowSelectionInterval(filaVista, filaVista);
            }
        });
        tableCCClientes.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                actualizarAcciones();
                int fila = tableCCClientes.getSelectedRow();
                if (fila >= 0) {
                    Object estado = tableCCClientes.getValueAt(fila, 7);
                    boolean inactiva = estado != null
                            && ("INACTIVO".equalsIgnoreCase(estado.toString())
                            || "INACTIVA".equalsIgnoreCase(estado.toString())
                            || MoraCuentaCorrienteService.SUSPENDIDA.equals(estado));
                    btnEliminar.setText(inactiva ? "Reactivar" : "Desactivar");
                } else {
                    btnEliminar.setText("Desactivar");
                }
            }
        });
        panelHeader.removeAll();
        panelHeader.setLayout(new MigLayout("insets 8 4 8 14, fillx, wrap", "[grow,fill]"));
        jLabel1.setText("Gestión de cuentas corrientes");
        EstiloHibrido.tituloPrincipal(jLabel1);
        panelHeader.add(jLabel1, "gapbottom 7");
        txtBusqueda.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT,
                "Número de cuenta o datos del titular");
        JButton limpiar = new JButton("Limpiar");
        EstiloHibrido.botonesSutiles(limpiar);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiar);
        limpiar.addActionListener(e -> {
            filtroEstado.setSelectedIndex(0);
            paginasCuentas.limpiarBusqueda();
            tableCCClientes.clearSelection();
            actualizarAcciones();
        });

        btnNuevo.setText("Nueva cuenta");
        btnEditar.setText("Editar límite");
        EstiloHibrido.botonesPrimarios(btnNuevo, btnGuardar, buscarCliente);
        EstiloHibrido.botonesSecundarios(btnEditar, btnCancelar);
        EstiloHibrido.botonesPeligro(btnEliminar);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", btnNuevo);
        EstiloHibrido.iconosBoton("guardar_usuario.svg", btnGuardar);
        EstiloHibrido.iconosBoton("editar_usuario.svg", btnEditar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", btnCancelar);
        EstiloHibrido.iconosBoton("desactivar_usuario.svg", btnEliminar);
        EstiloHibrido.iconosBoton("buscar_primario.svg", buscarCliente);
        JPanel filtros = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill][][][][]"));
        filtros.setOpaque(false);
        filtros.add(new JLabel("Buscar cuenta:"));
        filtros.add(txtBusqueda, "w 0:180, h 34px!");
        filtros.add(limpiar, "h 34px!");
        filtros.add(new JLabel("Estado:"));
        filtros.add(filtroEstado, "w pref!, h 34px!");
        filtros.add(btnNuevo, "gapleft 4, w pref!, h 34px!");
        panelHeader.add(filtros);
        JPanel acciones = new JPanel(new MigLayout("insets 0", "[][]"));
        acciones.setOpaque(false);
        acciones.add(btnEditar, "h 34px!");
        acciones.add(btnEliminar, "h 34px!");
        JPanel filaAcciones = new JPanel(new BorderLayout());
        filaAcciones.setOpaque(false);
        filaAcciones.add(acciones, BorderLayout.EAST);
        panelHeader.add(filaAcciones);

        EstiloHibrido.tablaClientes(tableCCClientes, 7);
        tableCCClientes.getColumnModel().getColumn(0).setMinWidth(0);
        tableCCClientes.getColumnModel().getColumn(0).setMaxWidth(0);
        int[] anchos = {0, 105, 320, 115, 115, 130, 120, 85};
        for (int i = 1; i < anchos.length; i++) {
            tableCCClientes.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        var alturaCliente = EstiloHibrido.envolverColumna(tableCCClientes, 2);
        tableCCClientes.getColumnModel().getColumn(1).setHeaderValue("N.º de cuenta");
        tableCCClientes.getColumnModel().getColumn(4).setHeaderValue("Límite");
        tableCCClientes.getColumnModel().getColumn(5).setHeaderValue("Fecha de creación");
        tableCCClientes.getColumnModel().getColumn(6).setHeaderValue("Última edición");
        panelLista.removeAll();
        panelLista.setLayout(new BorderLayout(0, 8));
        JPanel resumen = new JPanel(new BorderLayout());
        resumen.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12));
        resumen.add(jLabel2, BorderLayout.CENTER);
        EstiloHibrido.superficies(resumen);
        panelLista.add(resumen, BorderLayout.NORTH);
        panelLista.setOpaque(false);
        tableCCClientes.setFillsViewportHeight(true);
        ajustarAlturaListaCuentas();
        tableCCClientes.getModel().addTableModelListener(evento -> {
            if (evento.getType() != javax.swing.event.TableModelEvent.UPDATE) {
                ajustarAlturaListaCuentas();
            }
        });
        scroll.setMinimumSize(new java.awt.Dimension(0, 0));
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        panelLista.add(EstiloHibrido.tablaRedondeada(scroll), BorderLayout.CENTER);
        paginasCuentas = new PaginacionTablas(tableCCClientes, txtBusqueda, 8, 1, 2);
        paginasCuentas.preservarRenderizadoresPersonalizados();
        panelLista.add(paginasCuentas.getControles(), BorderLayout.SOUTH);
        SwingUtilities.invokeLater(() -> paginasCuentas.activarFilasMultilinea(alturaCliente));
        // La opción debe estar disponible para el Administrador, incluso si
        // el mapeo heredado de ELIMINAR fue ocultado por PermisoUI.
        permitirCambiarEstado = sesion != null
                && sesion.getUsuario() != null
                && sesion.getUsuario().getRol() != null
                && ("Administrador".equalsIgnoreCase(sesion.getUsuario().getRol().getNombreRol())
                || Integer.valueOf(1).equals(sesion.getUsuario().getRol().getIdRol()));
        btnEliminar.setVisible(permitirCambiarEstado);
        actualizarAcciones();
        panelHeader.revalidate();
        panelHeader.repaint();
    }

    private void ajustarAlturaListaCuentas() {
        int filas = Math.max(1, Math.min(8, tableCCClientes.getModel().getRowCount()));
        java.awt.Dimension medida = new java.awt.Dimension(780, filas * tableCCClientes.getRowHeight() + 4);
        if (!medida.equals(tableCCClientes.getPreferredScrollableViewportSize())) {
            tableCCClientes.setPreferredScrollableViewportSize(medida);
            panelLista.revalidate();
        }
    }

    /** Saldos numéricos, sin descripciones dentro de las celdas. */
    private void configurarPresentacionSaldos() {
        tableCCClientes.getColumnModel().getColumn(3).setHeaderValue("Saldo");
        tableCCClientes.getColumnModel().getColumn(3).setPreferredWidth(135);
        javax.swing.table.DefaultTableCellRenderer monedaRenderer =
                new TableGradientCell() {
            @Override
            public java.awt.Component getTableCellRendererComponent(javax.swing.JTable tabla,
                    Object valor, boolean seleccionado, boolean foco, int fila, int columna) {
                super.getTableCellRendererComponent(tabla, valor, seleccionado, foco, fila, columna);
                setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
                if (valor instanceof BigDecimal) {
                    BigDecimal importe = (BigDecimal) valor;
                    setText((importe.signum() > 0 ? "+" : "") + MoneyUtil.formatPesos(importe));
                }
                return this;
            }
        };
        tableCCClientes.getColumnModel().getColumn(3).setCellRenderer(monedaRenderer);
        javax.swing.table.DefaultTableCellRenderer limiteRenderer =
                new TableGradientCell() {
            @Override
            public java.awt.Component getTableCellRendererComponent(javax.swing.JTable tabla,
                    Object valor, boolean seleccionado, boolean foco, int fila, int columna) {
                super.getTableCellRendererComponent(tabla, valor, seleccionado, foco, fila, columna);
                setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
                if (valor instanceof BigDecimal) {
                    setText(MoneyUtil.formatPesos((BigDecimal) valor));
                }
                return this;
            }
        };
        tableCCClientes.getColumnModel().getColumn(4).setCellRenderer(limiteRenderer);
        tableCCClientes.getColumnModel().getColumn(4).setPreferredWidth(130);
        TableGradientCell fecha = new TableGradientCell() {
            @Override protected void setValue(Object valor) {
                super.setValue(valor instanceof LocalDate dia
                        ? dia.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) : valor);
            }
        };
        tableCCClientes.getColumnModel().getColumn(5).setCellRenderer(fecha);
        tableCCClientes.getColumnModel().getColumn(6).setCellRenderer(fecha);
    }

    private void setBusy(boolean busy) {
        try {
            setCursor(busy ? java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR)
                           : java.awt.Cursor.getDefaultCursor());
        } catch (Exception ignored) {
        }
    }

    private void cargarInicialAsync() {
        setBusy(true);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                if (permitirRecalculoMasivo) {
                    operarCuentaCorriente.actualizarTodosLosSaldosCC();
                }
                return null;
            }

            @Override
            protected void done() {
                try {
                    cargarCuentasCorrientesEnTablaAsync();
                } finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        panelHeader = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        lbUsuarioBusqueda = new javax.swing.JLabel();
        lbBuscar = new javax.swing.JLabel();
        txtBusqueda = new javax.swing.JTextField();
        btnEliminar = new javax.swing.JButton();
        btnEditar = new javax.swing.JButton();
        btnNuevo = new javax.swing.JButton();
        jpDatosCuentaCorriente = new javax.swing.JPanel();
        lbDatosCuenta = new javax.swing.JLabel();
        lbCliente = new javax.swing.JLabel();
        txtSaldoInicial = new javax.swing.JTextField();
        lbSaldoInicial = new javax.swing.JLabel();
        txtLimiteDeCredito = new javax.swing.JTextField();
        lbLimiteDeCredito = new javax.swing.JLabel();
        jcbEstado = new javax.swing.JComboBox<>();
        lbEstado = new javax.swing.JLabel();
        btnGuardar = new javax.swing.JButton();
        btnCancelar = new javax.swing.JButton();
        jcbCliente = new javax.swing.JComboBox<>();
        panelLista = new javax.swing.JPanel();
        jLabel2 = new javax.swing.JLabel();
        jSeparator2 = new javax.swing.JSeparator();
        scroll = new javax.swing.JScrollPane();
        tableCCClientes = new javax.swing.JTable();

        jLabel1.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel1.setText("Cuenta Corriente");

        lbUsuarioBusqueda.setText("Cuenta");

        lbBuscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/veterinaria/icon/png/search.png"))); // NOI18N

        btnEliminar.setText("Desactivar");
        btnEliminar.setToolTipText("Desactivar o reactivar la cuenta, conservando el historial");
        btnEliminar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnEliminarActionPerformed(evt);
            }
        });

        btnEditar.setText("Editar");
        btnEditar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnEditarActionPerformed(evt);
            }
        });

        btnNuevo.setText("Nuevo");
        btnNuevo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnNuevoActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout panelHeaderLayout = new javax.swing.GroupLayout(panelHeader);
        panelHeader.setLayout(panelHeaderLayout);
        panelHeaderLayout.setHorizontalGroup(
            panelHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelHeaderLayout.createSequentialGroup()
                .addGroup(panelHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(panelHeaderLayout.createSequentialGroup()
                        .addGroup(panelHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(panelHeaderLayout.createSequentialGroup()
                                .addGap(14, 14, 14)
                                .addComponent(jLabel1))
                            .addGroup(panelHeaderLayout.createSequentialGroup()
                                .addGap(12, 12, 12)
                                .addComponent(lbUsuarioBusqueda)))
                        .addGap(0, 707, Short.MAX_VALUE))
                    .addGroup(panelHeaderLayout.createSequentialGroup()
                        .addGap(12, 12, 12)
                        .addGroup(panelHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator1)
                            .addGroup(panelHeaderLayout.createSequentialGroup()
                                .addComponent(lbBuscar)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, 239, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(btnNuevo, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(btnEditar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(btnEliminar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                .addContainerGap())
        );
        panelHeaderLayout.setVerticalGroup(
            panelHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelHeaderLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lbUsuarioBusqueda)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(panelHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(panelHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGroup(panelHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(btnNuevo)
                            .addComponent(btnEditar)
                            .addComponent(btnEliminar))
                        .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(lbBuscar))
                .addContainerGap(19, Short.MAX_VALUE))
        );

        lbDatosCuenta.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbDatosCuenta.setText("Datos cuenta");

        lbCliente.setText("Cliente");

        lbSaldoInicial.setText("Saldo Inicial");

        lbLimiteDeCredito.setText("Limite de Credito");

        jcbEstado.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Estado:", "Activa", "Inactiva" }));

        lbEstado.setText("Estado");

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

        jcbCliente.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Cliente:" }));

        javax.swing.GroupLayout jpDatosCuentaCorrienteLayout = new javax.swing.GroupLayout(jpDatosCuentaCorriente);
        jpDatosCuentaCorriente.setLayout(jpDatosCuentaCorrienteLayout);
        jpDatosCuentaCorrienteLayout.setHorizontalGroup(
            jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpDatosCuentaCorrienteLayout.createSequentialGroup()
                .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpDatosCuentaCorrienteLayout.createSequentialGroup()
                        .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpDatosCuentaCorrienteLayout.createSequentialGroup()
                                .addGap(15, 15, 15)
                                .addComponent(lbDatosCuenta))
                            .addGroup(jpDatosCuentaCorrienteLayout.createSequentialGroup()
                                .addContainerGap()
                                .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jcbCliente, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(lbCliente))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lbSaldoInicial)
                                    .addComponent(txtSaldoInicial, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(txtLimiteDeCredito, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(lbLimiteDeCredito))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jcbEstado, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(lbEstado))))
                        .addGap(0, 152, Short.MAX_VALUE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpDatosCuentaCorrienteLayout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addComponent(btnGuardar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnCancelar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
        );
        jpDatosCuentaCorrienteLayout.setVerticalGroup(
            jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpDatosCuentaCorrienteLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpDatosCuentaCorrienteLayout.createSequentialGroup()
                        .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(lbSaldoInicial)
                            .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(lbLimiteDeCredito)
                                .addComponent(lbEstado)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED))
                    .addGroup(jpDatosCuentaCorrienteLayout.createSequentialGroup()
                        .addComponent(lbDatosCuenta)
                        .addGap(18, 18, 18)
                        .addComponent(lbCliente)
                        .addGap(6, 6, 6)))
                .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(txtSaldoInicial, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jcbCliente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(txtLimiteDeCredito, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jcbEstado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 39, Short.MAX_VALUE)
                .addGroup(jpDatosCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnCancelar)
                    .addComponent(btnGuardar))
                .addContainerGap())
        );

        jLabel2.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N

        scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableCCClientes.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "Núm. de Cuenta", "Cliente", "Saldo Actual", "Limite", "Fecha Creación", "Ultima Edición", "Estado"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                true, false, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableCCClientes.getTableHeader().setReorderingAllowed(false);
        scroll.setViewportView(tableCCClientes);

        javax.swing.GroupLayout panelListaLayout = new javax.swing.GroupLayout(panelLista);
        panelLista.setLayout(panelListaLayout);
        panelListaLayout.setHorizontalGroup(
            panelListaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelListaLayout.createSequentialGroup()
                .addGroup(panelListaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(panelListaLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jSeparator2))
                    .addGroup(panelListaLayout.createSequentialGroup()
                        .addGap(16, 16, 16)
                        .addComponent(jLabel2)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
            .addComponent(scroll)
        );
        panelListaLayout.setVerticalGroup(
            panelListaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelListaLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel2)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 153, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addComponent(panelHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(panelLista, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jpDatosCuentaCorriente, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(panelHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpDatosCuentaCorriente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(panelLista, 0, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void actualizarAcciones() {
        boolean seleccionada = tableCCClientes.getSelectedRow() >= 0 && !jpDatosCuentaCorriente.isVisible();
        btnEditar.setEnabled(seleccionada);
        btnEliminar.setEnabled(seleccionada && permitirCambiarEstado);
    }

    private void configurarFormulario() {
        jpDatosCuentaCorriente.removeAll();
        jpDatosCuentaCorriente.setLayout(new MigLayout("insets 8 10 0 10, fillx, wrap", "[grow,fill]"));
        EstiloHibrido.tituloPrincipal(lbDatosCuenta);
        jpDatosCuentaCorriente.add(lbDatosCuenta, "gapbottom 10");
        JPanel clientePanel = new JPanel(new MigLayout("insets 14, fillx", "[grow,fill][]"));
        JLabel tituloTitular = new JLabel("Titular");
        EstiloHibrido.titulos(tituloTitular);
        clientePanel.add(tituloTitular, "span, wrap");
        clientePanel.add(new JLabel("Cliente: *"), "span, wrap");
        titular.setEditable(false);
        clientePanel.add(titular, "w 0:180, h 34px!");
        clientePanel.add(buscarCliente, "h 34px!");
        buscarCliente.addActionListener(e -> abrirSelectorCliente());
        jpDatosCuentaCorriente.add(clientePanel, "gapbottom 8");

        JPanel condiciones = new JPanel(new MigLayout("insets 14, fillx",
                "[grow,fill][grow,fill][grow,fill]"));
        JLabel tituloCondiciones = new JLabel("Condiciones de la cuenta");
        EstiloHibrido.titulos(tituloCondiciones);
        condiciones.add(tituloCondiciones, "span, wrap");
        condiciones.add(new JLabel("Saldo inicial:"));
        condiciones.add(new JLabel("Límite de crédito: *"));
        condiciones.add(new JLabel("Estado: *"), "wrap");
        txtSaldoInicial.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT, "$ 0,00");
        txtLimiteDeCredito.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent evento) {
                SwingUtilities.invokeLater(() -> {
                    if (txtLimiteDeCredito.hasFocus()) txtLimiteDeCredito.selectAll();
                });
            }
        });
        configurarFormatoMonto(txtSaldoInicial);
        configurarFormatoMonto(txtLimiteDeCredito);
        condiciones.add(txtSaldoInicial, "h 34px!");
        condiciones.add(txtLimiteDeCredito, "h 34px!");
        condiciones.add(jcbEstado, "h 34px!");
        jpDatosCuentaCorriente.add(condiciones);
        clientePanel.putClientProperty("FlatLaf.styleClass", "tarjeta");
        condiciones.putClientProperty("FlatLaf.styleClass", "tarjeta");
        clientePanel.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        condiciones.setBorder(javax.swing.BorderFactory.createEmptyBorder());

        JPanel acciones = new JPanel(new MigLayout("insets 0", "[][]"));
        acciones.setOpaque(false);
        acciones.add(btnCancelar, "h 34px!");
        acciones.add(btnGuardar, "h 34px!");
        JPanel filaAcciones = new JPanel(new BorderLayout());
        filaAcciones.setOpaque(false);
        filaAcciones.add(acciones, BorderLayout.EAST);
        jpDatosCuentaCorriente.add(filaAcciones);
    }

    private void configurarFormatoMonto(javax.swing.JTextField campo) {
        var documento = (javax.swing.text.AbstractDocument) campo.getDocument();
        documento.setDocumentFilter(new javax.swing.text.DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String texto,
                    javax.swing.text.AttributeSet atributos) throws javax.swing.text.BadLocationException {
                replace(fb, offset, 0, texto, atributos);
            }

            @Override
            public void remove(FilterBypass fb, int offset, int longitud)
                    throws javax.swing.text.BadLocationException {
                replace(fb, offset, longitud, "", null);
            }

            @Override
            public void replace(FilterBypass fb, int offset, int longitud, String texto,
                    javax.swing.text.AttributeSet atributos) throws javax.swing.text.BadLocationException {
                String actual = fb.getDocument().getText(0, fb.getDocument().getLength());
                String insercion = texto == null ? "" : texto;
                if (insercion.equals(".") || insercion.matches("[0-9]+[.][0-9]{1,2}")) {
                    insercion = insercion.replace('.', ',');
                }
                // Al borrar un punto de miles, borrar el dígito contiguo en la dirección de edición.
                if (insercion.isEmpty() && longitud == 1 && actual.charAt(offset) == '.') {
                    if (campo.getCaretPosition() > offset) offset = Math.max(0, offset - 1);
                    longitud = Math.min(longitud + 1, actual.length() - offset);
                }
                String izquierda = normalizarSaldo(actual.substring(0, offset) + insercion);
                String importe = izquierda + normalizarSaldo(actual.substring(offset + longitud));
                if (!importe.matches("[0-9]*(,[0-9]{0,2})?")) return;
                String formato = "";
                if (!importe.isEmpty()) {
                    int coma = importe.indexOf(',');
                    String entero = coma < 0 ? importe : importe.substring(0, coma);
                    formato = "$ " + entero.replaceAll("(?<=\\d)(?=(\\d{3})+$)", ".")
                            + (coma < 0 ? "" : importe.substring(coma));
                }
                fb.replace(0, actual.length(), formato, atributos);
                int cursor = formato.isEmpty() ? 0 : 2;
                int pendientes = izquierda.length();
                while (cursor < formato.length() && pendientes > 0) {
                    if (formato.charAt(cursor++) != '.') pendientes--;
                }
                campo.setCaretPosition(cursor);
            }
        });
        campo.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent evento) {
                String importe = normalizarSaldo(campo.getText());
                if (importe.equals(",")) {
                    campo.setText("");
                } else if (!importe.isEmpty()) {
                    campo.setText(MoneyUtil.formatPesos(new BigDecimal(importe.replace(',', '.'))));
                }
            }
        });
    }

    private String normalizarSaldo(String texto) {
        return texto.replaceAll("[.$\\s\\p{Z}]", "");
    }

    private void abrirSelectorCliente() {
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Buscar cliente", Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel contenido = new JPanel(new MigLayout("insets 14, fill, wrap", "[grow,fill]", "[][grow][]"));
        JTextField filtro = new JTextField();
        filtro.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT, "Nombre, apellido o DNI");
        contenido.add(filtro, "h 34px!");
        DefaultTableModel modelo = new DefaultTableModel(new Object[]{"Nombre", "Apellido", "DNI", "Teléfono"}, 0) {
            @Override public boolean isCellEditable(int fila, int columna) { return false; }
        };
        JTable tabla = new JTable(modelo);
        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tabla.setDefaultRenderer(Object.class, new TableGradientCell(-1));
        EstiloHibrido.tablaClientes(tabla, -1);
        contenido.add(new JScrollPane(tabla), "w 700:700:850, h 310:310:420, grow");
        PaginacionTablas paginas = new PaginacionTablas(tabla, filtro, 8, 0, 1, 2);
        paginas.activarBusquedaPorPrefijo();
        paginas.preservarRenderizadoresPersonalizados();
        filtro.setLayout(new BorderLayout());
        filtro.add(paginas.getBotonLimpiar(), BorderLayout.EAST);

        JLabel estado = new JLabel("Cargando clientes…");
        JPanel pie = new JPanel(new MigLayout("insets 0, fillx", "[grow][][grow][][]"));
        JButton cancelar = new JButton("Cancelar");
        JButton seleccionar = new JButton("Seleccionar");
        EstiloHibrido.botonesSecundarios(cancelar);
        EstiloHibrido.botonesPrimarios(seleccionar);
        seleccionar.setEnabled(false);
        pie.add(estado);
        pie.add(paginas.getControles());
        pie.add(new JLabel());
        pie.add(cancelar, "h 34px!");
        pie.add(seleccionar, "h 34px!");
        contenido.add(pie);

        List<Cliente> resultados = new ArrayList<>();
        tabla.getSelectionModel().addListSelectionListener(e -> seleccionar.setEnabled(tabla.getSelectedRow() >= 0));
        cancelar.addActionListener(e -> dialogo.dispose());
        seleccionar.addActionListener(e -> {
            int fila = tabla.getSelectedRow();
            if (fila < 0) return;
            cliente = resultados.get(tabla.convertRowIndexToModel(fila));
            titular.setText(cliente.getPersona().getNombre() + " " + cliente.getPersona().getApellido());
            dialogo.dispose();
        });
        tabla.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && tabla.rowAtPoint(e.getPoint()) >= 0) seleccionar.doClick();
            }
        });
        dialogo.setContentPane(contenido);
        dialogo.getRootPane().setDefaultButton(seleccionar);
        dialogo.pack();
        dialogo.setLocationRelativeTo(this);
        new SwingWorker<List<Cliente>, Void>() {
            @Override protected List<Cliente> doInBackground() {
                return operarClientes.buscarClientesSinCuentaCorriente();
            }
            @Override protected void done() {
                if (!dialogo.isDisplayable()) return;
                try {
                    List<Cliente> clientes = get();
                    if (clientes == null) {
                        estado.setText("No se pudieron cargar los clientes.");
                        return;
                    }
                    for (Cliente candidato : clientes) {
                        if (!candidato.isActivo()) continue;
                        var persona = candidato.getPersona();
                        resultados.add(candidato);
                        modelo.addRow(new Object[]{persona.getNombre(), persona.getApellido(),
                            persona.getDni(), persona.getTelefono()});
                    }
                    estado.setText(resultados.isEmpty() ? "No hay clientes disponibles." : "");
                    paginas.actualizar();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException ex) {
                    estado.setText("No se pudieron cargar los clientes.");
                }
            }
        }.execute();
        dialogo.setVisible(true);
    }

    private void btnEliminarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEliminarActionPerformed
        // Desactivar/reactivar es una operación administrativa, no ELIMINAR.
        // No depender de la clave heredada ELIMINAR del mapa de permisos.
        veterinaria.entidad.Usuario actual = sesion != null ? sesion.getUsuario() : null;
        if (actual == null || actual.getRol() == null
                || !("Administrador".equalsIgnoreCase(actual.getRol().getNombreRol())
                || Integer.valueOf(1).equals(actual.getRol().getIdRol()))) {
            JOptionPane.showMessageDialog(this,
                    "Solo el Administrador puede desactivar o reactivar cuentas corrientes.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            return;
        }
        cambiarEstadoCuentaSeleccionada();
    }//GEN-LAST:event_btnEliminarActionPerformed

    private void btnEditarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEditarActionPerformed
        jcbCliente.setEnabled(false);
        txtSaldoInicial.setEnabled(false);
        txtLimiteDeCredito.setEnabled(true);
        jcbEstado.setEnabled(false);
        veterinaria.entidad.Usuario usuarioActual = sesion != null ? sesion.getUsuario() : null;
        if (usuarioActual == null || usuarioActual.getRol() == null
                || !("Administrador".equalsIgnoreCase(usuarioActual.getRol().getNombreRol())
                || Integer.valueOf(1).equals(usuarioActual.getRol().getIdRol()))) {
            JOptionPane.showMessageDialog(this,
                    "Solo un usuario con rol Administrador puede modificar el límite de crédito.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String perm = "FormGestionCuentasCorrientes.EDITAR";
        if (sesion != null && sesion.puede(perm)) {
            if (editarCuentaCorrienteSeleccionada()){
                Application.actualizarEstadoUsuario("EditandoCuentaCorriente");
                lbDatosCuenta.setText("Editar límite de crédito");
                btnGuardar.setText("Guardar cambios");
                buscarCliente.setEnabled(false);
                panelHeader.setVisible(false);
                jpDatosCuentaCorriente.setVisible(true);
                panelLista.setVisible(false);
                btnNuevo.setEnabled(false);
                btnEditar.setEnabled(false);
                btnEliminar.setEnabled(false);
            }
        } else {
            JOptionPane.showMessageDialog(
                    null,
                    "No tienes permisos suficientes para editar cuentas corrientes.",
                    "Acceso restringido",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }//GEN-LAST:event_btnEditarActionPerformed

    private void btnNuevoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnNuevoActionPerformed
        Application.actualizarEstadoUsuario("CreandoCuentaCorriente");
        lbDatosCuenta.setText("Nueva cuenta corriente");
        btnGuardar.setText("Crear cuenta");
        panelHeader.setVisible(false);
        buscarCliente.setEnabled(true);
        titular.setText("");
        cliente = new Cliente();
        txtSaldoInicial.setEnabled(true);
        jcbEstado.setSelectedIndex(0);
        jpDatosCuentaCorriente.setVisible(true);
        panelLista.setVisible(false);
        txtSaldoInicial.setText("");
        txtLimiteDeCredito.setEnabled(true);
        jcbEstado.setEnabled(true);
        txtLimiteDeCredito.setText("$ 100.000,00");
        
        btnNuevo.setEnabled(false);
        btnEditar.setEnabled(false);
        btnEliminar.setEnabled(false);
    }//GEN-LAST:event_btnNuevoActionPerformed

    private void btnGuardarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnGuardarActionPerformed
        if(validarDatosCuentaCorriente()){
            // Confirmación explícita (Sí/No) + resumen antes de crear/editar
            if (!confirmarGuardarCuentaCorriente()) {
                return;
            }

            try {
                persistirCuentaCorriente();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(),
                        "No se pudo guardar la cuenta", JOptionPane.WARNING_MESSAGE);
                return;
            }
            limpiarCamposFormulario();
            jpDatosCuentaCorriente.setVisible(false);
            panelLista.setVisible(true);
            panelHeader.setVisible(true);
            btnNuevo.setEnabled(true);
            actualizarAcciones();
            cargarCuentasCorrientesEnTablaAsync();
        }
    }//GEN-LAST:event_btnGuardarActionPerformed

    private void btnCancelarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarActionPerformed
        limpiarCamposFormulario();
        cargarCuentasCorrientesEnTablaAsync();
        jpDatosCuentaCorriente.setVisible(false);
        panelLista.setVisible(true);
        panelHeader.setVisible(true);
        btnNuevo.setEnabled(true);
        actualizarAcciones();
    }//GEN-LAST:event_btnCancelarActionPerformed

    private void limpiarCamposFormulario() {
        titular.setText("");
        cliente = new Cliente();
        txtSaldoInicial.setText("");
        txtLimiteDeCredito.setText("");
        jcbEstado.setSelectedIndex(0);
    }

    private void cambiarEstadoCuentaSeleccionada() {
        // Aceptar tanto la selección de fila como la casilla de selección.
        int fila = tableCCClientes.getSelectedRow();
        if (fila < 0) {
            for (int i = 0; i < tableCCClientes.getRowCount(); i++) {
                if (Boolean.TRUE.equals(tableCCClientes.getValueAt(i, 0))) {
                    fila = i;
                    break;
                }
            }
        }
        if (fila < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione una cuenta corriente.");
            return;
        }
        Integer id = (Integer) tableCCClientes.getValueAt(fila, 1);
        CuentaCorriente cc = operarCuentaCorriente.buscarCuentaCorrientePorId(id);
        boolean inactiva = "INACTIVO".equalsIgnoreCase(cc.getEstado())
                || "INACTIVA".equalsIgnoreCase(cc.getEstado())
                || MoraCuentaCorrienteService.SUSPENDIDA.equalsIgnoreCase(cc.getEstado());
        if (!inactiva) {
            try {
                BigDecimal saldoReal = new veterinaria.servicio.CuentaCorrienteService()
                        .recalcularSaldo(id);
                if (saldoReal.compareTo(BigDecimal.ZERO) != 0) {
                    JOptionPane.showMessageDialog(this,
                            "No se puede desactivar la cuenta porque su saldo es "
                            + (saldoReal.signum() < 0 ? "negativo" : "positivo")
                            + ". Solo se permite desactivar con saldo $ 0,00.",
                            "Desactivación no permitida", JOptionPane.WARNING_MESSAGE);
                    return;
                }
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(),
                        "No se pudo verificar el saldo", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        String accion = inactiva ? "reactivar" : "desactivar";
        if (JOptionPane.showConfirmDialog(this,
                "¿Querés " + accion + " la cuenta seleccionada?",
                "Confirmar " + accion, JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            boolean ok = inactiva
                    ? new veterinaria.servicio.CuentaCorrienteService().reactivarCuentaCorriente(id)
                    : new veterinaria.servicio.CuentaCorrienteService().desactivarCuentaCorriente(id);
            JOptionPane.showMessageDialog(this, ok
                    ? "Cuenta " + (inactiva ? "reactivada" : "desactivada") + " correctamente."
                    : "No se pudo cambiar el estado de la cuenta.");
            cargarCuentasCorrientesEnTablaAsync();
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Operación no permitida", JOptionPane.WARNING_MESSAGE);
        }
    }

    /** Resumen visual calculado con los saldos ya cargados, sin consultas adicionales. */
    private void actualizarResumenCuentas(List<Object[]> filas) {
        int conDeuda = 0;
        int conSaldoAFavor = 0;
        for (Object[] fila : filas) {
            if (fila.length > 3 && fila[3] instanceof BigDecimal) {
                int signo = ((BigDecimal) fila[3]).signum();
                if (signo < 0) {
                    conDeuda++;
                } else if (signo > 0) {
                    conSaldoAFavor++;
                }
            }
        }
        jLabel2.setText("Cuentas: " + filas.size()
                + "   |   Con deuda: " + conDeuda
                + "   |   Con saldo a favor: " + conSaldoAFavor);
        jLabel2.setToolTipText("Resumen de las cuentas cargadas, sin modificar los saldos");
    }

    /** Presentación uniforme; los estados persistidos no se modifican. */
    private String estadoVisibleCuenta(String estado) {
        if (estado == null) return "";
        if ("INACTIVO".equalsIgnoreCase(estado) || "INACTIVA".equalsIgnoreCase(estado)) {
            return "Inactiva";
        }
        if ("ACTIVO".equalsIgnoreCase(estado) || "ACTIVA".equalsIgnoreCase(estado)) {
            return "Activa";
        }
        return estado;
    }

    private void cargarCuentasCorrientesEnTablaAsync() {
        setBusy(true);
        new SwingWorker<List<Object[]>, Void>() {
            @Override
            protected List<Object[]> doInBackground() {
                List<CuentaCorriente> cuentasCorrientes = operarCuentaCorriente.buscarTodasLasCuentasCorrientes();
                ArrayList<Object[]> filas = new ArrayList<>();
                String filtro = (String) filtroEstado.getSelectedItem();
                MoraCuentaCorrienteService mora = new MoraCuentaCorrienteService();
                for (CuentaCorriente listada : cuentasCorrientes) {
                    CuentaCorriente cc = mora.revisarCuenta(listada.getIdCuentaCorriente(), java.time.LocalDate.now());
                    if (cc == null) continue;
                    boolean suspendida = MoraCuentaCorrienteService.SUSPENDIDA.equalsIgnoreCase(cc.getEstado());
                    boolean inactiva = "INACTIVO".equalsIgnoreCase(cc.getEstado())
                            || "INACTIVA".equalsIgnoreCase(cc.getEstado());
                    if (("Activas".equals(filtro) && (inactiva || suspendida))
                            || ("Suspendidas".equals(filtro) && !suspendida)
                            || ("Inactivas".equals(filtro) && !inactiva)) {
                        continue;
                    }
                    Cliente c = operarClientes.buscarPorId(cc.getCliente().getIdCliente());
                    Object nombreCliente = (c != null && c.getPersona() != null)
                            ? (c.getPersona().getNombre() + " " + c.getPersona().getApellido())
                            : "";
                    filas.add(new Object[]{
                        false,
                        cc.getIdCuentaCorriente(),
                        nombreCliente,
                        cc.getSaldoActual(),
                        cc.getLimiteCredito(),
                        cc.getFechaCreacion(),
                        cc.getUltimaEdicion(),
                        estadoVisibleCuenta(cc.getEstado()),
                    });
                }
                return filas;
            }

            @Override
            protected void done() {
                try {
                    List<Object[]> filas = get();
                    DefaultTableModel modelo = (DefaultTableModel) tableCCClientes.getModel();
                    modelo.setRowCount(0);
                    for (Object[] f : filas) {
                        modelo.addRow(f);
                    }
                    operarTabla.asegurarSeleccionUnica(tableCCClientes);
                    actualizarResumenCuentas(filas);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(FormGestionCuentasCorrientes.this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setBusy(false);
                }
            }
        }.execute();
    }
    
    private void cargarCuentasCorrientesEnTabla(){
        List<CuentaCorriente> cuentasCorrientes = operarCuentaCorriente.buscarTodasLasCuentasCorrientes();
        DefaultTableModel modelo = (DefaultTableModel) tableCCClientes.getModel();
        modelo.setRowCount(0);

        for (CuentaCorriente cuentaCorrienteBucle : cuentasCorrientes) {
            Cliente cliente = operarClientes.buscarPorId(cuentaCorrienteBucle.getCliente().getIdCliente());
            Object nombreCliente = cliente.getPersona().getNombre() + " " + cliente.getPersona().getApellido();
            Object[] fila = new Object[]{
                false,
                cuentaCorrienteBucle.getIdCuentaCorriente(),
                nombreCliente,
                cuentaCorrienteBucle.getSaldoActual(),
                cuentaCorrienteBucle.getLimiteCredito(), // ✅ NUEVO: columna "Limite"
                cuentaCorrienteBucle.getFechaCreacion(),
                cuentaCorrienteBucle.getUltimaEdicion(),
                estadoVisibleCuenta(cuentaCorrienteBucle.getEstado()),
            };
            modelo.addRow(fila);
        }
        operarTabla.asegurarSeleccionUnica(tableCCClientes);        
    }

    private boolean validarDatosCuentaCorriente(){
        if (cliente == null || cliente.getIdCliente() == null) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un cliente!");
            return false;
        }
        if (txtLimiteDeCredito.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Debe ingresar un limite de crédito!");
            return false;
        }

        BigDecimal saldoInicial;
        BigDecimal limiteCredito;
        try {
            saldoInicial = leerSaldoInicial();
            limiteCredito = parsearMonto(txtLimiteDeCredito.getText(), "límite de crédito");
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Dato inválido", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        if (saldoInicial.compareTo(BigDecimal.ZERO) < 0) {
            JOptionPane.showMessageDialog(this, "El saldo inicial no puede ser negativo.");
            return false;
        }
        if (limiteCredito.compareTo(BigDecimal.ZERO) < 0) {
            JOptionPane.showMessageDialog(this, "El límite de crédito no puede ser negativo.");
            return false;
        }

        if (!"EditandoCuentaCorriente".equals(Application.consultarEstadoUsuario())
                && jcbEstado.getSelectedIndex() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar el estado de Cuenta Corriente!");
            return false;
        }
        return true;          
    }

    private BigDecimal leerSaldoInicial() {
        String entrada = txtSaldoInicial.getText();
        return entrada.isBlank() || normalizarSaldo(entrada).equals(",")
                ? BigDecimal.ZERO : parsearMonto(entrada, "saldo inicial");
    }

    private BigDecimal parsearMonto(String valor, String nombreCampo) {
        String normalizado = valor == null ? "" : normalizarSaldo(valor).replace(',', '.');
        if (normalizado.isEmpty()) {
            throw new NumberFormatException("El campo " + nombreCampo + " no puede estar vacío.");
        }
        try {
            return new BigDecimal(normalizado);
        } catch (NumberFormatException ex) {
            throw new NumberFormatException("El campo " + nombreCampo + " debe contener un monto numérico válido.");
        }
    }

    private void persistirCuentaCorriente() {
        boolean creando = "CreandoCuentaCorriente".equals(Application.consultarEstadoUsuario());
        boolean editando = "EditandoCuentaCorriente".equals(Application.consultarEstadoUsuario());

        if (creando) {
            cuentaCorriente = new CuentaCorriente();
            cuentaCorriente.setFechaCreacion(LocalDate.now());
        }

        BigDecimal saldoInicial = leerSaldoInicial();
        BigDecimal limiteCredito = parsearMonto(txtLimiteDeCredito.getText(), "límite de crédito");

        // Datos que aplican tanto a crear como a editar
        cuentaCorriente.setCliente(cliente);
        cuentaCorriente.setSaldoInicial(saldoInicial);
        cuentaCorriente.setLimiteCredito(limiteCredito);
        cuentaCorriente.setUltimaEdicion(LocalDate.now());
        if (creando) {
            cuentaCorriente.setSaldoActual(saldoInicial);
            cuentaCorriente.setEstado(jcbEstado.getSelectedItem().toString());
        } // Al editar el límite, el estado persistido permanece intacto.

        // En edición NO tocar saldoActual ni fechaCreacion (se preservan)
        if (creando) {
            if (!operarCuentaCorriente.crearCuentaCorriente(cuentaCorriente)) {
                throw new IllegalStateException("Verificá que el cliente siga activo y no tenga una cuenta corriente.");
            }
            JOptionPane.showMessageDialog(this, "Cuenta corriente creada correctamente.");
        }

        if (editando) {
            try {
                operarCuentaCorriente.actualizarCuentaCorriente(cuentaCorriente);
                JOptionPane.showMessageDialog(this, "Cuenta Corriente editada exitosamente.");
            } catch (Exception ex) {
                Logger.getLogger(FormGestionCuentasCorrientes.class.getName()).log(Level.SEVERE, null, ex);
                throw (ex instanceof RuntimeException)
                        ? (RuntimeException) ex : new RuntimeException(ex);
            }
        }
    }

    /**
     * Muestra una confirmación Sí/No con resumen de datos.
     * Evita guardados involuntarios al crear o editar.
     */
    private boolean confirmarGuardarCuentaCorriente() {
        boolean creando = "CreandoCuentaCorriente".equals(Application.consultarEstadoUsuario());
        boolean editando = "EditandoCuentaCorriente".equals(Application.consultarEstadoUsuario());

        String accion = creando ? "CREAR" : (editando ? "EDITAR" : "GUARDAR");
        String titulo = creando ? "Confirmar creación" : (editando ? "Confirmar edición" : "Confirmar");

        String clienteTxt = titular.getText();
        String saldoInicialTxt = MoneyUtil.formatPesos(leerSaldoInicial());
        String limiteTxt = MoneyUtil.formatPesos(parsearMonto(txtLimiteDeCredito.getText(), "límite de crédito"));
        String estadoTxt = (jcbEstado.getSelectedItem() != null) ? jcbEstado.getSelectedItem().toString() : "";

        StringBuilder sb = new StringBuilder();
        sb.append("Estás por ").append(accion).append(" una Cuenta Corriente.\n\n");
        if (editando && cuentaCorriente != null && cuentaCorriente.getIdCuentaCorriente() != null) {
            sb.append("N° de cuenta: ").append(cuentaCorriente.getIdCuentaCorriente()).append("\n");
        }
        sb.append("Cliente: ").append(clienteTxt != null ? clienteTxt : "").append("\n");
        sb.append("Saldo inicial: ").append(saldoInicialTxt).append("\n");
        sb.append("Límite de crédito: ").append(limiteTxt).append("\n");
        sb.append("Estado: ").append(estadoTxt).append("\n\n");
        sb.append("¿Confirmás la operación?");

        Object[] opciones = new Object[]{"Sí", "No"};
        int r = JOptionPane.showOptionDialog(
                this,
                sb.toString(),
                titulo,
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                opciones,
                "No"
        );
        return r == 0; // 0 = "Sí"
    }
    
    private boolean editarCuentaCorrienteSeleccionada() {
        boolean bRetorno = false;
        int selectedRow = operarTabla.comprobarElementoSeleccionado(tableCCClientes);

        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this,
                    "Seleccioná una cuenta de la tabla para editarla.",
                    "Seleccionar cuenta", JOptionPane.INFORMATION_MESSAGE);
        }
        if (selectedRow != -1) {
            Integer cuentaSelec = (Integer) tableCCClientes.getValueAt(selectedRow, 1);

            cuentaCorriente = operarCuentaCorriente.buscarCuentaCorrientePorId(cuentaSelec);

            try {
                BigDecimal saldoReal = new veterinaria.servicio.CuentaCorrienteService()
                        .recalcularSaldo(cuentaSelec);
                if (saldoReal.signum() != 0) {
                    JOptionPane.showMessageDialog(this,
                            saldoReal.signum() < 0
                                    ? "No se puede editar la cuenta seleccionada porque posee deuda pendiente."
                                    : "No se puede editar la cuenta seleccionada porque tiene saldo a favor.",
                            "Edición no permitida", JOptionPane.WARNING_MESSAGE);
                    return false;
                }
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(),
                        "No se pudo verificar el saldo", JOptionPane.ERROR_MESSAGE);
                return false;
            }

            if (!"ACTIVO".equalsIgnoreCase(cuentaCorriente.getEstado())
                    && !"ACTIVA".equalsIgnoreCase(cuentaCorriente.getEstado())) {
                JOptionPane.showMessageDialog(this,
                        "Para editar el límite de crédito, primero debe reactivar la cuenta.",
                        "Edición no permitida", JOptionPane.WARNING_MESSAGE);
                return false;
            }

            cliente = operarClientes.buscarPorId(cuentaCorriente.getCliente().getIdCliente());
            titular.setText(cliente.getPersona().getNombre() + " " + cliente.getPersona().getApellido());
            txtSaldoInicial.setText(MoneyUtil.formatPesos(cuentaCorriente.getSaldoInicial()));
            txtLimiteDeCredito.setText(MoneyUtil.formatPesos(cuentaCorriente.getLimiteCredito()));
            jcbEstado.setSelectedItem(estadoVisibleCuenta(cuentaCorriente.getEstado()));

            bRetorno = true;
        }
        return bRetorno;
    }


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnCancelar;
    private javax.swing.JButton btnEditar;
    private javax.swing.JButton btnEliminar;
    private javax.swing.JButton btnGuardar;
    private javax.swing.JButton btnNuevo;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JComboBox<String> jcbCliente;
    private javax.swing.JComboBox<String> jcbEstado;
    private javax.swing.JPanel jpDatosCuentaCorriente;
    private javax.swing.JLabel lbBuscar;
    private javax.swing.JLabel lbCliente;
    private javax.swing.JLabel lbDatosCuenta;
    private javax.swing.JLabel lbEstado;
    private javax.swing.JLabel lbLimiteDeCredito;
    private javax.swing.JLabel lbSaldoInicial;
    private javax.swing.JLabel lbUsuarioBusqueda;
    private javax.swing.JPanel panelHeader;
    private javax.swing.JPanel panelLista;
    private javax.swing.JScrollPane scroll;
    private javax.swing.JTable tableCCClientes;
    private javax.swing.JTextField txtBusqueda;
    private javax.swing.JTextField txtLimiteDeCredito;
    private javax.swing.JTextField txtSaldoInicial;
    // End of variables declaration//GEN-END:variables
}
