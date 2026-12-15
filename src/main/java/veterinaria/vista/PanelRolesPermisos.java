package veterinaria.vista;

import veterinaria.util.ui.EstiloHibrido;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import veterinaria.entidad.Rol;
import veterinaria.persistencia.PermisoDAO;
import veterinaria.persistencia.RolDAO;
import veterinaria.util.Constantes.TipoPermiso;
import veterinaria.util.ManejoTablas;
import veterinaria.util.PermisoUI;

public class PanelRolesPermisos extends JPanel {

    // UI
    private final JLabel lbTitulo = new JLabel("Configuración - Permisos por Rol");
    private final JTextField txtBuscar = new JTextField();
    private final JComboBox<String> cbRol = new JComboBox<>(new String[]{"Seleccione rol"});
    private final JComboBox<String> cbTipo = new JComboBox<>(new String[]{"Seleccione tipo"});

    private final JTable tablePermisos;
    private final DefaultTableModel model;

    private final JTextField txtNuevoNombre = new JTextField();
    private final JTextField txtNuevaDesc = new JTextField();
    private final JComboBox<String> cbNuevoTipo = new JComboBox<>(
            new String[]{TipoPermiso.FORMULARIO.toString(), TipoPermiso.FUNCIONALIDAD.toString()}
    );

    private final JButton btnRefrescar = new JButton("Actualizar");
    private final JButton btnGuardarCambios = new JButton("Guardar cambios");
    private final JButton btnRevocar = new JButton("Quitar permiso");
    private final JLabel lbEstadoAcciones = new JLabel("Seleccione un rol para habilitar las acciones.");
    private final JButton btnCrearYAsignar = new JButton("Crear y asignar");

    // DAOs
    private final RolDAO rolDAO = new RolDAO();
    private final PermisoDAO permisoDAO = new PermisoDAO();

    // helpers
    private final Map<Integer, String> rolesMap = new LinkedHashMap<>();

    // Evita recargas duplicadas cuando cambiamos combos desde código (UX)
    private boolean internalChange = false;

    public PanelRolesPermisos() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        EstiloHibrido.tituloPrincipal(lbTitulo);
        EstiloHibrido.botonesPrimarios(btnGuardarCambios, btnCrearYAsignar);
        EstiloHibrido.estilizarAccionOperacion(btnRefrescar, "actualizar.svg");
        EstiloHibrido.botonesPeligro(btnRevocar);
        EstiloHibrido.iconosBoton("desactivar_usuario.svg", btnRevocar);
        EstiloHibrido.iconosBoton("guardar_disquete.svg", btnGuardarCambios);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", btnCrearYAsignar);
        EstiloHibrido.alturaAcciones(btnGuardarCambios, btnCrearYAsignar, btnRefrescar, btnRevocar);
        for (JButton boton : new JButton[]{btnGuardarCambios, btnCrearYAsignar, btnRevocar}) {
            // Un único renderizado de FlatLaf: texto visible aun cuando la acción está deshabilitada.
            boton.putClientProperty("FlatLaf.style", "disabledText: #C2CBD1");
        }
        txtNuevoNombre.putClientProperty("JTextField.placeholderText", "Ej.: FormCliente");
        txtNuevaDesc.putClientProperty("JTextField.placeholderText", "Descripción del permiso");
        cbNuevoTipo.addActionListener(e -> txtNuevoNombre.putClientProperty("JTextField.placeholderText",
                TipoPermiso.FUNCIONALIDAD.toString().equals(cbNuevoTipo.getSelectedItem())
                        ? "Ej.: FormCliente.EDITAR" : "Ej.: FormCliente"));
        txtNuevoNombre.setToolTipText("Usá el identificador del permiso previsto en el código Java.");


        // Tabla
        model = new DefaultTableModel(new Object[][]{}, new String[]{"ID", "Nombre", "Descripción", "Tipo", "Acceso"}) {
            @Override
            public boolean isCellEditable(int row, int column) {
                // Sólo el checkbox de acceso es editable
                return column == 4;
            }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                if (columnIndex == 0) return Integer.class;
                if (columnIndex == 4) return Boolean.class;
                return String.class;
            }
        };
        tablePermisos = new JTable(model);
        tablePermisos.putClientProperty("FlatLaf.styleClass", "hibridoTabla");
        tablePermisos.setRowHeight(22);

        // Ocultar ID
        try {
            javax.swing.table.TableColumn colId = tablePermisos.getColumnModel().getColumn(0);
            colId.setMinWidth(0);
            colId.setMaxWidth(0);
            colId.setPreferredWidth(0);
            colId.setResizable(false);
        } catch (Exception ignore) {
        }

        // Armado UI
        add(buildHeader(), BorderLayout.NORTH);
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setOpaque(false);
        content.add(buildCenter(), BorderLayout.CENTER);
        content.add(buildBottom(), BorderLayout.SOUTH);
        add(content, BorderLayout.CENTER);

        wireEvents();
        cargarCombos();

        // Estado inicial
        actualizarEstadoAcciones();

        // La búsqueda y las páginas conservan todas las filas del modelo para guardar permisos.

        // RBAC
        PermisoUI.aplicar(this);
    }

    private void actualizarEstadoAcciones() {
        boolean rolOk = getIdRolSeleccionado() > 0;
        btnRefrescar.setEnabled(rolOk);
        btnGuardarCambios.setEnabled(rolOk);
        btnRevocar.setEnabled(rolOk);
        btnCrearYAsignar.setEnabled(rolOk);
        lbEstadoAcciones.setText(rolOk ? "Seleccione un permiso para revocarlo o cree uno nuevo." : "Seleccione un rol para habilitar las acciones.");
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.add(lbTitulo, BorderLayout.WEST);
        return header;
    }

    private JPanel buildCenter() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setOpaque(false);
        panel.add(buildTopFilters(), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(tablePermisos);
        scroll.setPreferredSize(new Dimension(800, 330));
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        JPanel tableArea = new JPanel(new BorderLayout(0, 4));
        tableArea.setOpaque(false);
        tableArea.add(EstiloHibrido.tablaRedondeada(scroll), BorderLayout.CENTER);
        tablePermisos.setRowHeight(28);
        tablePermisos.setFillsViewportHeight(true);
        tablePermisos.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tablePermisos.getTableHeader().setReorderingAllowed(false);
        tablePermisos.putClientProperty("terminateEditOnFocusLost",Boolean.TRUE);
        veterinaria.util.PaginacionTablas paginas = new veterinaria.util.PaginacionTablas(tablePermisos,txtBuscar,10,1,2,3);
        paginas.activarBusquedaPorPrefijo();
        paginas.preservarRenderizadoresPersonalizados();
        var altoNombre=EstiloHibrido.envolverColumnaAjustada(tablePermisos,1,txtBuscar);
        var altoDescripcion=EstiloHibrido.envolverColumnaAjustada(tablePermisos,2,txtBuscar);
        paginas.activarFilasMultilinea(fila -> Math.max(altoNombre.applyAsInt(fila),altoDescripcion.applyAsInt(fila)));
        paginas.activarTamanoAdaptable();
        paginas.getControles().setOpaque(false);
        tableArea.add(paginas.getControles(),BorderLayout.SOUTH);
        txtBuscar.putClientProperty("JTextField.placeholderText","Buscar permiso");
        txtBuscar.setLayout(new BorderLayout());
        txtBuscar.add(paginas.getBotonLimpiar(),BorderLayout.EAST);
        panel.add(tableArea, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildTopFilters() {
        JPanel p = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 0, fillx, wrap 5, gapx 10, gapy 6",
                "[][grow,fill][][grow,fill][]"));
        p.setOpaque(false);
        p.add(new JLabel("Rol:"));
        p.add(cbRol, "h 34!, wmin 0");
        p.add(new JLabel("Tipo:"));
        p.add(cbTipo, "h 34!, wmin 0");
        p.add(btnRefrescar, "h 34!, wmin 115, wrap");
        p.add(new JLabel("Buscar:"));
        p.add(txtBuscar, "span 4, growx, h 34!, wmin 0, wrap");
        return p;
    }

    private JPanel buildBottom() {
        JPanel bottom = new JPanel();
        bottom.setLayout(new BorderLayout(8, 8));
        bottom.setOpaque(false);

        bottom.add(buildActionsBar(), BorderLayout.NORTH);
        bottom.add(buildCreatePermissionPanel(), BorderLayout.CENTER);

        return bottom;
    }

    private JPanel buildActionsBar() {
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setOpaque(false);
        JPanel botones = EstiloHibrido.filaAcciones();
        botones.setOpaque(false);
        botones.add(btnRevocar);
        botones.add(btnGuardarCambios);
        p.add(lbEstadoAcciones, BorderLayout.CENTER);
        p.add(botones, BorderLayout.EAST);
        return p;
    }

    private JPanel buildCreatePermissionPanel() {
        JPanel box = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 10 12 10 12, fillx, wrap 4, gapx 10, gapy 6",
                "[][grow,fill][][grow,fill]"));
        box.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel titulo = new JLabel("Crear permiso y asignarlo al rol seleccionado");
        titulo.setFont(titulo.getFont().deriveFont(java.awt.Font.BOLD));
        box.add(titulo, "span 4, gapbottom 2, wrap");
        box.add(new JLabel("Nombre:"));
        box.add(txtNuevoNombre, "growx, h 32!, wmin 0");
        box.add(new JLabel("Tipo:"));
        box.add(cbNuevoTipo, "growx, h 32!, wmin 0, wrap");
        box.add(new JLabel("Descripción:"));
        box.add(txtNuevaDesc, "span 3, growx, h 32!, wmin 0, wrap");
        box.add(btnCrearYAsignar, "span 4, alignx right, h 34!, gaptop 2, wrap");
        return box;
    }

    private void wireEvents() {
        btnRefrescar.addActionListener(e -> recargarTabla());
        btnGuardarCambios.addActionListener(e -> guardarCambios());
        btnRevocar.addActionListener(e -> revocarSeleccionado());
        btnCrearYAsignar.addActionListener(e -> crearYAsignar());

        // UX: al cambiar de rol, por defecto mostramos TODOS los permisos (sin filtrar)
        cbRol.addActionListener(e -> {
            if (internalChange) return;
            internalChange = true;
            try {
                cbTipo.setSelectedIndex(0);
                txtBuscar.setText("");
            } finally {
                internalChange = false;
            }
            actualizarEstadoAcciones();
            recargarTabla();
        });

        cbTipo.addActionListener(e -> {
            if (internalChange) return;
            recargarTabla();
        });
    }

    private void cargarCombos() {
        cbTipo.removeAllItems();
        cbTipo.addItem("Seleccione tipo");
        cbTipo.addItem(TipoPermiso.FORMULARIO.toString());
        cbTipo.addItem(TipoPermiso.FUNCIONALIDAD.toString());

        cbRol.removeAllItems();
        cbRol.addItem("Seleccione rol");
        rolesMap.clear();
        rolesMap.put(0, "Seleccione rol");

        List<Rol> roles = rolDAO.obtenerRoles();
        for (Rol r : roles) {
            cbRol.addItem(r.getNombreRol());
            rolesMap.put(r.getIdRol(), r.getNombreRol());
        }

        cbRol.setSelectedIndex(0);
        cbTipo.setSelectedIndex(0);
        txtBuscar.setText("");
        actualizarEstadoAcciones();
    }

    private int getIdRolSeleccionado() {
        String nombre = (String) cbRol.getSelectedItem();
        if (nombre == null) return 0;
        for (Map.Entry<Integer, String> e : rolesMap.entrySet()) {
            if (nombre.equals(e.getValue())) {
                return e.getKey();
            }
        }
        return 0;
    }

    private String getTipoSeleccionado() {
        String tipo = (String) cbTipo.getSelectedItem();
        if (tipo == null || tipo.equals("Seleccione tipo")) return null;
        return tipo;
    }

    private void recargarTabla() {
        actualizarEstadoAcciones();
        int idRol = getIdRolSeleccionado();
        if (idRol <= 0) {
            limpiarTabla();
            return;
        }

        String tipo = getTipoSeleccionado();
        List<Object[]> rows = permisoDAO.obtenerPermisosConAccesoPorRolYTipo(idRol, tipo);
        SwingUtilities.invokeLater(() -> {
            limpiarTabla();
            for (Object[] r : rows) {
                Integer id = (Integer) r[0];
                String nombre = String.valueOf(r[1]);
                String desc = String.valueOf(r[2]);
                String t = String.valueOf(r[3]);
                Boolean acceso = (Boolean) r[4];
                model.addRow(new Object[]{id, nombre, desc, t, acceso});
            }
        });
    }

    private void limpiarTabla() {
        model.setRowCount(0);
    }

    private void guardarCambios() {
        if(tablePermisos.isEditing() && !tablePermisos.getCellEditor().stopCellEditing()) return;
        int idRol = getIdRolSeleccionado();
        if (idRol <= 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un rol.", "Permisos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            for (int i = 0; i < model.getRowCount(); i++) {
                int idPermiso = (Integer) model.getValueAt(i, 0);
                boolean acceso = Boolean.TRUE.equals(model.getValueAt(i, 4));
                permisoDAO.setAccesoRolPermiso(idRol, idPermiso, acceso);
            }
            JOptionPane.showMessageDialog(this, "Cambios guardados correctamente.", "Permisos", JOptionPane.INFORMATION_MESSAGE);
            recargarTabla();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error al guardar cambios: " + ex.getMessage(), "Permisos", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void revocarSeleccionado() {
        int idRol = getIdRolSeleccionado();
        if (idRol <= 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un rol.", "Permisos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int viewRow = tablePermisos.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un permiso en la tabla.", "Permisos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int modelRow = tablePermisos.convertRowIndexToModel(viewRow);
        int idPermiso = (Integer) model.getValueAt(modelRow, 0);
        String nombre = String.valueOf(model.getValueAt(modelRow, 1));

        int ok = JOptionPane.showConfirmDialog(this,
                "¿Revocar el permiso '" + nombre + "' para este rol?",
                "Confirmar",
                JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;

        try {
            permisoDAO.setAccesoRolPermiso(idRol, idPermiso, false);
            model.setValueAt(Boolean.FALSE, modelRow, 4);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error al revocar: " + ex.getMessage(), "Permisos", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void crearYAsignar() {
        int idRol = getIdRolSeleccionado();
        if (idRol <= 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un rol.", "Permisos", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String nombre = txtNuevoNombre.getText() != null ? txtNuevoNombre.getText().trim() : "";
        String desc = txtNuevaDesc.getText() != null ? txtNuevaDesc.getText().trim() : "";
        String tipo = (String) cbNuevoTipo.getSelectedItem();

        if (nombre.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Ingrese el nombre del permiso.", "Permisos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (desc.isEmpty()) {
            desc = "Permiso: " + nombre;
        }
        if (tipo == null || tipo.trim().isEmpty()) {
            tipo = TipoPermiso.FORMULARIO.toString();
        }

        try {
            permisoDAO.crearPermisoSiNoExisteYAsignar(idRol, nombre, desc, tipo, true);
            txtNuevoNombre.setText("");
            txtNuevaDesc.setText("");
            JOptionPane.showMessageDialog(this, "Permiso creado/asignado correctamente.", "Permisos", JOptionPane.INFORMATION_MESSAGE);
            recargarTabla();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error al crear/asignar: " + ex.getMessage(), "Permisos", JOptionPane.ERROR_MESSAGE);
        }
    }
}
