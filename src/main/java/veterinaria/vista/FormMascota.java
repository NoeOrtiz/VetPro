package veterinaria.vista;

import veterinaria.vista.application.form.FichaDialog;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import net.miginfocom.swing.MigLayout;
import veterinaria.util.ui.EstiloHibrido;
import javax.swing.SwingUtilities;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableModel;
import veterinaria.controlador.ClienteControlador;
import veterinaria.controlador.MascotaControlador;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.Mascota;
import veterinaria.entidad.Rol;
import veterinaria.entidad.util.ClienteItem;
import veterinaria.util.ManejoTablas;
import veterinaria.util.SesionUsuario;
import veterinaria.util.Validaciones;
import veterinaria.vista.application.Application;
import veterinaria.util.PermisoUI;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteService;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.ReporteSelectorUtil;

public class FormMascota extends javax.swing.JPanel implements veterinaria.util.ui.ConfiguracionEditable {
    private final veterinaria.util.ui.ProteccionBorrador proteccionBorrador=new veterinaria.util.ui.ProteccionBorrador();
    @Override public void iniciarSeguimientoBorrador(){proteccionBorrador.observar(panelDatos);}
    @Override public boolean confirmarSalidaBorrador(){return !proteccionBorrador.hayCambios()||veterinaria.util.ui.ConfiguracionEditable.confirmar(this);}


    private veterinaria.util.PaginacionTablas paginacionMascotas;
    private final javax.swing.JPanel panelPaginacionMascotas =
            new javax.swing.JPanel(new java.awt.BorderLayout());

    private final ClienteControlador operandoCliente = new ClienteControlador();
    private final MascotaControlador operandoMascota = new MascotaControlador();
    private final Validaciones validar = new Validaciones();
    private ManejoTablas operarTablas = new ManejoTablas();
    private Mascota mascota = new Mascota();
    private SesionUsuario sesion = Application.getSesionUsuario();
    private Rol rol = (sesion != null) ? sesion.getRol() : null;

    // Valores originales (para confirmar edición y mostrar cambios)
    private String originalNombre;
    private String originalSexo;
    private String originalRaza;
    private String originalEspecie;
    private String originalCastrado;
    private LocalDate originalFechaNacimiento;
    private String originalTamaño;
    private String originalPeso;
    private Integer originalIdCliente;

    // Flags / cache para no duplicar listeners ni recargar datos innecesariamente
    private boolean combosInicializados = false;
    private boolean listenersInicializados = false;
    private final Map<Integer, Cliente> cacheClientesPorId = new HashMap<>();
    private final Map<Integer, String> motivosBajaListado = new HashMap<>();

    public FormMascota() {
        initComponents();
        veterinaria.util.ui.EstiloHibrido.superficies(panelDatos, jpListaPacientes);
        veterinaria.util.ui.EstiloHibrido.tituloPrincipal(jLabel1);
        PermisoUI.aplicar(this);
        cargarDatosComboBoxes();
        List<Integer> columnasObjetivo = Arrays.asList(2, 3, 4, 5, 6, 7, 9, 10, 11);
        // La búsqueda y la paginación comparten un único filtro global.
        paginacionMascotas = new veterinaria.util.PaginacionTablas(
                tableMascotas, txtBusqueda, 15, new int[]{2, 6, 7}, new int[]{2, 6, 7});
        paginacionMascotas.activarBusquedaPorPrefijo();
        panelPaginacionMascotas.add(paginacionMascotas.getControles(), java.awt.BorderLayout.CENTER);
        // Reutilizar el ajuste de AutoTable, sin anchos fijos por formulario.
        // JTable distribuye el ancho disponible entre las columnas visibles.
        tableMascotas.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_ALL_COLUMNS);
        if (tableMascotas instanceof veterinaria.vista.table.AutoTable) {
            ((veterinaria.vista.table.AutoTable) tableMascotas).setAjustarAnchoAutomaticamente(true);
            ((veterinaria.vista.table.AutoTable) tableMascotas).setIgnorarActualizacionesCheckbox(true);
        }
        tableMascotas.setAutoCreateColumnsFromModel(false);
        tableMascotas.getColumnModel().getColumn(9).setHeaderValue("Fecha de Nac.");
        tableMascotas.getTableHeader().repaint();
        for (int indice : new int[]{8, 9, 10, 11}) {
            javax.swing.table.TableColumn col = tableMascotas.getColumnModel().getColumn(indice);
            col.setMinWidth(0); col.setMaxWidth(0); col.setPreferredWidth(0); col.setWidth(0);
        }
        // Unificar el degradado desde la columna Seleccionar (checkbox).
        tableMascotas.getColumnModel().getColumn(0).setCellRenderer(
                new veterinaria.vista.table.TableGradientCheckBoxRenderer());
        scroll.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setMinimumSize(new java.awt.Dimension(0, 0));
        jpListaPacientes.setMinimumSize(new java.awt.Dimension(0, 0));
        setMinimumSize(new java.awt.Dimension(0, 0));
        panelDatos.setVisible(false);

        // -------------------- Impresión PDF (patrón similar a FormHospitalizaciones / FormUsuario) --------------------
        btnImprimir.setVisible(false); // solo visible si hay un registro seleccionado
        btnImprimir.setEnabled(true);
        // El botón ya tiene su ActionListener generado por NetBeans.

        btnImprimirLista.setVisible(true);
        btnImprimirLista.setEnabled(true);
        btnImprimirLista.addActionListener(e -> imprimirListaMascotas());

        // Visibilidad del botón Imprimir según selección (checkbox col 0)
        tableMascotas.getModel().addTableModelListener(e -> {
            if (e.getType() == TableModelEvent.UPDATE && (e.getColumn() == 0 || e.getColumn() == TableModelEvent.ALL_COLUMNS)) {
                tableMascotas.repaint();
                SwingUtilities.invokeLater(this::actualizarBotonImprimir);
            }
        });

        tableMascotas.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                manejarClickTablaMascotas(evt);
            }
        });

        configurarBarraAccionesMascota();
        organizarEditorMascota();
        cargarDatosTablaMascota();
        SwingUtilities.invokeLater(() -> paginacionMascotas.activarTamanoAdaptable());
        btnEliminar.setText("Desactivar");
        SwingUtilities.invokeLater(this::actualizarBotonImprimir);
    }

    /** Selecciona la fila desde cualquier celda y respeta el editor del checkbox. */
    private void manejarClickTablaMascotas(java.awt.event.MouseEvent evt) {
        if (!SwingUtilities.isLeftMouseButton(evt)) return;
        int filaVista = tableMascotas.rowAtPoint(evt.getPoint());
        int columnaVista = tableMascotas.columnAtPoint(evt.getPoint());
        if (filaVista < 0 || columnaVista < 0) return;

        int filaModelo = tableMascotas.convertRowIndexToModel(filaVista);
        if (tableMascotas.convertColumnIndexToModel(columnaVista) == 0) {
            SwingUtilities.invokeLater(() -> sincronizarSeleccionMascota(filaModelo, false));
        } else {
            sincronizarSeleccionMascota(filaModelo, true);
        }
    }

    private void sincronizarSeleccionMascota(int filaSeleccionada, boolean marcar) {
        javax.swing.table.TableModel modelo = tableMascotas.getModel();
        if (filaSeleccionada >= modelo.getRowCount()) return;
        for (int fila = 0; fila < modelo.getRowCount(); fila++) {
            if (fila != filaSeleccionada && Boolean.TRUE.equals(modelo.getValueAt(fila, 0))) {
                modelo.setValueAt(false, fila, 0);
            }
        }
        if (marcar) modelo.setValueAt(true, filaSeleccionada, 0);
        tableMascotas.repaint();
        actualizarBotonImprimir();
    }

    private void cargarDatosComboBoxes() {
        // 1) Inicializar combos fijos una sola vez (NetBeans-safe)
        if (!combosInicializados) {
            jcbEspecie.removeAllItems();
            jcbSexo.removeAllItems();
            jcbTamaño.removeAllItems();

            jcbEspecie.addItem("Seleccionar");
            jcbEspecie.addItem("Perro");
            jcbEspecie.addItem("Gato");
            jcbEspecie.addItem("Ave");

            jcbSexo.addItem("Seleccionar");
            jcbSexo.addItem("Macho");
            jcbSexo.addItem("Hembra");

            jcbTamaño.addItem("Seleccionar");
            jcbTamaño.addItem("Pequeño");
            jcbTamaño.addItem("Mediano");
            jcbTamaño.addItem("Grande");

            combosInicializados = true;
        }

        // 2) Cargar clientes al combo (con cache) sin repetir llamadas innecesarias
        cargarClientesEnCombo();

        // 3) Listeners: agregar una sola vez para evitar duplicación
        if (!listenersInicializados) {
            jcbDueño.addActionListener(e -> onDueñoSeleccionado(mascota));
            operarTablas.asegurarSeleccionUnica(tableMascotas);
            listenersInicializados = true;
        }
    }

    /**
     * Carga clientes en el combo Dueño. - Mantiene cache por id para evitar
     * consultas repetidas (onDueñoSeleccionado/persistir). - No agrega
     * listeners (se hace una sola vez).
     */
    private void cargarClientesEnCombo() {
        try {
            // Si ya hay items, no recargamos (optimización)
            if (jcbDueño.getItemCount() > 0) {
                Object first = jcbDueño.getItemAt(0);
                if (first instanceof ClienteItem && ((ClienteItem) first).getIdCliente() == 0) {
                    return;
                }
            }

            cacheClientesPorId.clear();
            List<Cliente> listaClientes = operandoCliente.buscarClientesActivos();

            jcbDueño.removeAllItems();
            jcbDueño.addItem(new ClienteItem(0, "Seleccionar"));

            for (Cliente cliente : listaClientes) {
                if (cliente == null) {
                    continue;
                }
                Integer id = cliente.getIdCliente();
                if (id == null) {
                    continue;
                }
                cacheClientesPorId.put(id, cliente);

                String apellido = (cliente.getPersona() != null && cliente.getPersona().getApellido() != null)
                        ? cliente.getPersona().getApellido() : "";
                String nombre = (cliente.getPersona() != null && cliente.getPersona().getNombre() != null)
                        ? cliente.getPersona().getNombre() : "";
                String nombreApellido = (apellido + " " + nombre).trim();
                if (nombreApellido.isEmpty()) {
                    nombreApellido = "Cliente " + id;
                }
                jcbDueño.addItem(new ClienteItem(id, nombreApellido));
            }
        } catch (Exception ex) {
            Logger.getLogger(FormMascota.class.getName()).log(Level.SEVERE, null, ex);
            jcbDueño.removeAllItems();
            jcbDueño.addItem(new ClienteItem(0, "Seleccionar"));
            JOptionPane.showMessageDialog(this,
                    "No se pudo cargar la lista de dueños (clientes).\n" + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        btnGroup = new javax.swing.ButtonGroup();
        panelHadear = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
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
        panelDatos = new javax.swing.JPanel();
        jLabel2 = new javax.swing.JLabel();
        lbNombre = new javax.swing.JLabel();
        txtNombre = new javax.swing.JTextField();
        lbSexo = new javax.swing.JLabel();
        lbRaza = new javax.swing.JLabel();
        txtRaza = new javax.swing.JTextField();
        lbFechaNacimiento = new javax.swing.JLabel();
        lbEspecie = new javax.swing.JLabel();
        jcbEspecie = new javax.swing.JComboBox<>();
        lbDueño = new javax.swing.JLabel();
        jcbDueño = new javax.swing.JComboBox<>();
        jcbSexo = new javax.swing.JComboBox<>();
        rbtnSi = new javax.swing.JRadioButton();
        rbtnNo = new javax.swing.JRadioButton();
        txtCastrado = new javax.swing.JLabel();
        btnGuardar = new javax.swing.JButton();
        jDateFechaNacimiento = new com.toedter.calendar.JDateChooser();
        btnCancelar = new javax.swing.JButton();
        btnLimpiar = new javax.swing.JButton();
        lbTamaño = new javax.swing.JLabel();
        txtPeso = new javax.swing.JTextField();
        lbPeso = new javax.swing.JLabel();
        jcbTamaño = new javax.swing.JComboBox<>();
        jpListaPacientes = new javax.swing.JPanel();
        lbListaDePacientes = new javax.swing.JLabel();
        jSeparator3 = new javax.swing.JSeparator();
        scroll = new javax.swing.JScrollPane();
        tableMascotas = new veterinaria.vista.table.AutoTable();
        btnImprimirLista = new javax.swing.JButton();

        jLabel1.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel1.setText("Gestión de mascotas");

        javax.swing.GroupLayout panelHadearLayout = new javax.swing.GroupLayout(panelHadear);
        panelHadear.setLayout(panelHadearLayout);
        panelHadearLayout.setHorizontalGroup(
            panelHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelHadearLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(panelHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator1)
                    .addGroup(panelHadearLayout.createSequentialGroup()
                        .addComponent(jLabel1)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        panelHadearLayout.setVerticalGroup(
            panelHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelHadearLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        lbUsuarioBusqueda.setText("BUSCAR PACIENTE");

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

        javax.swing.GroupLayout panelBotonesLayout = new javax.swing.GroupLayout(panelBotones);
        panelBotones.setLayout(panelBotonesLayout);
        panelBotonesLayout.setHorizontalGroup(
            panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelBotonesLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(panelBotonesLayout.createSequentialGroup()
                        .addComponent(jSeparator2)
                        .addContainerGap())
                    .addGroup(panelBotonesLayout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addComponent(lbBuscar)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, 239, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 292, Short.MAX_VALUE)
                        .addComponent(btnNuevo, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnEditar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnEliminar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(10, 10, 10))
                    .addGroup(panelBotonesLayout.createSequentialGroup()
                        .addComponent(lbUsuarioBusqueda)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnImprimir, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(10, 10, 10))))
        );
        panelBotonesLayout.setVerticalGroup(
            panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelBotonesLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lbUsuarioBusqueda)
                    .addComponent(btnImprimir, javax.swing.GroupLayout.Alignment.TRAILING))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(panelBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addComponent(btnNuevo)
                        .addComponent(btnEditar)
                        .addComponent(btnEliminar))
                    .addComponent(lbBuscar))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(28, 28, 28))
        );

        jLabel2.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel2.setText("Datos de la mascota");

        lbNombre.setText("Nombre: *");

        txtNombre.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyTyped(java.awt.event.KeyEvent evt) {
                txtNombreKeyTyped(evt);
            }
        });

        lbSexo.setText("Sexo:*");

        lbRaza.setText("Raza:*");

        lbFechaNacimiento.setText("Fecha de Nacimiento:*");

        lbEspecie.setText("Especie: *");

        lbDueño.setText("Dueño:*");

        btnGroup.add(rbtnSi);
        rbtnSi.setText("Si");

        btnGroup.add(rbtnNo);
        rbtnNo.setText("No");

        txtCastrado.setText("¿Está Castrado?");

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

        lbTamaño.setText("Tamaño: *");

        txtPeso.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                txtPesoActionPerformed(evt);
            }
        });

        lbPeso.setText("Peso(KG): *");

        javax.swing.GroupLayout panelDatosLayout = new javax.swing.GroupLayout(panelDatos);
        panelDatos.setLayout(panelDatosLayout);
        panelDatosLayout.setHorizontalGroup(
            panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelDatosLayout.createSequentialGroup()
                .addGap(17, 17, 17)
                .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel2)
                    .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                        .addGroup(panelDatosLayout.createSequentialGroup()
                            .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(lbNombre, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(txtNombre, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                            .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(jcbSexo, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addGroup(panelDatosLayout.createSequentialGroup()
                                    .addComponent(lbSexo)
                                    .addGap(0, 0, Short.MAX_VALUE)))
                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                            .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(lbRaza)
                                .addComponent(txtRaza, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                            .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(lbFechaNacimiento)
                                .addComponent(jDateFechaNacimiento, javax.swing.GroupLayout.PREFERRED_SIZE, 144, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                            .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(lbEspecie)
                                .addComponent(jcbEspecie, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGap(26, 26, 26))
                        .addGroup(panelDatosLayout.createSequentialGroup()
                            .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addGroup(panelDatosLayout.createSequentialGroup()
                                    .addComponent(lbDueño)
                                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, panelDatosLayout.createSequentialGroup()
                                    .addComponent(jcbDueño, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addGap(35, 35, 35)))
                            .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(txtCastrado)
                                .addGroup(panelDatosLayout.createSequentialGroup()
                                    .addComponent(rbtnSi)
                                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                    .addComponent(rbtnNo)))
                            .addGap(29, 29, 29)
                            .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addGroup(panelDatosLayout.createSequentialGroup()
                                    .addComponent(lbTamaño, javax.swing.GroupLayout.PREFERRED_SIZE, 67, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addGap(79, 79, 79)
                                    .addComponent(lbPeso, javax.swing.GroupLayout.PREFERRED_SIZE, 67, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGroup(panelDatosLayout.createSequentialGroup()
                                    .addComponent(jcbTamaño, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                    .addComponent(txtPeso, javax.swing.GroupLayout.PREFERRED_SIZE, 144, javax.swing.GroupLayout.PREFERRED_SIZE)))
                            .addGap(172, 172, 172))))
                .addContainerGap(52, Short.MAX_VALUE))
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, panelDatosLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(btnGuardar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnCancelar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnLimpiar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        panelDatosLayout.setVerticalGroup(
            panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelDatosLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel2)
                .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(panelDatosLayout.createSequentialGroup()
                        .addGap(7, 7, 7)
                        .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(panelDatosLayout.createSequentialGroup()
                                .addComponent(lbEspecie)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jcbEspecie, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(panelDatosLayout.createSequentialGroup()
                                .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                        .addComponent(lbRaza)
                                        .addComponent(lbFechaNacimiento))
                                    .addComponent(lbSexo))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                        .addComponent(jcbSexo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addComponent(txtRaza, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addComponent(jDateFechaNacimiento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                    .addGroup(panelDatosLayout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(lbNombre)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtNombre, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(panelDatosLayout.createSequentialGroup()
                        .addComponent(lbDueño)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbDueño, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(panelDatosLayout.createSequentialGroup()
                        .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(panelDatosLayout.createSequentialGroup()
                                .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lbTamaño)
                                    .addComponent(lbPeso))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jcbTamaño, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(txtPeso, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                            .addGroup(panelDatosLayout.createSequentialGroup()
                                .addGap(22, 22, 22)
                                .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(rbtnSi)
                                    .addComponent(rbtnNo)))
                            .addComponent(txtCastrado))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(panelDatosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(btnGuardar)
                            .addComponent(btnCancelar)
                            .addComponent(btnLimpiar))))
                .addContainerGap(9, Short.MAX_VALUE))
        );

        jcbSexo.getAccessibleContext().setAccessibleName("");

        lbListaDePacientes.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbListaDePacientes.setText("Lista de mascotas");

        scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableMascotas.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "ID", "Nombre", "Sexo", "Raza", "Edad", "Especie", "Dueño", "Castrado", "Fecha de Nacimiento", "Tamaño", "Peso(KG)", "Estado"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                true, false, false, false, false, false, false, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        // JTable debe tomar el tamaño del viewport, no un ancho fijo de 848px.
        // La altura la administra JScrollPane; una preferredSize fija genera
        // espacios vacíos y una barra horizontal que no corresponde.
        tableMascotas.setMinimumSize(new java.awt.Dimension(0, 0));
        tableMascotas.setPreferredScrollableViewportSize(new java.awt.Dimension(700, 300));
        tableMascotas.getTableHeader().setReorderingAllowed(false);
        scroll.setViewportView(tableMascotas);

        btnImprimirLista.setText("Imprimir listado");

        javax.swing.GroupLayout jpListaPacientesLayout = new javax.swing.GroupLayout(jpListaPacientes);
        jpListaPacientes.setLayout(jpListaPacientesLayout);
        jpListaPacientesLayout.setHorizontalGroup(
            jpListaPacientesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaPacientesLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpListaPacientesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(scroll)
                    .addComponent(panelPaginacionMascotas)
                    .addGroup(jpListaPacientesLayout.createSequentialGroup()
                        .addGroup(jpListaPacientesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator3, javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jpListaPacientesLayout.createSequentialGroup()
                                .addComponent(lbListaDePacientes)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 0, Short.MAX_VALUE)
                                .addComponent(btnImprimirLista)))
                        .addContainerGap())))
        );
        jpListaPacientesLayout.setVerticalGroup(
            jpListaPacientesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaPacientesLayout.createSequentialGroup()
                .addGroup(jpListaPacientesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbListaDePacientes)
                    .addComponent(btnImprimirLista))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 239, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(panelPaginacionMascotas, javax.swing.GroupLayout.PREFERRED_SIZE,
                        javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(panelHadear, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(panelBotones, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(panelDatos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                    .addComponent(jpListaPacientes, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(panelHadear, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(panelBotones, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(panelDatos, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpListaPacientes, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnNuevoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnNuevoActionPerformed
        Application.actualizarEstadoUsuario("CreandoMascota");
        jcbDueño.setEnabled(true);
        mascota = new Mascota();
        btnNuevo.setEnabled(false);
        btnEditar.setEnabled(false);
        btnEliminar.setEnabled(false);
        jpListaPacientes.setVisible(false);
        panelBotones.setVisible(false);
        mostrarEditorMascota("Nueva mascota", "Crear mascota");
    }//GEN-LAST:event_btnNuevoActionPerformed

    private void btnEditarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEditarActionPerformed
        String perm = "FormMascota.EDITAR";
        if (sesion != null && sesion.puede(perm)) {
            Application.actualizarEstadoUsuario("EditandoMascota");
            if (editarMascotaSeleccionada()) {
                btnNuevo.setEnabled(false);
                btnEditar.setEnabled(false);
                btnEliminar.setEnabled(false);
                mostrarEditorMascota("Editar mascota", "Guardar cambios");
                jpListaPacientes.setVisible(false);
                panelBotones.setVisible(false);
            } else {
                // Si no hay selección válida, permanecemos en modo lista.
                Application.actualizarEstadoUsuario("InicioFormularioMascota");
            }
        } else {
            JOptionPane.showMessageDialog(
                    null,
                    "No tienes permisos suficientes para editar mascotas.",
                    "Acceso restringido",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }//GEN-LAST:event_btnEditarActionPerformed

    private boolean esAdministradorMascota() {
        return sesion != null && sesion.getRol() != null
                && "Administrador".equalsIgnoreCase(sesion.getRol().getNombreRol());
    }

    private void solicitarReactivacionMascota(Mascota seleccionada) {
        String causa = "Fallecimiento".equalsIgnoreCase(
                seleccionada.getMotivoBaja() == null ? "" : seleccionada.getMotivoBaja().trim())
                ? "rectificación de fallecimiento" : "reactivación";
        javax.swing.JTextArea texto = new javax.swing.JTextArea(4, 30);
        texto.setLineWrap(true);
        texto.setWrapStyleWord(true);
        javax.swing.JComboBox<String> prioridad = new javax.swing.JComboBox<>(new String[]{"Normal", "Urgente"});
        javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.GridBagLayout());
        panel.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12));
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.gridx = 0; c.weightx = 1;
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.insets = new java.awt.Insets(0, 0, 8, 0);
        c.gridy = 0;
        panel.add(new javax.swing.JLabel("Solicitar " + causa + " de " + seleccionada.getNombre()), c);
        c.gridy = 1;
        panel.add(new javax.swing.JLabel("Prioridad"), c);
        c.gridy = 2;
        prioridad.setPreferredSize(new java.awt.Dimension(320, 30));
        panel.add(prioridad, c);
        c.gridy = 3;
        panel.add(new javax.swing.JLabel("Justificación obligatoria"), c);
        c.gridy = 4; c.insets = new java.awt.Insets(0, 0, 0, 0);
        javax.swing.JScrollPane area = new javax.swing.JScrollPane(texto);
        area.setPreferredSize(new java.awt.Dimension(320, 85));
        panel.add(area, c);
        int opcion = JOptionPane.showConfirmDialog(javax.swing.SwingUtilities.getWindowAncestor(this), panel,
                "Solicitud de " + causa, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opcion != JOptionPane.OK_OPTION) return;
        try {
            int id = new veterinaria.servicio.SolicitudReactivacionService().solicitar(
                    seleccionada.getIdMascota(), sesion.getUsuario().getIdUsuario(),
                    "Urgente".equals(prioridad.getSelectedItem()) ? "URGENTE" : "NORMAL",
                    texto.getText());
            JOptionPane.showMessageDialog(javax.swing.SwingUtilities.getWindowAncestor(this),
                    "Solicitud N.º " + id + " registrada correctamente.\n"
                    + "Ese número identifica su pedido de " + causa + ".\n\n"
                    + "La solicitud puede demorar hasta 24 horas; no es una espera obligatoria.\n"
                    + "Las urgencias deben informarse al responsable de la clínica.",
                    "Solicitud pendiente", JOptionPane.INFORMATION_MESSAGE);
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(javax.swing.SwingUtilities.getWindowAncestor(this), "No se pudo registrar la solicitud:\n" + ex.getMessage(),
                    "Solicitud no registrada", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void btnEliminarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEliminarActionPerformed
        int fila = operarTablas.comprobarElementoSeleccionado(tableMascotas);
        if (fila < 0) return;
        if (sesion == null || sesion.getUsuario() == null) {
            JOptionPane.showMessageDialog(this, "Inicie sesión para continuar.",
                    "Sesión requerida", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Mascota seleccionada = obtenerMascotaSeleccionadaDesdeTabla();
        if (seleccionada == null) return;
        boolean activar = !seleccionada.isActivo();
        if (!activar && (!esAdministradorMascota() || !sesion.puede("FormMascota.ELIMINAR"))) {
            JOptionPane.showMessageDialog(this,
                    "Solo el administrador autorizado puede desactivar mascotas.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (activar && !esAdministradorMascota()) {
            solicitarReactivacionMascota(seleccionada);
            return;
        }
        if (activar && seleccionada.getMotivoBaja() != null
                && "Fallecimiento".equalsIgnoreCase(seleccionada.getMotivoBaja().trim())) {
            solicitarReactivacionMascota(seleccionada);
            return;
        }
        if (activar && seleccionada.getCliente() != null && !seleccionada.getCliente().isActivo()) {
            JOptionPane.showMessageDialog(this,
                    "No se puede reactivar a " + seleccionada.getNombre() +
                    " porque su dueño está inactivo.\n" +
                    "Primero debe reactivar al cliente desde Gestión de Clientes.\n" +
                    "Luego podrá reactivar al paciente si fuera necesario.",
                    "Reactivación no permitida", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String accion = activar ? "reactivar" : "desactivar";
        int opcion = JOptionPane.showConfirmDialog(this,
                "¿Confirma que desea " + accion + " a " + seleccionada.getNombre()
                + "?\nEl registro y su historial se conservarán.",
                "Confirmar " + accion, JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (opcion != JOptionPane.YES_OPTION) return;
        String motivo = null;
        if (!activar) {
            Object[] motivos = {"Fallecimiento", "Adopción", "Traslado", "Otro"};
            Object elegido = JOptionPane.showInputDialog(this,
                    "Seleccione el motivo de baja de " + seleccionada.getNombre() + ":",
                    "Motivo de baja", JOptionPane.QUESTION_MESSAGE,
                    null, motivos, motivos[0]);
            if (elegido == null) return;
            motivo = elegido.toString();
            if ("Otro".equals(motivo)) {
                motivo = JOptionPane.showInputDialog(this, "Describa el motivo de baja:",
                        "Motivo de baja", JOptionPane.QUESTION_MESSAGE);
                if (motivo == null) return;
                motivo = motivo.trim();
                if (motivo.isEmpty() || motivo.length() > 255) {
                    JOptionPane.showMessageDialog(this,
                            "Ingrese un motivo de entre 1 y 255 caracteres.",
                            "Motivo obligatorio", JOptionPane.WARNING_MESSAGE);
                    return;
                }
            }
        }
        if (operandoMascota.cambiarEstadoMascota(seleccionada, activar, motivo)) {
            cargarDatosTablaMascota();
            SwingUtilities.invokeLater(this::actualizarBotonImprimir);
            JOptionPane.showMessageDialog(this,
                    "Mascota " + (activar ? "reactivada" : "desactivada") + " correctamente.");
        } else {
            JOptionPane.showMessageDialog(this, "No se pudo actualizar el estado.",
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }//GEN-LAST:event_btnEliminarActionPerformed

    private void btnImprimirActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnImprimirActionPerformed
        imprimirRegistroSeleccionado();
    }//GEN-LAST:event_btnImprimirActionPerformed

    private void txtNombreKeyTyped(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_txtNombreKeyTyped
        validar.validarSoloLetras(evt);
    }//GEN-LAST:event_txtNombreKeyTyped

    private void btnGuardarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnGuardarActionPerformed
        if (validarDatosMascota()) {
            // Confirmación SI/NO con resumen (patrón FormUsuario/FormCliente)
            if ("CreandoMascota".equals(Application.consultarEstadoUsuario())) {
                if (!confirmarCreacionMascota()) {
                    return;
                }
            }
            if ("EditandoMascota".equals(Application.consultarEstadoUsuario())) {
                if (!confirmarEdicionMascota()) {
                    return;
                }
            }

            persistirMascota();
            limpiarForm();
            jLabel1.setText("Gestión de mascotas");
            panelDatos.setVisible(false);
            jpListaPacientes.setVisible(true);
            panelBotones.setVisible(true);
            btnNuevo.setEnabled(true);
            btnEditar.setEnabled(true);
            btnEliminar.setEnabled(true);
            cargarDatosTablaMascota();
        }
    }//GEN-LAST:event_btnGuardarActionPerformed

    private void btnCancelarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarActionPerformed
        limpiarForm();
        jLabel1.setText("Gestión de mascotas");
        panelDatos.setVisible(false);
        jpListaPacientes.setVisible(true);
        panelBotones.setVisible(true);
        btnNuevo.setEnabled(true);
        btnEditar.setEnabled(true);
        btnEliminar.setEnabled(true);
        Application.actualizarEstadoUsuario("InicioFormularioMascota");
        SwingUtilities.invokeLater(this::actualizarBotonImprimir);
    }//GEN-LAST:event_btnCancelarActionPerformed

    private void btnLimpiarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLimpiarActionPerformed
        limpiarForm();
        txtNombre.requestFocusInWindow();
    }//GEN-LAST:event_btnLimpiarActionPerformed

    private void txtPesoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_txtPesoActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_txtPesoActionPerformed

    // Formato de visualización: sin ceros decimales innecesarios y con unidad.
    // El valor persistido en la entidad no se modifica.
    private static String formatearPesoTabla(Object peso) {
        if (peso == null) return "";
        try {
            java.math.BigDecimal valor = new java.math.BigDecimal(peso.toString().replace(',', '.'));
            return valor.stripTrailingZeros().toPlainString().replace('.', ',') + " kg";
        } catch (NumberFormatException ex) {
            return peso.toString() + " kg";
        }
    }

    private void cargarDatosTablaMascota() {
        List<Mascota> mascotas = operandoMascota.buscarTodasLasMascotas();
        // Cambiar de estado invalida siempre la selección y sus acciones.
        veterinaria.util.GestorSeleccionTabla.limpiar(tableMascotas);
        actualizarBotonImprimir();
        DefaultTableModel modelo = (DefaultTableModel) tableMascotas.getModel();
        modelo.setRowCount(0);
        motivosBajaListado.clear();

        for (Mascota mascota : mascotas) {
            if (filtroEstadoMascota != null) {
                String filtro = String.valueOf(filtroEstadoMascota.getSelectedItem());
                if ("Activos".equals(filtro) && !mascota.isActivo()) continue;
                if ("Inactivos".equals(filtro) && mascota.isActivo()) continue;
            }
            Cliente cliente = (mascota != null) ? mascota.getCliente() : null;
            String edad = calcularEdad(mascota.getFechaNacimiento());
            String nombreCliente = "(Sin dueño)";
            try {
                if (cliente != null && cliente.getPersona() != null) {
                    String nombre = (cliente.getPersona().getNombre() != null) ? cliente.getPersona().getNombre() : "";
                    String apellido = (cliente.getPersona().getApellido() != null) ? cliente.getPersona().getApellido() : "";
                    String tmp = (nombre + " " + apellido).trim();
                    if (!tmp.isEmpty()) {
                        nombreCliente = tmp;
                    } else if (cliente.getIdCliente() != null) {
                        nombreCliente = "Cliente " + cliente.getIdCliente();
                    }
                } else if (cliente != null && cliente.getIdCliente() != null) {
                    nombreCliente = "Cliente " + cliente.getIdCliente();
                }
            } catch (Exception ex) {
                veterinaria.util.AppLog.warn(FormMascota.class, "Excepción no fatal en UI", ex);
            }
            Object[] fila = new Object[]{
                false,
                mascota.getIdMascota(),
                mascota.getNombre(),
                mascota.getSexo(),
                mascota.getRaza(),
                edad,
                mascota.getEspecie(),
                nombreCliente,
                mascota.getCastrado(),
                mascota.getFechaNacimiento(),
                mascota.getTamano(),
                formatearPesoTabla(mascota.getPeso()),
                mascota.isActivo() ? "Activo" : "Inactivo"
            };
            motivosBajaListado.put(mascota.getIdMascota(), mascota.getMotivoBaja());
            modelo.addRow(fila);
        }
        tableMascotas.getColumnModel().getColumn(1).setMinWidth(0);
        tableMascotas.getColumnModel().getColumn(1).setMaxWidth(0);
        tableMascotas.getColumnModel().getColumn(1).setPreferredWidth(0);
        if (paginacionMascotas != null) {
            paginacionMascotas.actualizar();
        }
        // También después de reconstruir el modelo, sin esperar otro clic.
        actualizarBotonImprimir();

    }

    // -------------------- Impresión PDF --------------------

    private javax.swing.JButton verInfoMascota;
    private javax.swing.JButton cambiarDuenoMascota;
    private javax.swing.JComboBox<String> filtroEstadoMascota;

    private void configurarBarraAccionesMascota() {
        panelHadear.removeAll();
        panelHadear.setLayout(new java.awt.BorderLayout());
        panelHadear.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 2, 7, 2));
        panelHadear.add(jLabel1, java.awt.BorderLayout.NORTH);

        jpListaPacientes.removeAll();
        jpListaPacientes.setOpaque(false);
        panelPaginacionMascotas.setOpaque(false);
        jpListaPacientes.setLayout(new java.awt.BorderLayout(0, 10));
        jpListaPacientes.add(EstiloHibrido.tablaRedondeada(scroll), java.awt.BorderLayout.CENTER);
        jpListaPacientes.add(panelPaginacionMascotas, java.awt.BorderLayout.SOUTH);
        veterinaria.util.ui.EstiloHibrido.tablaClientes(tableMascotas, 12);

        panelBotones.removeAll();
        panelBotones.setLayout(new java.awt.BorderLayout(0, 9));
        javax.swing.JPanel superior = new javax.swing.JPanel(new java.awt.GridBagLayout());
        superior.setOpaque(false);
        lbUsuarioBusqueda.setText("Buscar mascota:");
        txtBusqueda.setPreferredSize(new java.awt.Dimension(415, 34));
        txtBusqueda.setMinimumSize(new java.awt.Dimension(80, 34));
        txtBusqueda.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT,
                "Nombre, especie o dueño");
        javax.swing.JButton limpiarBusqueda = new javax.swing.JButton("Limpiar");
        filtroEstadoMascota = new javax.swing.JComboBox<>(new String[]{"Todos", "Activos", "Inactivos"});
        filtroEstadoMascota.setSelectedItem("Activos");
        filtroEstadoMascota.setPreferredSize(new java.awt.Dimension(110, 34));
        filtroEstadoMascota.addActionListener(e -> cargarDatosTablaMascota());
        limpiarBusqueda.setToolTipText("Restablecer la vista inicial de mascotas activas");
        limpiarBusqueda.addActionListener(e -> {
            if (!"Activos".equals(filtroEstadoMascota.getSelectedItem())) {
                filtroEstadoMascota.setSelectedItem("Activos");
            }
            paginacionMascotas.limpiarBusqueda();
            scroll.getViewport().setViewPosition(new java.awt.Point());
        });

        java.awt.GridBagConstraints filtro = new java.awt.GridBagConstraints();
        filtro.gridy = 0;
        filtro.insets = new java.awt.Insets(0, 0, 0, 8);
        superior.add(lbUsuarioBusqueda, filtro);
        filtro.weightx = 1;
        filtro.fill = java.awt.GridBagConstraints.HORIZONTAL;
        superior.add(txtBusqueda, filtro);
        filtro.weightx = 0;
        filtro.fill = java.awt.GridBagConstraints.NONE;
        superior.add(limpiarBusqueda, filtro);
        superior.add(new javax.swing.JLabel("Estado:"), filtro);
        superior.add(filtroEstadoMascota, filtro);
        filtro.insets = new java.awt.Insets(0, 0, 0, 0);
        filtro.fill = java.awt.GridBagConstraints.VERTICAL;
        superior.add(btnNuevo, filtro);
        panelBotones.add(superior, java.awt.BorderLayout.NORTH);

        javax.swing.JPanel acciones = veterinaria.util.ui.EstiloHibrido.filaAcciones();
        verInfoMascota = new javax.swing.JButton("Ver ficha");
        verInfoMascota.addActionListener(e -> mostrarInfoMascota());
        cambiarDuenoMascota = new javax.swing.JButton("Cambiar dueño");
        cambiarDuenoMascota.addActionListener(e -> mostrarTransferenciaMascota());
        btnNuevo.setText("Nueva mascota");
        btnImprimir.setText("Imprimir ficha");
        btnImprimirLista.setText("Imprimir listado");
        veterinaria.util.ui.EstiloHibrido.botonesPrimarios(btnNuevo, btnGuardar);
        veterinaria.util.ui.EstiloHibrido.botonesSecundarios(
                btnEditar, verInfoMascota, cambiarDuenoMascota, btnImprimir, btnImprimirLista, btnCancelar);
        veterinaria.util.ui.EstiloHibrido.botonesPeligro(btnEliminar);
        veterinaria.util.ui.EstiloHibrido.botonesSutiles(limpiarBusqueda, btnLimpiar);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("nuevo_usuario.svg", btnNuevo);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("editar_usuario.svg", btnEditar);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("desactivar_usuario.svg", btnEliminar);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("ver_recibo.svg", verInfoMascota);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("imprimir_recibo.svg", btnImprimir, btnImprimirLista);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiarBusqueda, btnLimpiar);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("cancelar_usuario.svg", btnCancelar);
        veterinaria.util.ui.EstiloHibrido.iconosBoton("guardar_usuario.svg", btnGuardar);
        for (javax.swing.JButton boton : new javax.swing.JButton[]{
                verInfoMascota, btnEditar, btnEliminar, cambiarDuenoMascota,
                btnImprimir, btnImprimirLista}) {
            acciones.add(boton);
        }
        EstiloHibrido.alturaAcciones(btnNuevo, limpiarBusqueda, verInfoMascota, btnEditar, btnEliminar,
                cambiarDuenoMascota, btnImprimir, btnImprimirLista, btnGuardar, btnCancelar, btnLimpiar);
        panelBotones.add(acciones, java.awt.BorderLayout.SOUTH);
        panelBotones.revalidate();
        panelBotones.repaint();
    }

    private void organizarEditorMascota() {
        panelDatos.removeAll();
        panelDatos.setOpaque(false);
        panelDatos.setLayout(new MigLayout("insets 0, fillx, wrap 1, gapy 10", "[grow,fill]"));

        JPanel paciente = new JPanel(new MigLayout("insets 18, fillx, wrap 3, gap 12 8",
                "[grow,fill][grow,fill][grow,fill]"));
        paciente.putClientProperty("FlatLaf.styleClass", "tarjeta");
        jLabel2.setText("Datos de la mascota");
        paciente.add(jLabel2, "span, wrap, gapbottom 4");
        paciente.add(campoEditor(lbNombre, txtNombre));
        paciente.add(campoEditor(lbEspecie, jcbEspecie));
        paciente.add(campoEditor(lbRaza, txtRaza));
        paciente.add(campoEditor(lbSexo, jcbSexo));
        jDateFechaNacimiento.setDateFormatString("dd/MM/yyyy");
        paciente.add(campoEditor(lbFechaNacimiento, jDateFechaNacimiento));
        JPanel castracion = new JPanel(new MigLayout("insets 0, gapx 8", "[][]"));
        castracion.setOpaque(false);
        rbtnSi.setText("Sí");
        castracion.add(rbtnSi);
        castracion.add(rbtnNo);
        paciente.add(campoEditor(txtCastrado, castracion));
        paciente.add(campoEditor(lbTamaño, jcbTamaño));
        lbPeso.setText("Peso (kg): *");
        paciente.add(campoEditor(lbPeso, txtPeso));
        panelDatos.add(paciente);

        JPanel propietario = new JPanel(new MigLayout("insets 18, fillx, gapx 8",
                "[grow,fill][][]"));
        propietario.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel titulo = new JLabel("Vínculo con el dueño");
        titulo.setFont(jLabel2.getFont());
        propietario.add(titulo, "span, wrap, gapbottom 4");
        JTextField dueñoVisible = new JTextField();
        dueñoVisible.setEditable(false);
        dueñoVisible.putClientProperty("JTextField.placeholderText", "Seleccionar dueño");
        JButton buscar = new JButton("Buscar");
        JButton quitarDueño = new JButton("Quitar selección");
        EstiloHibrido.botonesPrimarios(buscar);
        EstiloHibrido.botonesSecundarios(quitarDueño);
        EstiloHibrido.alturaAcciones(buscar, quitarDueño);
        EstiloHibrido.iconosBoton("buscar.svg", buscar);
        com.formdev.flatlaf.extras.FlatSVGIcon lupa =
                (com.formdev.flatlaf.extras.FlatSVGIcon) buscar.getIcon();
        lupa.setColorFilter(new com.formdev.flatlaf.extras.FlatSVGIcon.ColorFilter(
                color -> new java.awt.Color(0, 0, 0, color.getAlpha())));
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", quitarDueño);
        Runnable mostrarDueño = () -> {
            ClienteItem dueño = (ClienteItem) jcbDueño.getSelectedItem();
            boolean seleccionado = dueño != null && dueño.getIdCliente() != 0;
            dueñoVisible.setText(seleccionado ? dueño.toString() : "");
            dueñoVisible.setToolTipText(jcbDueño.isEnabled() ? null
                    : "Para cambiar el propietario, utilice Cambiar dueño desde la lista.");
            buscar.setEnabled(jcbDueño.isEnabled());
            quitarDueño.setEnabled(jcbDueño.isEnabled() && seleccionado);
        };
        jcbDueño.addActionListener(e -> mostrarDueño.run());
        jcbDueño.addPropertyChangeListener("enabled", e -> mostrarDueño.run());
        buscar.addActionListener(e -> buscarDueñoEditor());
        quitarDueño.addActionListener(e -> jcbDueño.setSelectedIndex(0));
        mostrarDueño.run();
        propietario.add(campoEditor(lbDueño, dueñoVisible));
        propietario.add(buscar, "aligny bottom");
        propietario.add(quitarDueño, "aligny bottom");
        panelDatos.add(propietario);

        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(btnLimpiar);
        acciones.add(btnCancelar);
        acciones.add(btnGuardar);
        panelDatos.add(acciones);
    }

    private static JPanel campoEditor(JLabel etiqueta, JComponent control) {
        JPanel campo = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 3", "[grow,fill]"));
        campo.setOpaque(false);
        etiqueta.setLabelFor(control);
        campo.add(etiqueta);
        campo.add(control, "height 34!");
        return campo;
    }

    private void mostrarEditorMascota(String titulo, String accion) {
        jLabel1.setText(titulo);
        btnGuardar.setText(accion);
        EstiloHibrido.iconosBoton("Nueva mascota".equals(titulo)
                ? "nuevo_usuario.svg" : "guardar_usuario.svg", btnGuardar);
        panelDatos.setVisible(true);
        SwingUtilities.invokeLater(txtNombre::requestFocusInWindow);
    }

    private void buscarDueñoEditor() {
        if (!jcbDueño.isEnabled()) return;
        JTextField filtro = new JTextField();
        javax.swing.DefaultListModel<ClienteItem> resultados = new javax.swing.DefaultListModel<>();
        javax.swing.JList<ClienteItem> clientes = new javax.swing.JList<>(resultados);
        clientes.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        clientes.setVisibleRowCount(8);
        Runnable filtrar = () -> {
            String texto = filtro.getText().strip().toLowerCase(java.util.Locale.ROOT);
            resultados.clear();
            for (int indice = 1; indice < jcbDueño.getItemCount(); indice++) {
                ClienteItem cliente = jcbDueño.getItemAt(indice);
                if (cliente.toString().toLowerCase(java.util.Locale.ROOT).contains(texto)) {
                    resultados.addElement(cliente);
                }
            }
            if (!resultados.isEmpty()) clientes.setSelectedIndex(0);
        };
        filtro.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent evento) { filtrar.run(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent evento) { filtrar.run(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent evento) { filtrar.run(); }
        });
        filtrar.run();
        JPanel panel = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[320:380,grow,fill]"));
        JLabel etiqueta = new JLabel("Buscar por nombre o apellido");
        etiqueta.setLabelFor(filtro);
        panel.add(etiqueta);
        panel.add(filtro);
        panel.add(new javax.swing.JScrollPane(clientes));
        filtro.addAncestorListener(new javax.swing.event.AncestorListener() {
            @Override public void ancestorAdded(javax.swing.event.AncestorEvent evento) {
                SwingUtilities.invokeLater(filtro::requestFocusInWindow);
            }
            @Override public void ancestorRemoved(javax.swing.event.AncestorEvent evento) {}
            @Override public void ancestorMoved(javax.swing.event.AncestorEvent evento) {}
        });
        int opcion = JOptionPane.showConfirmDialog(this, panel, "Buscar dueño",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opcion == JOptionPane.OK_OPTION && clientes.getSelectedValue() != null) {
            jcbDueño.setSelectedItem(clientes.getSelectedValue());
        }
    }

    private void actualizarBotonImprimir() {
        boolean haySeleccion = (operarTablas.comprobarElementoSeleccionado(tableMascotas) != -1);
        btnImprimir.setVisible(haySeleccion && !panelDatos.isVisible());
        btnEditar.setVisible(haySeleccion && !panelDatos.isVisible());
        btnEliminar.setVisible(haySeleccion && !panelDatos.isVisible());
        if (verInfoMascota != null) verInfoMascota.setVisible(haySeleccion && !panelDatos.isVisible());
        if (cambiarDuenoMascota != null) cambiarDuenoMascota.setVisible(haySeleccion && !panelDatos.isVisible()
                && sesion != null && sesion.puede("FormMascota.EDITAR"));
        if (haySeleccion) {
            int fila = operarTablas.comprobarElementoSeleccionado(tableMascotas);
            boolean activo = "Activo".equals(String.valueOf(tableMascotas.getValueAt(fila, 12)));
            boolean fallecimiento = false;
            if (!activo) {
                String motivo = motivosBajaListado.get((Integer) tableMascotas.getValueAt(fila, 1));
                fallecimiento = motivo != null && "Fallecimiento".equalsIgnoreCase(motivo.trim());
            }
            btnEliminar.setText(activo ? "Desactivar" :
                    (esAdministradorMascota()
                        ? (fallecimiento ? "Rectificar baja" : "Reactivar")
                        : (fallecimiento ? "Solicitar rectificación" : "Solicitar reactivación")));
            btnEliminar.setVisible(!activo || (esAdministradorMascota()
                    && sesion != null && sesion.puede("FormMascota.ELIMINAR")));
        }
        btnNuevo.setEnabled(!haySeleccion && !panelDatos.isVisible());
    }

    private Mascota obtenerMascotaSeleccionadaDesdeTabla() {
        int row = operarTablas.comprobarElementoSeleccionado(tableMascotas);
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Seleccione una mascota en la tabla.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        try {
            Integer idMascota = (Integer) tableMascotas.getValueAt(row, 1);
            Mascota m = operandoMascota.buscarMascotaPorId(idMascota);
            if (m == null) {
                JOptionPane.showMessageDialog(this, "No se encontró la mascota seleccionada.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return null;
            }
            return m;
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo leer la mascota seleccionada.", "Error", JOptionPane.ERROR_MESSAGE);
            return null;
        }
    }

    private void mostrarInfoMascota() {
        Mascota m = obtenerMascotaSeleccionadaDesdeTabla();
        if (m == null) return;
        Cliente cliente = m.getCliente();
        String dueno = "Sin dueño";
        if (cliente != null && cliente.getPersona() != null) {
            dueno = String.valueOf(cliente.getPersona().getNombre()) + " "
                    + String.valueOf(cliente.getPersona().getApellido());
        }
        JPanel detalles = new JPanel(new java.awt.GridBagLayout());
        detalles.setOpaque(false);
        String[][] campos = {
            {"Motivo de baja", m.isActivo() ? "-" :
                (m.getMotivoBaja() != null && !m.getMotivoBaja().trim().isEmpty()
                    ? m.getMotivoBaja() : "-")},
            {"Especie", m.getEspecie()}, {"Raza", m.getRaza()},
            {"Sexo", m.getSexo()}, {"Dueño", dueno},
            {"Nacimiento", m.getFechaNacimiento() == null ? "-" : m.getFechaNacimiento().toString()},
            {"Castrado", m.getCastrado()}, {"Tamaño", m.getTamano()}, {"Peso (kg)", m.getPeso()}
        };
        for (int fila = 0; fila < campos.length; fila++) {
            FichaDialog.agregarCampo(detalles, fila, campos[fila][0], campos[fila][1]);
        }
        JPanel ficha = new JPanel(new java.awt.BorderLayout(0, 6));
        ficha.add(FichaDialog.tituloSeccion("DATOS DE LA MASCOTA"), java.awt.BorderLayout.NORTH);
        ficha.add(detalles, java.awt.BorderLayout.CENTER);
        JButton historial = new JButton("Historial de propietarios");
        EstiloHibrido.botonesSecundarios(historial);
        FichaDialog dialogo = new FichaDialog(SwingUtilities.getWindowAncestor(this), "Ficha de mascota",
                m.getNombre(), m.isActivo() ? "Activo" : "Inactivo", m.isActivo() ? "ok" : "error",
                ficha, 460, historial);
        historial.addActionListener(e -> {
            dialogo.dispose();
            mostrarHistorialPropietarios(m);
        });
        dialogo.setVisible(true);
    }

    private void mostrarHistorialPropietarios(Mascota m) {
        try {
            java.util.List<Object[]> registros =
                    new veterinaria.servicio.TransferenciaMascotaService().listarHistorial(m.getIdMascota());
            if (registros.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        "No hay transferencias de propietario registradas para " + m.getNombre() + ".",
                        "Historial de propietarios", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            javax.swing.table.DefaultTableModel modelo = new javax.swing.table.DefaultTableModel(
                    new Object[]{"Fecha", "Propietario anterior", "Propietario nuevo", "Motivo"}, 0) {
                @Override public boolean isCellEditable(int fila, int columna) { return false; }
            };
            java.time.format.DateTimeFormatter formato =
                    java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
            for (Object[] registro : registros) {
                String fecha = String.valueOf(registro[0]);
                if (registro[0] instanceof java.sql.Timestamp) {
                    fecha = ((java.sql.Timestamp) registro[0]).toLocalDateTime().format(formato);
                }
                modelo.addRow(new Object[]{
                    fecha,
                    nombreClienteHistorial(registro[1]),
                    nombreClienteHistorial(registro[2]),
                    registro[3] == null ? "-" : registro[3].toString()
                });
            }
            javax.swing.JTable tabla = new javax.swing.JTable(modelo);
            tabla.setRowHeight(Math.max(26, tabla.getRowHeight()));
            javax.swing.JScrollPane vista = new javax.swing.JScrollPane(tabla);
            vista.setPreferredSize(new java.awt.Dimension(760, 260));
            JOptionPane.showMessageDialog(this, vista,
                    "Historial de propietarios · " + m.getNombre(), JOptionPane.PLAIN_MESSAGE);
        } catch (RuntimeException ex) {
            Logger.getLogger(FormMascota.class.getName()).log(Level.SEVERE,
                    "No se pudo consultar el historial de propietarios", ex);
            JOptionPane.showMessageDialog(this,
                    "No se pudo consultar el historial de propietarios.\n"
                    + "Verifique que se haya ejecutado la migración SQL en veterinaria_prueba.",
                    "Historial no disponible", JOptionPane.WARNING_MESSAGE);
        }
    }

    private String nombreClienteHistorial(Object id) {
        if (!(id instanceof Number)) return "-";
        Cliente c = operandoCliente.buscarPorId(((Number) id).intValue());
        if (c == null || c.getPersona() == null) return "Cliente " + id;
        return (String.valueOf(c.getPersona().getApellido()) + " "
                + String.valueOf(c.getPersona().getNombre())).trim();
    }

    private java.awt.GridBagConstraints configurarFilaTransferencia(
            java.awt.GridBagConstraints base, int fila, int arriba, int abajo) {
        java.awt.GridBagConstraints c = (java.awt.GridBagConstraints) base.clone();
        c.gridy = fila;
        c.insets = new java.awt.Insets(arriba, 0, abajo, 0);
        return c;
    }

    private void mostrarTransferenciaMascota() {
        if (sesion == null || !sesion.puede("FormMascota.EDITAR")) {
            JOptionPane.showMessageDialog(this, "No tiene permisos para transferir pacientes.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Mascota seleccionada = obtenerMascotaSeleccionadaDesdeTabla();
        if (seleccionada == null) return;
        if (!seleccionada.isActivo()) {
            JOptionPane.showMessageDialog(this,
                    "El paciente está inactivo. No se puede transferir.",
                    "Transferencia no permitida", JOptionPane.WARNING_MESSAGE);
            return;
        }
        java.util.List<Cliente> clientes = operandoCliente.buscarClientesActivos();
        javax.swing.JComboBox<ClienteItem> nuevos = new javax.swing.JComboBox<>();
        nuevos.addItem(new ClienteItem(0, "Seleccionar"));
        for (Cliente c : clientes) {
            if (c.getIdCliente() == null || (seleccionada.getCliente() != null
                    && c.getIdCliente().equals(seleccionada.getCliente().getIdCliente()))) continue;
            String nombre = c.getPersona() == null ? "Cliente " + c.getIdCliente()
                    : String.valueOf(c.getPersona().getApellido()) + " "
                    + String.valueOf(c.getPersona().getNombre());
            nuevos.addItem(new ClienteItem(c.getIdCliente(), nombre.trim()));
        }
        javax.swing.JComboBox<String> motivos = new javax.swing.JComboBox<>(
                new String[]{"Adopción", "Transferencia entre refugios", "Cambio de responsable", "Otro"});
        javax.swing.JTextArea observaciones = new javax.swing.JTextArea(3, 25);
        observaciones.setLineWrap(true);
        observaciones.setWrapStyleWord(true);
        // Formulario compacto: conservar tema FlatLaf sin filas de altura uniforme.
        javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.GridBagLayout());
        panel.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 12, 8, 12));
        java.awt.GridBagConstraints pc = new java.awt.GridBagConstraints();
        pc.gridx = 0;
        pc.gridy = 0;
        pc.weightx = 1;
        pc.fill = java.awt.GridBagConstraints.HORIZONTAL;
        pc.anchor = java.awt.GridBagConstraints.WEST;
        pc.insets = new java.awt.Insets(0, 0, 8, 0);
        panel.add(new javax.swing.JLabel("Paciente: " + seleccionada.getNombre()), pc);
        Cliente actual = seleccionada.getCliente();
        panel.add(new javax.swing.JLabel("Dueño actual: " + (actual == null ? "-" :
                actual.getPersona() == null ? "Cliente " + actual.getIdCliente() :
                actual.getPersona().getApellido() + " " + actual.getPersona().getNombre())),
                configurarFilaTransferencia(pc, 1, 0, 14));
        panel.add(new javax.swing.JLabel("Nuevo propietario *"),
                configurarFilaTransferencia(pc, 2, 0, 4));
        nuevos.setPreferredSize(new java.awt.Dimension(320, 32));
        panel.add(nuevos, configurarFilaTransferencia(pc, 3, 0, 12));
        panel.add(new javax.swing.JLabel("Motivo *"),
                configurarFilaTransferencia(pc, 4, 0, 4));
        motivos.setPreferredSize(new java.awt.Dimension(320, 32));
        panel.add(motivos, configurarFilaTransferencia(pc, 5, 0, 12));
        panel.add(new javax.swing.JLabel("Observaciones"),
                configurarFilaTransferencia(pc, 6, 0, 4));
        javax.swing.JScrollPane areaObservaciones = new javax.swing.JScrollPane(observaciones);
        areaObservaciones.setPreferredSize(new java.awt.Dimension(320, 74));
        panel.add(areaObservaciones, configurarFilaTransferencia(pc, 7, 0, 0));
        int opcion = JOptionPane.showConfirmDialog(this, panel, "Cambiar propietario",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (opcion != JOptionPane.OK_OPTION) return;
        ClienteItem elegido = (ClienteItem) nuevos.getSelectedItem();
        if (elegido == null || elegido.getIdCliente() == null || elegido.getIdCliente() == 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un nuevo propietario activo.",
                    "Dato obligatorio", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String motivo = String.valueOf(motivos.getSelectedItem());
        if ("Otro".equals(motivo)) {
            motivo = JOptionPane.showInputDialog(this, "Indique el motivo (máximo 100 caracteres):");
            if (motivo == null) return;
        }
        if (motivo.isBlank() || motivo.length() > 100 || observaciones.getText().length() > 500) {
            JOptionPane.showMessageDialog(this, "Revise el motivo (1 a 100 caracteres) y "
                    + "las observaciones (máximo 500).", "Datos inválidos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirmar = JOptionPane.showConfirmDialog(this,
                "¿Confirma la transferencia de " + seleccionada.getNombre()
                        + "?\nSe conservará toda su historia clínica.",
                "Confirmar transferencia", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (confirmar != JOptionPane.YES_OPTION) return;
        try {
            Integer usuarioId = sesion.getUsuario() == null ? null : sesion.getUsuario().getIdUsuario();
            new veterinaria.servicio.TransferenciaMascotaService().transferir(
                    seleccionada.getIdMascota(), elegido.getIdCliente(), motivo,
                    observaciones.getText(), usuarioId);
            cargarDatosTablaMascota();
            cargarClientesEnCombo();
            JOptionPane.showMessageDialog(this, "Propietario actualizado. El historial del paciente se conserva.");
        } catch (RuntimeException ex) {
            Logger.getLogger(FormMascota.class.getName()).log(Level.SEVERE, "Transferencia fallida", ex);
            JOptionPane.showMessageDialog(this,
                    "No se realizó la transferencia.\n" + ex.getMessage()
                    + "\nVerifique que se haya ejecutado la migración SQL.",
                    "Transferencia no realizada", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void imprimirRegistroSeleccionado() {
        Mascota m = obtenerMascotaSeleccionadaDesdeTabla();
        if (m == null) {
            return;
        }

        ReporteSelectorUtil.Formato formato = ReporteSelectorUtil.solicitarFormatoCombo(this, "Configurar informe de mascota");
        if (formato == null) return;
        // 1. Armamos los parámetros para el reporte de la mascota
        ReporteRequest req = new ReporteRequest()
                .put("mascota", m)
                .put("FORMATO_REPORTE", formato)
                .put("emisor", Application.getNombreApellidoUsuarioLogeado());

        // 2. 🚀 MANDAMOS AL EJECUTOR: Corre con el Singleton en segundo plano y muestra la barra animada
        veterinaria.reportes.pdf.ReporteEjecutor.ejecutarConAviso(this, ReporteTipo.MASCOTA_REGISTRO, req);
    }

    private javax.swing.JTable crearTablaCompletaParaImpresion() {
        javax.swing.JTable copia = new javax.swing.JTable(tableMascotas.getModel());
        copia.setAutoCreateColumnsFromModel(false);
        javax.swing.table.TableColumn id = copia.getColumnModel().getColumn(1);
        id.setMinWidth(0);
        id.setMaxWidth(0);
        id.setPreferredWidth(0);
        copia.getColumnModel().getColumn(9).setHeaderValue("Fecha de Nac.");
        return copia;
    }

    private javax.swing.JTable crearTablaMascotasParaReporte() {
        // El reporte consulta todos los registros, independientemente del filtro
        // visual, la búsqueda y la página actualmente mostrada.
        javax.swing.table.DefaultTableModel modelo = new javax.swing.table.DefaultTableModel(
                new Object[]{"Seleccionar", "ID", "Nombre", "Sexo", "Raza", "Edad",
                    "Especie", "Dueño", "Castrado", "Fecha de Nacimiento",
                    "Tamaño", "Peso(KG)", "Estado"}, 0);
        for (Mascota mascota : operandoMascota.buscarTodasLasMascotas()) {
            Cliente cliente = (mascota != null) ? mascota.getCliente() : null;
            String edad = calcularEdad(mascota.getFechaNacimiento());
            String nombreCliente = "(Sin dueño)";
            try {
                if (cliente != null && cliente.getPersona() != null) {
                    String nombre = (cliente.getPersona().getNombre() != null) ? cliente.getPersona().getNombre() : "";
                    String apellido = (cliente.getPersona().getApellido() != null) ? cliente.getPersona().getApellido() : "";
                    String tmp = (nombre + " " + apellido).trim();
                    if (!tmp.isEmpty()) {
                        nombreCliente = tmp;
                    } else if (cliente.getIdCliente() != null) {
                        nombreCliente = "Cliente " + cliente.getIdCliente();
                    }
                } else if (cliente != null && cliente.getIdCliente() != null) {
                    nombreCliente = "Cliente " + cliente.getIdCliente();
                }
            } catch (Exception ex) {
                veterinaria.util.AppLog.warn(FormMascota.class, "Excepción no fatal en UI", ex);
            }
            Object[] fila = new Object[]{
                false,
                mascota.getIdMascota(),
                mascota.getNombre(),
                mascota.getSexo(),
                mascota.getRaza(),
                edad,
                mascota.getEspecie(),
                nombreCliente,
                mascota.getCastrado(),
                mascota.getFechaNacimiento(),
                mascota.getTamano(),
                formatearPesoTabla(mascota.getPeso()),
                mascota.isActivo() ? "Activo" : "Inactivo"
            };
            modelo.addRow(fila);
        }
        return new javax.swing.JTable(modelo);
    }

    private void imprimirListaMascotas() {
        javax.swing.JComboBox<String> alcance = new javax.swing.JComboBox<>(
                new String[]{"Todas las mascotas", "Solo activas", "Solo inactivas"});
        ReporteSelectorUtil.Configuracion configuracion = ReporteSelectorUtil.configurar(
                this, "Configurar informe de mascotas", "Mascotas a incluir:", alcance, true);
        if (configuracion == null) return;

        String filtro = configuracion.indiceAlcance() == 1 ? "ACTIVO"
                : configuracion.indiceAlcance() == 2 ? "INACTIVO" : "TODOS";
        ReporteSelectorUtil.Formato elegido = configuracion.formato();
        javax.swing.JTable tabla = crearTablaMascotasParaReporte();
        ReporteRequest req = new ReporteRequest()
                .put("tabla", tabla)
                .put("estadoFiltro", filtro)
                .put("FORMATO_REPORTE", elegido)
                .put("emisor", Application.getNombreApellidoUsuarioLogeado());
        veterinaria.reportes.pdf.ReporteEjecutor.ejecutarConAviso(this, ReporteTipo.MASCOTA_LISTADO, req);
    }

    private void persistirMascota() {
        mascota.setNombre(txtNombre.getText());
        mascota.setSexo(jcbSexo.getSelectedItem().toString());
        mascota.setRaza(txtRaza.getText());
        mascota.setEspecie(jcbEspecie.getSelectedItem().toString());
        String castrado = rbtnSi.isSelected() ? "Sí" : "No";
        mascota.setCastrado(castrado);
        mascota.setFechaNacimiento(jDateFechaNacimiento.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
        mascota.setTamano(jcbTamaño.getSelectedItem().toString());
        mascota.setPeso(normalizarPeso(txtPeso.getText()));

        // En edición el dueño se conserva. Las transferencias utilizan su circuito auditado.
        // Dueño: setear explícitamente desde el combo (no depender del ActionListener)
        try {
            ClienteItem item = (ClienteItem) jcbDueño.getSelectedItem();
            if (item != null && item.getIdCliente() != null && item.getIdCliente() != 0) {
                Cliente c = cacheClientesPorId.get(item.getIdCliente());
                if (c == null) {
                    c = operandoCliente.buscarPorId(item.getIdCliente());
                    if (c != null) {
                        cacheClientesPorId.put(item.getIdCliente(), c);
                    }
                }
                if ("CreandoMascota".equals(Application.consultarEstadoUsuario())) mascota.setCliente(c);
            }
        } catch (Exception ex) {
            veterinaria.util.AppLog.warn(FormMascota.class, "Excepción no fatal en UI", ex);
        }

        if ("CreandoMascota".equals(Application.consultarEstadoUsuario())) {
            try {
                operandoMascota.crearMascota(mascota);
                JOptionPane.showMessageDialog(this, "Mascota guardada exitosamente.");
            } catch (Exception ex) {
                Logger.getLogger(FormMascota.class.getName()).log(Level.SEVERE, null, ex);
                JOptionPane.showMessageDialog(this,
                        "No se pudo guardar la mascota.\n" + ex.getMessage(),
                        "Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        }
        if ("EditandoMascota".equals(Application.consultarEstadoUsuario())) {
            try {
                operandoMascota.actualizarMascota(mascota);
                JOptionPane.showMessageDialog(this, "Mascota actualizada exitosamente.");
            } catch (Exception ex) {
                Logger.getLogger(FormMascota.class.getName()).log(Level.SEVERE, null, ex);
                JOptionPane.showMessageDialog(this,
                        "No se pudo actualizar la mascota.\n" + ex.getMessage(),
                        "Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onDueñoSeleccionado(Mascota mascota) {
        ClienteItem dueñoSeleccionado = (ClienteItem) jcbDueño.getSelectedItem();  // Obtenemos ClienteItem seleccionado

        if (dueñoSeleccionado != null && dueñoSeleccionado.getIdCliente() != 0) {  // Validamos que no sea la opción "Seleccionar"
            Cliente cliente = cacheClientesPorId.get(dueñoSeleccionado.getIdCliente());
            if (cliente == null) {
                cliente = operandoCliente.buscarPorId(dueñoSeleccionado.getIdCliente());
                if (cliente != null) {
                    cacheClientesPorId.put(dueñoSeleccionado.getIdCliente(), cliente);
                }
            }
            mascota.setCliente(cliente);
        }
    }

    private void seleccionarClienteCbDueño(Integer idCliente) {
        // Recorremos los items en cbDueño para encontrar el idCliente correcto
        for (int i = 0; i < jcbDueño.getItemCount(); i++) {
            ClienteItem item = (ClienteItem) jcbDueño.getItemAt(i);
            if (item.getIdCliente().equals(idCliente)) {
                jcbDueño.setSelectedIndex(i);  // Seleccionamos el índice correspondiente
                break;
            }
        }
    }

    private boolean editarMascotaSeleccionada() {
        int selectedRow = operarTablas.comprobarElementoSeleccionado(tableMascotas);
        boolean bRetorno = false;
        Cliente cliente = new Cliente();

        if (selectedRow != -1) {
            var idMascotaSelec = (Integer) tableMascotas.getValueAt(selectedRow, 1);
            mascota = operandoMascota.buscarMascotaPorId(idMascotaSelec);
            if (mascota == null) {
                JOptionPane.showMessageDialog(this, "No se encontró la mascota seleccionada.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return false;
            }

            if (mascota.getCliente() != null && mascota.getCliente().getIdCliente() != null) {
                cliente = cacheClientesPorId.get(mascota.getCliente().getIdCliente());
                if (cliente == null) {
                    cliente = operandoCliente.buscarPorId(mascota.getCliente().getIdCliente());
                    if (cliente != null && cliente.getIdCliente() != null) {
                        cacheClientesPorId.put(cliente.getIdCliente(), cliente);
                    }
                }
            }

            // Guardar originales para el resumen de confirmación al editar
            originalNombre = mascota.getNombre();
            originalSexo = mascota.getSexo();
            originalRaza = mascota.getRaza();
            originalEspecie = mascota.getEspecie();
            originalPeso = mascota.getPeso();
            originalTamaño = mascota.getTamano();
            originalCastrado = mascota.getCastrado();
            originalFechaNacimiento = mascota.getFechaNacimiento();
            originalIdCliente = (mascota.getCliente() != null) ? mascota.getCliente().getIdCliente() : null;
            // El cambio de propietario está reservado al circuito de transferencia.
            jcbDueño.setEnabled(false);
            jcbDueño.setToolTipText("Para cambiar el propietario, utilice Cambiar dueño desde la lista.");

            txtNombre.setText(mascota.getNombre());
            jcbSexo.setSelectedItem(mascota.getSexo());
            txtRaza.setText(mascota.getRaza());
            jcbEspecie.setSelectedItem(mascota.getEspecie());
            txtPeso.setText(mascota.getPeso());
            jcbTamaño.setSelectedItem(mascota.getTamano());
            if (cliente != null && cliente.getIdCliente() != null) {
                seleccionarClienteCbDueño(cliente.getIdCliente());
            } else {
                jcbDueño.setSelectedIndex(0);
            }
            if ("Sí".equals(mascota.getCastrado())) {
                rbtnSi.setSelected(true);
            } else {
                rbtnNo.setSelected(true);
            }
            jDateFechaNacimiento.setDate(java.sql.Date.valueOf(mascota.getFechaNacimiento()));

            bRetorno = true;
        } else {
            JOptionPane.showMessageDialog(null, "Seleccione una mascota marcando la casilla de la primera columna para poder editar.", "Advertencia", JOptionPane.WARNING_MESSAGE);
        }
        return bRetorno;

    }

    // -------------------- Confirmaciones SI/NO (patrón FormUsuario/FormCliente) --------------------
    private boolean confirmarCreacionMascota() {
        String resumenHtml = buildResumenMascotaHtml(false);

        Object[] opciones = {"SI", "NO"};
        int opcion = JOptionPane.showOptionDialog(
                this,
                resumenHtml,
                "Confirmar creación de mascota",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                opciones,
                opciones[0]
        );
        return opcion == 0; // 0 == "SI"
    }

    private boolean confirmarEdicionMascota() {
        String nuevoNombre = txtNombre.getText().trim();
        String nuevoSexo = (jcbSexo.getSelectedItem() != null) ? jcbSexo.getSelectedItem().toString() : "";
        String nuevoRaza = txtRaza.getText().trim();
        String nuevoEspecie = (jcbEspecie.getSelectedItem() != null) ? jcbEspecie.getSelectedItem().toString() : "";
        String nuevoTamaño = (jcbTamaño.getSelectedItem() != null) ? jcbTamaño.getSelectedItem().toString() : "";
        String nuevoPeso = txtPeso.getText().trim();
        String nuevoCastrado = rbtnSi.isSelected() ? "Sí" : "No";
        LocalDate nuevaFecha = null;
        try {
            if (jDateFechaNacimiento.getDate() != null) {
                nuevaFecha = jDateFechaNacimiento.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            }
        } catch (Exception ex) {
            veterinaria.util.AppLog.warn(FormMascota.class, "Excepción no fatal en UI", ex);
        }

        Integer nuevoIdCliente = null;
        String nuevoDueñoNombre = "";
        try {
            ClienteItem item = (ClienteItem) jcbDueño.getSelectedItem();
            if (item != null) {
                nuevoIdCliente = item.getIdCliente();
                nuevoDueñoNombre = item.toString();
            }
        } catch (Exception ex) {
            veterinaria.util.AppLog.warn(FormMascota.class, "Excepción no fatal en UI", ex);
        }

        StringBuilder cambios = new StringBuilder();
        cambios.append("<html><body style='width:420px'>");
        cambios.append("<p>Se modificarán los siguientes datos:</p>");

        int cambiosCount = 0;
        cambiosCount += appendCambio(cambios, "Nombre", originalNombre, nuevoNombre);
        cambiosCount += appendCambio(cambios, "Sexo", originalSexo, nuevoSexo);
        cambiosCount += appendCambio(cambios, "Raza", originalRaza, nuevoRaza);
        cambiosCount += appendCambio(cambios, "Especie", originalEspecie, nuevoEspecie);
        cambiosCount += appendCambio(cambios, "Tamaño", originalTamaño, nuevoTamaño);
        cambiosCount += appendCambio(cambios, "Peso", originalPeso, nuevoPeso);
        cambiosCount += appendCambio(cambios, "Castrado", originalCastrado, nuevoCastrado);
        cambiosCount += appendCambio(cambios, "Fecha de nacimiento", formatFecha(originalFechaNacimiento), formatFecha(nuevaFecha));

        // Dueño
        String dueñoOriginal = "";
        if (originalIdCliente != null) {
            try {
                Cliente c = operandoCliente.buscarPorId(originalIdCliente);
                if (c != null && c.getPersona() != null) {
                    dueñoOriginal = c.getPersona().getApellido() + " " + c.getPersona().getNombre();
                }
            } catch (Exception ex) {
                veterinaria.util.AppLog.warn(FormMascota.class, "Excepción no fatal en UI", ex);
            }
        }
        String dueñoNuevo = (nuevoDueñoNombre == null) ? "" : nuevoDueñoNombre;
        cambiosCount += appendCambio(cambios, "Dueño", dueñoOriginal, dueñoNuevo);

        if (cambiosCount == 0) {
            JOptionPane.showMessageDialog(this,
                    "No se detectaron cambios para guardar.",
                    "Sin cambios",
                    JOptionPane.INFORMATION_MESSAGE);
            return false;
        }

        cambios.append("<br><p><b>¿Desea confirmar los cambios?</b></p>");
        cambios.append("</body></html>");

        Object[] opciones = {"SI", "NO"};
        int opcion = JOptionPane.showOptionDialog(
                this,
                cambios.toString(),
                "Confirmar edición de mascota",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                opciones,
                opciones[0]
        );
        return opcion == 0;
    }

    private String buildResumenMascotaHtml(boolean incluirId) {
        String nombre = txtNombre.getText().trim();
        String sexo = (jcbSexo.getSelectedItem() != null) ? jcbSexo.getSelectedItem().toString() : "";
        String raza = txtRaza.getText().trim();
        String especie = (jcbEspecie.getSelectedItem() != null) ? jcbEspecie.getSelectedItem().toString() : "";
        String tamaño = (jcbTamaño.getSelectedItem() != null) ? jcbTamaño.getSelectedItem().toString() : "";
        String peso = txtPeso.getText().trim();
        String castrado = rbtnSi.isSelected() ? "Sí" : "No";
        LocalDate fecha = null;
        try {
            if (jDateFechaNacimiento.getDate() != null) {
                fecha = jDateFechaNacimiento.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            }
        } catch (Exception ex) {
            veterinaria.util.AppLog.warn(FormMascota.class, "Excepción no fatal en UI", ex);
        }

        String dueño = "";
        try {
            Object sel = jcbDueño.getSelectedItem();
            if (sel != null) {
                dueño = sel.toString();
            }
        } catch (Exception ex) {
            veterinaria.util.AppLog.warn(FormMascota.class, "Excepción no fatal en UI", ex);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<html><body style='width:360px'>");
        sb.append("<p>Confirme los datos de la mascota:</p>");
        if (incluirId && mascota != null && mascota.getIdMascota() != null) {
            sb.append("<b>ID:</b> ").append(escapeHtml(String.valueOf(mascota.getIdMascota()))).append("<br>");
        }
        sb.append("<b>Nombre:</b> ").append(escapeHtml(nombre)).append("<br>")
                .append("<b>Especie:</b> ").append(escapeHtml(especie)).append("<br>")
                .append("<b>Sexo:</b> ").append(escapeHtml(sexo)).append("<br>")
                .append("<b>Raza:</b> ").append(escapeHtml(raza)).append("<br>")
                .append("<b>Fecha de nacimiento:</b> ").append(escapeHtml(formatFecha(fecha))).append("<br>")
                .append("<b>Castrado:</b> ").append(escapeHtml(castrado)).append("<br>")
                .append("<b>Tamaño:</b> ").append(escapeHtml(tamaño)).append("<br>")
                .append("<b>Peso:</b> ").append(escapeHtml(peso)).append("<br>")
                .append("<b>Dueño:</b> ").append(escapeHtml(dueño))
                .append("</body></html>");
        return sb.toString();
    }

    private int appendCambio(StringBuilder sb, String etiqueta, String viejo, String nuevo) {
        String v = (viejo == null) ? "" : viejo.trim();
        String n = (nuevo == null) ? "" : nuevo.trim();
        if (!v.equals(n)) {
            sb.append("<b>").append(escapeHtml(etiqueta)).append(":</b> ")
                    .append(escapeHtml(v)).append(" -> ")
                    .append("<b>").append(escapeHtml(n)).append("</b><br>");
            return 1;
        }
        return 0;
    }

    private String escapeHtml(String s) {
        if (s == null) {
            return "";
        }
        return s
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String formatFecha(LocalDate fecha) {
        if (fecha == null) {
            return "";
        }
        try {
            return String.format("%02d/%02d/%04d", fecha.getDayOfMonth(), fecha.getMonthValue(), fecha.getYear());
        } catch (Exception ex) {
            return fecha.toString();
        }
    }

    private void eliminarMascotaSeleccionada(int selectedRow) {
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(null, "Por favor seleccione una mascota a ELIMINAR", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            var idMascota = (Integer) tableMascotas.getValueAt(selectedRow, 1);
            mascota = operandoMascota.buscarMascotaPorId(idMascota);
            if (mascota == null) {
                JOptionPane.showMessageDialog(this, "No se encontró la mascota seleccionada.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (operandoMascota.eliminarMascota(mascota)) {
                JOptionPane.showMessageDialog(null, "Mascota desactivada con éxito", "Información", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(null, "No se pudo desactivar la mascota.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception ex) {
            Logger.getLogger(FormMascota.class.getName()).log(Level.SEVERE, null, ex);
            JOptionPane.showMessageDialog(this,
                    "No se pudo eliminar la mascota.\n" + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String calcularEdad(LocalDate fechaNacimiento) {
        LocalDate fechaActual = LocalDate.now();
        if (fechaNacimiento != null && fechaNacimiento.isBefore(fechaActual)) {
            Period periodo = Period.between(fechaNacimiento, fechaActual);
            int años = periodo.getYears();
            int meses = periodo.getMonths();
            String textMes = meses == 1 ? "mes" : "meses";
            String textAño = años == 1 ? "año" : "años";

            if (años == 0) {
                return meses + " " + textMes;
            }

            return años + " " + textAño + (meses > 0 ? " y " + meses + " " + textMes : "");
        } else {
            return "Fecha inválida";
        }
    }

    private void limpiarForm() {
        txtNombre.setText("");
        txtRaza.setText("");
        txtPeso.setText("");
        jDateFechaNacimiento.setDate(null);

        if (jcbSexo.getItemCount() > 0) {
            jcbSexo.setSelectedIndex(0);
        }
        if (jcbEspecie.getItemCount() > 0) {
            jcbEspecie.setSelectedIndex(0);
        }
        if (jcbDueño.getItemCount() > 0) {
            jcbDueño.setSelectedIndex(0);
        }
        if (jcbTamaño.getItemCount() > 0) {
            jcbTamaño.setSelectedIndex(0);
        }

        btnGroup.clearSelection();
    }

    // -------------------- Uniformidad confirmaciones --------------------
    private boolean confirmarEliminacionMascota(int selectedRow) {
        try {
            Object id = tableMascotas.getValueAt(selectedRow, 1);
            Object nombre = tableMascotas.getValueAt(selectedRow, 2);
            Object especie = tableMascotas.getValueAt(selectedRow, 6);
            Object dueño = tableMascotas.getValueAt(selectedRow, 7);

            StringBuilder sb = new StringBuilder();
            sb.append("<html><body style='width:360px'>");
            sb.append("<p>¿Confirma el cambio de estado de esta mascota?</p>");
            sb.append("<b>ID:</b> ").append(escapeHtml(String.valueOf(id))).append("<br>");
            sb.append("<b>Nombre:</b> ").append(escapeHtml(String.valueOf(nombre))).append("<br>");
            sb.append("<b>Especie:</b> ").append(escapeHtml(String.valueOf(especie))).append("<br>");
            sb.append("<b>Dueño:</b> ").append(escapeHtml(String.valueOf(dueño))).append("<br>");
            sb.append("<br>Podrá reactivar la mascota si fue un error.</p>");
            sb.append("</body></html>");

            Object[] opciones = {"SI", "NO"};
            int opcion = JOptionPane.showOptionDialog(
                    this,
                    sb.toString(),
                    "Confirmar cambio de estado",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE,
                    null,
                    opciones,
                    opciones[1]
            );
            return opcion == 0;
        } catch (Exception ex) {
            Object[] opciones = {"SI", "NO"};
            int opcion = JOptionPane.showOptionDialog(
                    this,
                    "¿Estás seguro de que deseas eliminar esta mascota?",
                    "Confirmar cambio de estado",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE,
                    null,
                    opciones,
                    opciones[1]
            );
            return opcion == 0;
        }
    }

    private boolean validarDatosMascota() {

        if (txtNombre.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "El nombre de la mascota no puede estar vacío.");
            return false;
        }
        if (jcbSexo.getSelectedIndex() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar el sexo de la mascota.");
            return false;
        }
        if (txtRaza.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "La raza de la mascota no puede estar vacía.");
            return false;
        }
        if (jDateFechaNacimiento.getDate() == null) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar la fecha de nacimiento de la mascota.");
            return false;
        }
        LocalDate fechaNacimiento = jDateFechaNacimiento.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        if (fechaNacimiento.isAfter(LocalDate.now())) {
            JOptionPane.showMessageDialog(this, "La fecha de nacimiento no puede ser futura.");
            return false;
        }
        if (jcbEspecie.getSelectedIndex() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar la especie de la mascota.");
            return false;
        }
        if (jcbDueño.getSelectedIndex() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar el dueño de la mascota.");
            return false;
        }
        if (!rbtnSi.isSelected() && !rbtnNo.isSelected()) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar si la mascota fue castrada o no.");
            return false;
        }
        if (jcbTamaño.getSelectedIndex() == 0) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar el tamaño de la mascota.");
            return false;
        }
        if (txtPeso.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Debe ingresar el peso de la mascota.");
            return false;
        }
        try {
            double peso = Double.parseDouble(normalizarPeso(txtPeso.getText()));
            if (peso <= 0) {
                JOptionPane.showMessageDialog(this, "El peso de la mascota debe ser mayor que cero.");
                return false;
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Ingrese un peso válido usando solo números. Ejemplo: 12.5");
            return false;
        }
        return true;
    }

    private String normalizarPeso(String pesoTexto) {
        return pesoTexto != null ? pesoTexto.trim().replace(",", ".") : "";
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnCancelar;
    private javax.swing.JButton btnEditar;
    private javax.swing.JButton btnEliminar;
    private javax.swing.ButtonGroup btnGroup;
    private javax.swing.JButton btnGuardar;
    private javax.swing.JButton btnImprimir;
    private javax.swing.JButton btnImprimirLista;
    private javax.swing.JButton btnLimpiar;
    private javax.swing.JButton btnNuevo;
    private com.toedter.calendar.JDateChooser jDateFechaNacimiento;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator3;
    private javax.swing.JComboBox<ClienteItem> jcbDueño;
    private javax.swing.JComboBox<String> jcbEspecie;
    private javax.swing.JComboBox<String> jcbSexo;
    private javax.swing.JComboBox<String> jcbTamaño;
    private javax.swing.JPanel jpListaPacientes;
    private javax.swing.JLabel lbBuscar;
    private javax.swing.JLabel lbDueño;
    private javax.swing.JLabel lbEspecie;
    private javax.swing.JLabel lbFechaNacimiento;
    private javax.swing.JLabel lbListaDePacientes;
    private javax.swing.JLabel lbNombre;
    private javax.swing.JLabel lbPeso;
    private javax.swing.JLabel lbRaza;
    private javax.swing.JLabel lbSexo;
    private javax.swing.JLabel lbTamaño;
    private javax.swing.JLabel lbUsuarioBusqueda;
    private javax.swing.JPanel panelBotones;
    private javax.swing.JPanel panelDatos;
    private javax.swing.JPanel panelHadear;
    private javax.swing.JRadioButton rbtnNo;
    private javax.swing.JRadioButton rbtnSi;
    private javax.swing.JScrollPane scroll;
    private javax.swing.JTable tableMascotas;
    private javax.swing.JTextField txtBusqueda;
    private javax.swing.JLabel txtCastrado;
    private javax.swing.JTextField txtNombre;
    private javax.swing.JTextField txtPeso;
    private javax.swing.JTextField txtRaza;
    // End of variables declaration//GEN-END:variables

}
