
package veterinaria.vista;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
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

    private List<Map.Entry<Integer, String>> listaClientes = new ArrayList<>();
    private final ClienteControlador operarClientes = new ClienteControlador();
    private final CuentaCorrienteControlador operarCuentaCorriente = new CuentaCorrienteControlador();
    private final ManejoTablas operarTabla = new ManejoTablas();
    private CuentaCorriente cuentaCorriente = new CuentaCorriente();
    private Cliente cliente = new Cliente();
    private ManejoTablas operarTablas = new ManejoTablas();
    private final javax.swing.JComboBox<String> filtroEstado = new javax.swing.JComboBox<>(
            new String[]{"Todas", "Activas", "Inactivas", "Suspendidas"});
    private boolean listenerClienteInstalado = false;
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
        initListeners();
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
                int fila = tableCCClientes.getSelectedRow();
                if (fila >= 0) {
                    Object estado = tableCCClientes.getValueAt(fila, 7);
                    boolean inactiva = estado != null
                            && ("INACTIVO".equalsIgnoreCase(estado.toString())
                            || "INACTIVA".equalsIgnoreCase(estado.toString())
                            || MoraCuentaCorrienteService.SUSPENDIDA.equals(estado));
                    btnEliminar.setText(inactiva ? "Reactivar" : "Desactivar");
                }
            }
        });
        // Ubicar el selector junto al buscador existente, sin editar el bloque generado.
        // GroupLayout admite reemplazar el layout en tiempo de ejecución.
        panelHeader.removeAll();
        javax.swing.JPanel busqueda = new javax.swing.JPanel(new java.awt.BorderLayout(6, 3));
        busqueda.setOpaque(false);
        javax.swing.JLabel tituloBusqueda = new javax.swing.JLabel("BUSCAR CUENTA");
        tituloBusqueda.setFont(lbUsuarioBusqueda.getFont());
        busqueda.add(tituloBusqueda, java.awt.BorderLayout.NORTH);
        javax.swing.JPanel campo = new javax.swing.JPanel(new java.awt.BorderLayout(6, 0));
        campo.setOpaque(false);
        campo.add(lbBuscar, java.awt.BorderLayout.WEST);
        campo.add(txtBusqueda, java.awt.BorderLayout.CENTER);
        busqueda.add(campo, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel estado = new javax.swing.JPanel(new java.awt.BorderLayout(0, 3));
        estado.setOpaque(false);
        javax.swing.JLabel tituloEstado = new javax.swing.JLabel("Estado:");
        tituloEstado.setFont(tituloBusqueda.getFont());
        estado.add(tituloEstado, java.awt.BorderLayout.NORTH);
        estado.add(filtroEstado, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel controles = new javax.swing.JPanel(
                new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 6, 0));
        controles.setOpaque(false);
        controles.add(btnNuevo);
        controles.add(btnEditar);
        controles.add(btnEliminar);

        javax.swing.JPanel filtros = new javax.swing.JPanel(new java.awt.FlowLayout(
                java.awt.FlowLayout.LEFT, 10, 4));
        filtros.setOpaque(false);
        busqueda.setPreferredSize(new java.awt.Dimension(300, 53));
        estado.setPreferredSize(new java.awt.Dimension(145, 53));
        filtros.add(busqueda);
        filtros.add(estado);

        panelHeader.setLayout(new java.awt.BorderLayout(8, 7));
        panelHeader.add(jLabel1, java.awt.BorderLayout.NORTH);
        javax.swing.JPanel centro = new javax.swing.JPanel(new java.awt.BorderLayout());
        centro.setOpaque(false);
        centro.add(jSeparator1, java.awt.BorderLayout.NORTH);
        centro.add(filtros, java.awt.BorderLayout.CENTER);
        centro.add(controles, java.awt.BorderLayout.EAST);
        panelHeader.add(centro, java.awt.BorderLayout.CENTER);
        // La opción debe estar disponible para el Administrador, incluso si
        // el mapeo heredado de ELIMINAR fue ocultado por PermisoUI.
        boolean puedeCambiarEstado = sesion != null
                && sesion.getUsuario() != null
                && sesion.getUsuario().getRol() != null
                && ("Administrador".equalsIgnoreCase(sesion.getUsuario().getRol().getNombreRol())
                || Integer.valueOf(1).equals(sesion.getUsuario().getRol().getIdRol()));
        btnEliminar.setVisible(puedeCambiarEstado);
        btnEliminar.setEnabled(puedeCambiarEstado);
        panelHeader.revalidate();
        panelHeader.repaint();
    }

    /** Saldos numéricos, sin descripciones dentro de las celdas. */
    private void configurarPresentacionSaldos() {
        tableCCClientes.getColumnModel().getColumn(3).setHeaderValue("Saldo");
        tableCCClientes.getColumnModel().getColumn(3).setPreferredWidth(135);
        javax.swing.table.DefaultTableCellRenderer monedaRenderer =
                new javax.swing.table.DefaultTableCellRenderer() {
            private final java.text.NumberFormat moneda = java.text.NumberFormat.getCurrencyInstance(
                    new java.util.Locale("es", "AR"));
            @Override
            public java.awt.Component getTableCellRendererComponent(javax.swing.JTable tabla,
                    Object valor, boolean seleccionado, boolean foco, int fila, int columna) {
                super.getTableCellRendererComponent(tabla, valor, seleccionado, foco, fila, columna);
                setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
                if (valor instanceof BigDecimal) {
                    BigDecimal importe = (BigDecimal) valor;
                    setText((importe.signum() > 0 ? "+" : importe.signum() < 0 ? "−" : "")
                            + moneda.format(importe.abs()));
                }
                return this;
            }
        };
        tableCCClientes.getColumnModel().getColumn(3).setCellRenderer(monedaRenderer);
        javax.swing.table.DefaultTableCellRenderer limiteRenderer =
                new javax.swing.table.DefaultTableCellRenderer() {
            private final java.text.NumberFormat moneda = java.text.NumberFormat.getCurrencyInstance(
                    new java.util.Locale("es", "AR"));
            @Override
            public java.awt.Component getTableCellRendererComponent(javax.swing.JTable tabla,
                    Object valor, boolean seleccionado, boolean foco, int fila, int columna) {
                super.getTableCellRendererComponent(tabla, valor, seleccionado, foco, fila, columna);
                setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
                if (valor instanceof BigDecimal) {
                    setText(moneda.format((BigDecimal) valor));
                }
                return this;
            }
        };
        tableCCClientes.getColumnModel().getColumn(4).setCellRenderer(limiteRenderer);
        tableCCClientes.getColumnModel().getColumn(4).setPreferredWidth(130);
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
                    cargarComboClientesTodosAsync();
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
        tableCCClientes = new veterinaria.vista.table.AutoTable();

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
        tableCCClientes.setMinimumSize(new java.awt.Dimension(848, 220));
        tableCCClientes.setPreferredSize(new java.awt.Dimension(848, 220));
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
                .addComponent(panelLista, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void initListeners(){
        List<Integer> columnasObjetivo = Arrays.asList(1, 2, 3, 6, 7);
        operarTablas.aplicarFiltroYResaltado(tableCCClientes, txtBusqueda, columnasObjetivo);   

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
        jpDatosCuentaCorriente.setVisible(true);
        panelLista.setVisible(false);
        txtSaldoInicial.setText("0");
        txtLimiteDeCredito.setEnabled(true);
        jcbEstado.setEnabled(true);
        txtLimiteDeCredito.setText("100000");
        cargarComboClientesParaCrearCC();
        
        btnNuevo.setEnabled(false);
        btnEditar.setEnabled(false);
        btnEliminar.setEnabled(false);
    }//GEN-LAST:event_btnNuevoActionPerformed

    private void btnGuardarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnGuardarActionPerformed
        if(validarDatosCuentaCorriente()){
            // Confirmación explícita (Sí/No) + resumen antes de crear/editar
            if (!confirmarGuardarCuentaCorriente()) {
                Application.actualizarEstadoUsuario("Operación cancelada");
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
            btnNuevo.setEnabled(true);
            btnEditar.setEnabled(true);
            btnEliminar.setEnabled(true);
            cargarComboClientesTodosAsync();
            cargarCuentasCorrientesEnTablaAsync();
        }
    }//GEN-LAST:event_btnGuardarActionPerformed

    private void btnCancelarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarActionPerformed
        limpiarCamposFormulario();
        cargarComboClientesTodosAsync();
        cargarCuentasCorrientesEnTablaAsync();
        jpDatosCuentaCorriente.setVisible(false);
        panelLista.setVisible(true);
        btnNuevo.setEnabled(true);
        btnEditar.setEnabled(true);
        btnEliminar.setEnabled(true);
    }//GEN-LAST:event_btnCancelarActionPerformed

    private void cargarCombosBoxs(){
        List<Cliente> clientes = operarClientes.buscarTodosLosClientes();
        if(jcbEstado.getSelectedIndex() == -1 ){
            jcbEstado.addItem("Seleccione un estado:");
            jcbEstado.addItem("Activa");
            jcbEstado.addItem("Inactiva");
        }
        for (Cliente clienteBucle : clientes) {
            Integer idCliente = clienteBucle.getIdCliente();
            String nombreCliente = clienteBucle.getPersona().getNombre() + " " + clienteBucle.getPersona().getApellido();
            listaClientes.add(new AbstractMap.SimpleEntry<>(idCliente, nombreCliente));
        }
        for (Map.Entry<Integer, String> entry : listaClientes) {
            jcbCliente.addItem(entry.getValue());
        }
        jcbCliente.addActionListener(e -> enClienteSeleccionado());
    }

    private void enClienteSeleccionado(){
        String pacienteSelec = (String) jcbCliente.getSelectedItem();
        cliente = new Cliente();
        
        if (pacienteSelec != null && pacienteSelec != "Seleccionar Cliente:" ) {
            for (Map.Entry<Integer, String> entry : listaClientes) {
                if (entry.getValue().equals(pacienteSelec)) {
                    cliente = operarClientes.buscarPorId(entry.getKey());
                    break;
                }
            }
        }
    }
    
    private void limpiarCamposFormulario(){
        txtSaldoInicial.setText("");
        txtLimiteDeCredito.setText("");
        jcbEstado.removeAllItems();
        jcbCliente.removeAllItems();
        txtBusqueda.setText("");
        cargarCombosBoxs();        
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
        if (jcbCliente.getSelectedIndex() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un cliente!");
            return false;
        }
        if (txtSaldoInicial.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "El saldo inicial no puede estar vacío.");
            return false;
        }
        if (txtLimiteDeCredito.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Debe ingresar un limite de crédito!");
            return false;
        }

        BigDecimal saldoInicial;
        BigDecimal limiteCredito;
        try {
            saldoInicial = parsearMonto(txtSaldoInicial.getText(), "saldo inicial");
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

    private BigDecimal parsearMonto(String valor, String nombreCampo) {
        String normalizado = valor != null ? valor.trim().replace(" ", "").replace(",", ".") : "";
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
            // Al crear: saldo actual inicia en 0 (según tu lógica actual)
            cuentaCorriente.setSaldoActual(new BigDecimal(0));
        }

        BigDecimal saldoInicial = parsearMonto(txtSaldoInicial.getText(), "saldo inicial");
        BigDecimal limiteCredito = parsearMonto(txtLimiteDeCredito.getText(), "límite de crédito");

        // Datos que aplican tanto a crear como a editar
        cuentaCorriente.setCliente(cliente);
        cuentaCorriente.setSaldoInicial(saldoInicial);
        cuentaCorriente.setLimiteCredito(limiteCredito);
        cuentaCorriente.setUltimaEdicion(LocalDate.now());
        if (creando) {
            cuentaCorriente.setEstado(jcbEstado.getSelectedItem().toString());
        } // Al editar el límite, el estado persistido permanece intacto.

        // En edición NO tocar saldoActual ni fechaCreacion (se preservan)
        if (creando) {
            try {
                if (operarCuentaCorriente.crearCuentaCorriente(cuentaCorriente)) {
                    JOptionPane.showMessageDialog(this, "Cuenta Corriente creada exitosamente.");
                } else {
                    JOptionPane.showMessageDialog(this, "Error al guardar una Cuenta Corriente!");
                }
            } catch (Exception ex) {
                Logger.getLogger(FormGestionCuentasCorrientes.class.getName()).log(Level.SEVERE, null, ex);
            }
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

        String clienteTxt = (String) jcbCliente.getSelectedItem();
        String saldoInicialTxt = txtSaldoInicial.getText() != null ? txtSaldoInicial.getText().trim() : "";
        String limiteTxt = txtLimiteDeCredito.getText() != null ? txtLimiteDeCredito.getText().trim() : "";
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

            Integer idCliente = cuentaCorriente.getCliente().getIdCliente();

            // Seleccionar el cliente en el combo por ID (no por texto)
            int idx = -1;
            for (int i = 0; i < listaClientes.size(); i++) {
                if (listaClientes.get(i).getKey().equals(idCliente)) {
                    idx = i;
                    break;
                }
            }

            if (idx >= 0) {
                jcbCliente.setSelectedIndex(idx + 1); // +1 por "Seleccionar Cliente:"
            } else {
                jcbCliente.setSelectedIndex(0);
            }

            // En edición, conviene bloquear el cliente (no debería cambiarse)
            jcbCliente.setEnabled(false);

            txtSaldoInicial.setText(String.valueOf(cuentaCorriente.getSaldoInicial()));
            txtLimiteDeCredito.setText(String.valueOf(cuentaCorriente.getLimiteCredito()));
            jcbEstado.setSelectedItem(estadoVisibleCuenta(cuentaCorriente.getEstado()));

            bRetorno = true;
        }
        return bRetorno;
    }


    private void cargarComboClientesParaCrearCC() {
        // SOLO clientes sin CC
        List<Cliente> clientes = operarClientes.buscarClientesSinCuentaCorriente();
        recargarComboClientes(clientes);
    }

    private void cargarComboClientesTodos() {
        // Para edición/listado (si lo necesitás)
        List<Cliente> clientes = operarClientes.buscarTodosLosClientes();
        recargarComboClientes(clientes);
    }

    private void cargarComboClientesTodosAsync() {
        setBusy(true);
        new SwingWorker<List<Cliente>, Void>() {
            @Override
            protected List<Cliente> doInBackground() {
                return operarClientes.buscarTodosLosClientes();
            }

            @Override
            protected void done() {
                try {
                    recargarComboClientes(get());
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(FormGestionCuentasCorrientes.this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    private void recargarComboClientes(List<Cliente> clientes) {
        listaClientes.clear();
        jcbCliente.removeAllItems();
        jcbCliente.addItem("Seleccionar Cliente:");

        for (Cliente c : clientes) {
            Integer id = c.getIdCliente();
            String nombre = c.getPersona().getNombre() + " " + c.getPersona().getApellido();
            listaClientes.add(new AbstractMap.SimpleEntry<>(id, nombre));
            jcbCliente.addItem(nombre);
        }

        if (!listenerClienteInstalado) {
            jcbCliente.addActionListener(e -> enClienteSeleccionado());
            listenerClienteInstalado = true;
        }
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
