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
    private record Opcion(Integer id, String nombre, String documento, String estado, String rubro, String contacto) {
        Opcion(Integer id,String nombre,String documento,String estado){this(id,nombre,documento,estado,"","");}
        Opcion(Integer id,String nombre,String documento,String estado,String rubro){this(id,nombre,documento,estado,rubro,"");}
    }
    private final JTextField campo = new JTextField();
    private final JButton limpiar = new JButton("Limpiar");
    private final String titulo;
    private final Supplier<List<Opcion>> consultar;
    private Opcion seleccion;
    private boolean compra;
    private boolean clienteActivo;
    private boolean proveedorFactura;

    private SelectorTitularInforme(String titulo, Supplier<List<Opcion>> consultar) {
        super(new MigLayout("insets 0, fillx, gapx 6", "[0:pref,grow,fill][]"));
        this.titulo = titulo;
        this.consultar = consultar;
        setOpaque(false);
        campo.setEditable(false);
        campo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        campo.putClientProperty("JTextField.placeholderText", "Todos");
        campo.setToolTipText(titulo + " (hacé clic en el campo)");
        campo.putClientProperty("JTextField.placeholderText", "Todos — clic para seleccionar");
        EstiloHibrido.botonesSutiles(limpiar);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiar);
        EstiloHibrido.alturaAcciones(limpiar);
        add(campo, "growx, hmin 34, wmin 0");
        add(limpiar);
        limpiar.setEnabled(false);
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

    public static SelectorTitularInforme clientesLaboratorio() {
        SelectorTitularInforme selector = new SelectorTitularInforme("Seleccionar cliente", () -> {
            List<Opcion> lista = new ArrayList<>();
            for (var c : new ClienteControlador().buscarTodosLosClientes()) {
                var p = c.getPersona();
                if (c.getIdCliente() == null || !c.isActivo()) continue;
                String nom = p == null ? "" : nombre(p.getNombre(), p.getApellido());
                if (nom.isBlank()) nom = Objects.toString(c.getRazonSocial(), "").strip();
                if (nom.isBlank()) nom = "Cliente " + c.getIdCliente();
                lista.add(new Opcion(c.getIdCliente(), nom, p == null ? "" : Objects.toString(p.getDni(), ""), "Activo"));
            }
            return lista;
        });
        selector.clienteActivo = true;
        return selector;
    }

    public static SelectorTitularInforme proveedores() {
        return proveedores(false);
    }

    public static SelectorTitularInforme proveedoresParaCompra() {
        SelectorTitularInforme selector = proveedores(true);
        selector.compra = true;
        return selector;
    }

    private static SelectorTitularInforme proveedores(boolean soloActivos) {
        return new SelectorTitularInforme("Seleccionar proveedor", () -> {
            List<Opcion> lista = new ArrayList<>();
            for (var p : new ProveedorControlador().buscarTodosLosProveedores()) {
                if (p.getIdProveedor() == null || (soloActivos && !"Activo".equalsIgnoreCase(Objects.toString(p.getEstado(), "").trim()))) continue;
                String nombre = Objects.toString(p.getRazonSocial(), "").strip();
                if (nombre.isEmpty() && p.getPersona() != null)
                    nombre = nombre(p.getPersona().getNombre(), p.getPersona().getApellido());
                if (nombre.isEmpty()) nombre = "Proveedor " + p.getIdProveedor();
                String documento = Objects.toString(p.getCuit(), "").strip();
                if (documento.isEmpty() && p.getPersona() != null) documento = Objects.toString(p.getPersona().getDni(), "");
                String contacto=p.getPersona()==null?"":nombre(p.getPersona().getNombre(),p.getPersona().getApellido());
                lista.add(new Opcion(p.getIdProveedor(), nombre, documento, Objects.toString(p.getEstado(), ""), Objects.toString(p.getRubro(), ""),contacto));
            }
            return lista;
        });
    }

    /** Variante de alta/edición: solo proveedores activos y botones del editor. */
    public static SelectorTitularInforme proveedorProducto() {
        SelectorTitularInforme selector = proveedores(true);
        selector.removeAll();
        selector.setLayout(new MigLayout("insets 0, fillx, gapx 8", "[0:pref,grow,fill][]"));
        selector.campo.putClientProperty("JTextField.placeholderText", "Sin proveedor seleccionado");
        selector.campo.setToolTipText("Seleccionar proveedor (clic o Enter)");
        String alto = "h " + EstiloHibrido.ALTO_BOTON_ACCION + "!";
        selector.add(selector.campo, "growx, wmin 0, " + alto);
        JButton buscar = new JButton("Buscar proveedor");
        EstiloHibrido.botonesPrimarios(buscar);
        EstiloHibrido.iconosBoton("buscar_primario.svg", buscar);
        buscar.addActionListener(e -> selector.abrir());
        selector.add(buscar, alto);
        return selector;
    }

    /** Mismo selector de proveedores activos, con paginación sin barras para facturas. */
    public static SelectorTitularInforme proveedoresParaFactura() {
        SelectorTitularInforme selector = proveedorProducto();
        selector.proveedorFactura = true;
        return selector;
    }

    /** Reflejar un proveedor ya guardado (también si posteriormente fue dado de baja).
     * No dispara una nueva elección ni consulta a la base. */
    public void mostrarProveedor(Integer id, String nombre) {
        seleccion = id == null || id == 0 ? null : new Opcion(id, nombre, "", "");
        campo.setText(seleccion == null ? "" : seleccion.nombre());
        campo.setToolTipText(seleccion == null ? titulo : seleccion.nombre());
        limpiar.setEnabled(seleccion != null);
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
        campo.setToolTipText(opcion == null ? titulo + " (hacé clic en el campo)" : opcion.nombre() + " — clic para cambiar");
        limpiar.setEnabled(opcion != null);
        firePropertyChange("titular", anterior, idSeleccionado());
    }

    private void abrir() {
        abrirDesde(this);
    }

    public void abrirDesde(Component invocador) {
        List<Opcion> opciones;
        try { opciones = consultar.get(); }
        catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(invocador, "No se pudo cargar el listado: " + ex.getMessage(), titulo, JOptionPane.ERROR_MESSAGE);
            return;
        }
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(invocador), titulo, Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel cuerpo = new JPanel(new MigLayout("insets 16, fill, wrap 1, gapy 10", "[grow,fill]", "[][grow,fill][]"));
        JTextField filtro = new JTextField();
        filtro.putClientProperty("JTextField.placeholderText", proveedorFactura ? "Razón social, contacto, DNI o CUIT" : compra ? "Razón social, CUIT o rubro" : "Nombre, apellido, DNI o CUIT");
        DefaultTableModel modelo = new DefaultTableModel(proveedorFactura ? new String[]{"Código","Razón social","Contacto","DNI / CUIT","Estado"} : compra ? new String[]{"Código", "Razón social", "CUIT", "Rubro", "Estado"} : new String[]{"Código", "Nombre / razón social", "DNI / CUIT", "Estado"}, 0) {
            @Override public boolean isCellEditable(int fila, int columna) { return false; }
        };
        for (Opcion o : opciones) modelo.addRow(proveedorFactura ? new Object[]{o.id(),o.nombre(),o.contacto(),o.documento(),o.estado()} : compra ? new Object[]{o.id(), o.nombre(), o.documento(), o.rubro(), o.estado()} : new Object[]{o.id() == 0 ? "—" : o.id(), o.nombre(), o.documento(), o.estado()});
        JTable tabla = new JTable(modelo) {
            @Override public String getToolTipText(MouseEvent e) { return clienteActivo ? null : super.getToolTipText(e); }
        };
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setFillsViewportHeight(true);
        EstiloHibrido.tablaClientes(tabla, -1);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        // Reservar espacio para el nombre, no repartir el ancho en cuatro partes iguales.
        int[] preferidos = proveedorFactura ? new int[]{70,345,180,140,85} : compra ? new int[]{75, 320, 135, 200, 95} : new int[]{75, 445, 155, 95};
        int[] minimos = proveedorFactura ? new int[]{55,180,110,110,70} : compra ? new int[]{65, 160, 115, 100, 80} : new int[]{65, 200, 115, 80};
        int[] maximos = proveedorFactura ? new int[]{95,Integer.MAX_VALUE,Integer.MAX_VALUE,190,115} : compra ? new int[]{95, Integer.MAX_VALUE, 190, Integer.MAX_VALUE, 115} : new int[]{95, Integer.MAX_VALUE, 190, 115};
        for (int i = 0; i < tabla.getColumnCount(); i++) {
            var columna = tabla.getColumnModel().getColumn(i);
            columna.setMinWidth(minimos[i]);
            columna.setMaxWidth(maximos[i]);
            columna.setPreferredWidth(preferidos[i]);
            columna.setCellRenderer(new veterinaria.vista.table.TableGradientCell(-1));
        }
        // Reutilizar el resaltado naranja de VetPRO en todas las columnas buscables,
        // sin reemplazar los renderizadores que ajustan el texto y el degradado.
        var alturaCodigo = EstiloHibrido.envolverColumna(tabla, 0, filtro);
        var alturaNombre = EstiloHibrido.envolverColumna(tabla, 1, filtro);
        var alturaDocumento = EstiloHibrido.envolverColumna(tabla, 2, filtro);
        // Hasta 15 registros, ajustados al espacio real y a las filas multilínea.
        var alturaRubro = compra || proveedorFactura ? EstiloHibrido.envolverColumna(tabla, 3, filtro) : (java.util.function.IntUnaryOperator) fila -> 0;
        PaginacionTablas paginas = new PaginacionTablas(tabla, filtro, 15, compra || proveedorFactura ? new int[]{0, 1, 2, 3} : new int[]{0, 1, 2});
        paginas.preservarRenderizadoresPersonalizados();
        if (clienteActivo) {
            paginas.activarBusquedaPorPrefijo();
            ToolTipManager.sharedInstance().unregisterComponent(tabla);
        }
        filtro.setLayout(new BorderLayout());
        filtro.add(paginas.getBotonLimpiar(), BorderLayout.EAST);
        cuerpo.add(filtro, "growx, hmin 34");
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setVerticalScrollBarPolicy(clienteActivo || proveedorFactura ? JScrollPane.VERTICAL_SCROLLBAR_NEVER : JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        if (clienteActivo || proveedorFactura) { scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER); scroll.setWheelScrollingEnabled(false); }
        // Un listado pequeño no necesita una ventana con espacio vacío excesivo.
        int filasIniciales = Math.max(3, Math.min(15, opciones.size()));
        int altoPreferido = filasIniciales * tabla.getRowHeight() + tabla.getTableHeader().getPreferredSize().height + 8;
        Rectangle pantalla = EstiloHibrido.areaUtilDialogo(dialogo);
        altoPreferido = Math.min(altoPreferido, Math.max(120, pantalla.height - 260));
        scroll.setPreferredSize(new Dimension(compra || proveedorFactura ? 900 : 770, altoPreferido));
        cuerpo.add(clienteActivo || proveedorFactura ? EstiloHibrido.tablaRedondeada(scroll) : scroll, "grow, w 460:pref, h 100:pref");
        if (clienteActivo || proveedorFactura) paginas.activarTamanoAdaptable();
        paginas.activarFilasMultilinea(fila -> Math.max(alturaNombre.applyAsInt(fila),
                Math.max(alturaCodigo.applyAsInt(fila), Math.max(alturaDocumento.applyAsInt(fila), alturaRubro.applyAsInt(fila)))));
        JButton cancelar = new JButton("Cancelar");
        JButton aceptar = new JButton("Seleccionar");
        EstiloHibrido.botonesSecundarios(cancelar);
        EstiloHibrido.botonesPrimarios(aceptar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", cancelar);
        EstiloHibrido.alturaAcciones(cancelar, aceptar);
        if (clienteActivo) {
            int ancho = Math.max(cancelar.getPreferredSize().width, aceptar.getPreferredSize().width);
            int alto = com.formdev.flatlaf.util.UIScale.scale(EstiloHibrido.ALTO_BOTON_ACCION);
            for (JButton b : new JButton[]{cancelar, aceptar}) { b.setPreferredSize(new Dimension(ancho, alto)); b.setMinimumSize(new Dimension(ancho, alto)); }
        }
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
        dialogo.setSize(Math.min(dialogo.getWidth(), pantalla.width - 32),
                Math.min(dialogo.getHeight(), pantalla.height - 40));
        EstiloHibrido.centrarDialogo(dialogo);
        SwingUtilities.invokeLater(filtro::requestFocusInWindow);
        dialogo.setVisible(true);
    }
}
