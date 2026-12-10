package veterinaria.vista.componentes;

import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.controlador.ClienteControlador;
import veterinaria.controlador.ProveedorControlador;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;

/** Selector reutilizable de titulares para informes; conserva el identificador exacto. */
public final class SelectorTitularInforme extends JPanel {
    private record Opcion(Integer id, String nombre, String documento, String estado) {}
    private final JTextField campo = new JTextField();
    private final JButton buscar = new JButton("Buscar");
    private final JButton limpiar = new JButton("Limpiar");
    private final String titulo;
    private final Supplier<List<Opcion>> consultar;
    private Opcion seleccion;

    private SelectorTitularInforme(String titulo, Supplier<List<Opcion>> consultar) {
        super(new MigLayout("insets 0, fillx, gapx 6", "[0:pref,grow,fill][][]"));
        this.titulo = titulo;
        this.consultar = consultar;
        setOpaque(false);
        campo.setEditable(false);
        campo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        campo.putClientProperty("JTextField.placeholderText", "Todos");
        campo.setToolTipText(titulo);
        EstiloHibrido.botonesPrimarios(buscar);
        EstiloHibrido.botonesSutiles(limpiar);
        EstiloHibrido.iconosBoton("buscar_primario.svg", buscar);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiar);
        EstiloHibrido.dimensionBuscarInforme(buscar);
        EstiloHibrido.alturaAcciones(limpiar);
        add(campo, "growx, hmin 34, wmin 0");
        add(limpiar);
        add(buscar);
        limpiar.setEnabled(false);
        buscar.addActionListener(e -> abrir());
        limpiar.addActionListener(e -> seleccionar(null));
        campo.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) abrir();
            }
        });
        campo.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "abrir");
        campo.getActionMap().put("abrir", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { abrir(); }
        });
    }

    public static SelectorTitularInforme clientes() {
        return new SelectorTitularInforme("Seleccionar cliente", () -> {
            List<Opcion> lista = new ArrayList<>();
            lista.add(new Opcion(0, "Consumidor final", "", ""));
            for (var c : new ClienteControlador().buscarTodosLosClientes()) {
                var p = c.getPersona();
                if (p == null || c.getIdCliente() == null) continue;
                String nombre = nombre(p.getNombre(), p.getApellido());
                lista.add(new Opcion(c.getIdCliente(), nombre, Objects.toString(p.getDni(), ""), c.isActivo() ? "Activo" : "Inactivo"));
            }
            return lista;
        });
    }

    public static SelectorTitularInforme proveedores() {
        return new SelectorTitularInforme("Seleccionar proveedor", () -> {
            List<Opcion> lista = new ArrayList<>();
            for (var p : new ProveedorControlador().buscarTodosLosProveedores()) {
                if (p.getIdProveedor() == null) continue;
                String nombre = Objects.toString(p.getRazonSocial(), "").strip();
                if (nombre.isEmpty() && p.getPersona() != null)
                    nombre = nombre(p.getPersona().getNombre(), p.getPersona().getApellido());
                if (nombre.isEmpty()) nombre = "Proveedor " + p.getIdProveedor();
                String documento = Objects.toString(p.getCuit(), "").strip();
                if (documento.isEmpty() && p.getPersona() != null) documento = Objects.toString(p.getPersona().getDni(), "");
                lista.add(new Opcion(p.getIdProveedor(), nombre, documento, Objects.toString(p.getEstado(), "")));
            }
            return lista;
        });
    }

    private static String nombre(String nombre, String apellido) {
        return (Objects.toString(nombre, "") + " " + Objects.toString(apellido, "")).strip();
    }

    public Integer idSeleccionado() { return seleccion == null ? null : seleccion.id(); }
    public String nombreSeleccionado() { return seleccion == null ? "Todos" : seleccion.nombre(); }

    private void seleccionar(Opcion opcion) {
        Integer anterior = idSeleccionado();
        seleccion = opcion;
        campo.setText(opcion == null ? "" : opcion.nombre());
        limpiar.setEnabled(opcion != null);
        firePropertyChange("titular", anterior, idSeleccionado());
    }

    private void abrir() {
        List<Opcion> opciones;
        try { opciones = consultar.get(); }
        catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo cargar el listado: " + ex.getMessage(), titulo, JOptionPane.ERROR_MESSAGE);
            return;
        }
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(this), titulo, Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel cuerpo = new JPanel(new MigLayout("insets 16, fill, wrap 1, gapy 10", "[grow,fill]", "[][grow,fill][]"));
        JTextField filtro = new JTextField();
        filtro.putClientProperty("JTextField.placeholderText", "Nombre, apellido, DNI o CUIT");
        DefaultTableModel modelo = new DefaultTableModel(new String[]{"Código", "Nombre / razón social", "DNI / CUIT", "Estado"}, 0) {
            @Override public boolean isCellEditable(int fila, int columna) { return false; }
        };
        for (Opcion o : opciones) modelo.addRow(new Object[]{o.id() == 0 ? "—" : o.id(), o.nombre(), o.documento(), o.estado()});
        JTable tabla = new JTable(modelo);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setFillsViewportHeight(true);
        EstiloHibrido.tablaClientes(tabla, -1);
        tabla.setDefaultRenderer(Object.class, new veterinaria.vista.table.TableGradientCell(-1));
        PaginacionTablas paginas = new PaginacionTablas(tabla, filtro, 8, 0, 1, 2);
        paginas.preservarRenderizadoresPersonalizados();
        filtro.setLayout(new BorderLayout());
        filtro.add(paginas.getBotonLimpiar(), BorderLayout.EAST);
        cuerpo.add(filtro, "growx, hmin 34");
        cuerpo.add(new JScrollPane(tabla), "grow, w 580:720, h 220:320");
        JButton cancelar = new JButton("Cancelar");
        JButton aceptar = new JButton("Seleccionar");
        EstiloHibrido.botonesSecundarios(cancelar);
        EstiloHibrido.botonesPrimarios(aceptar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", cancelar);
        EstiloHibrido.alturaAcciones(cancelar, aceptar);
        aceptar.setEnabled(false);
        tabla.getSelectionModel().addListSelectionListener(e -> aceptar.setEnabled(tabla.getSelectedRow() >= 0));
        aceptar.addActionListener(e -> {
            int fila = tabla.getSelectedRow();
            if (fila < 0) return;
            seleccionar(opciones.get(tabla.convertRowIndexToModel(fila)));
            dialogo.dispose();
        });
        cancelar.addActionListener(e -> dialogo.dispose());
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && tabla.rowAtPoint(e.getPoint()) >= 0) aceptar.doClick();
            }
        });
        filtro.addActionListener(e -> {
            if (tabla.getRowCount() == 1) tabla.setRowSelectionInterval(0, 0);
            aceptar.doClick();
        });
        JPanel pie = new JPanel(new MigLayout("insets 0, fillx", "[grow][][]"));
        pie.add(paginas.getControles(), "align center");
        pie.add(cancelar);
        pie.add(aceptar);
        cuerpo.add(pie, "growx");
        dialogo.setContentPane(cuerpo);
        dialogo.pack();
        dialogo.setLocationRelativeTo(this);
        SwingUtilities.invokeLater(filtro::requestFocusInWindow);
        dialogo.setVisible(true);
    }
}
