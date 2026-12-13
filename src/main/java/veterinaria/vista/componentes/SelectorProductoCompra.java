package veterinaria.vista.componentes;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.Producto;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.table.TableGradientCell;

/** Selector de productos de compra, con el patrón de búsqueda y paginación de VetPRO. */
public final class SelectorProductoCompra {
    private SelectorProductoCompra() {}

    public static void abrir(Component padre, List<Producto> productos, Consumer<Producto> aceptar) {
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(padre),
                "Buscar producto para compra", Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel cuerpo = new JPanel(new MigLayout("insets 16, fill, wrap 1, gapy 10",
                "[grow,fill]", "[][][][grow,fill][]"));
        JTextField busqueda = new JTextField();
        busqueda.putClientProperty("JTextField.placeholderText", "Código o nombre");
        NumberFormat moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-AR"));
        DefaultTableModel modelo = new DefaultTableModel(
                new String[]{"Código", "Producto", "Rubro", "Stock", "Costo de referencia"}, 0) {
            @Override public boolean isCellEditable(int fila, int columna) { return false; }
        };
        for (Producto p : productos) {
            modelo.addRow(new Object[]{p.getCodigo(), p.getNombre(), p.getRubro(),
                Objects.requireNonNullElse(p.getStock(), 0),
                p.getPrecioCosto() == null ? "—" : moneda.format(p.getPrecioCosto())});
        }
        JTable tabla = new JTable(modelo);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setFillsViewportHeight(true);
        EstiloHibrido.tablaClientes(tabla, -1);
        tabla.setRowHeight(32);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        int[] anchos = {90, 280, 165, 80, 155};
        int[] minimos = {65, 140, 95, 55, 115};
        for (int i = 0; i < anchos.length; i++) {
            var columna = tabla.getColumnModel().getColumn(i);
            columna.setMinWidth(minimos[i]);
            columna.setPreferredWidth(anchos[i]);
            columna.setCellRenderer(new TableGradientCell(-1));
        }
        var alturaCodigo = EstiloHibrido.envolverColumna(tabla, 0, busqueda);
        var alturaProducto = EstiloHibrido.envolverColumna(tabla, 1, busqueda);
        var alturaRubro = EstiloHibrido.envolverColumna(tabla, 2, busqueda);
        PaginacionTablas paginas = new PaginacionTablas(tabla, busqueda, 8, 0, 1);
        paginas.preservarRenderizadoresPersonalizados();
        busqueda.setLayout(new BorderLayout());
        busqueda.add(paginas.getBotonLimpiar(), BorderLayout.EAST);
        JButton buscar = new JButton("Buscar");
        EstiloHibrido.botonesPrimarios(buscar);
        EstiloHibrido.iconosBoton("buscar_primario.svg", buscar);
        EstiloHibrido.alturaAcciones(buscar);
        buscar.addActionListener(e -> paginas.actualizar());
        JPanel filaBusqueda = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill][]"));
        filaBusqueda.add(new JLabel("Código o nombre:"));
        filaBusqueda.add(busqueda, "h 34!");
        filaBusqueda.add(buscar, "h 34!");
        cuerpo.add(filaBusqueda, "growx");

        JComboBox<String> rubro = new JComboBox<>();
        JComboBox<String> proveedor = new JComboBox<>();
        rubro.addItem("Todos");
        proveedor.addItem("Todos");
        productos.stream().map(p -> limpio(p.getRubro())).filter(s -> !s.isBlank())
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).forEach(rubro::addItem);
        productos.stream().map(SelectorProductoCompra::nombreProveedor).filter(s -> !s.isBlank())
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).forEach(proveedor::addItem);
        Runnable filtrar = () -> {
            tabla.clearSelection();
            paginas.establecerFiltroAdicional(fila -> {
                Producto p = productos.get(fila);
                return (rubro.getSelectedIndex() == 0 || Objects.equals(rubro.getSelectedItem(), limpio(p.getRubro())))
                    && (proveedor.getSelectedIndex() == 0 || Objects.equals(proveedor.getSelectedItem(), nombreProveedor(p)));
            });
        };
        rubro.addActionListener(e -> filtrar.run());
        proveedor.addActionListener(e -> filtrar.run());
        JPanel filtros = new JPanel(new MigLayout("insets 0, fillx", "[][grow,fill][][grow,fill]"));
        filtros.add(new JLabel("Rubro:"));
        filtros.add(rubro, "h 34!");
        filtros.add(new JLabel("Proveedor:"));
        filtros.add(proveedor, "h 34!");
        cuerpo.add(filtros, "growx");
        cuerpo.add(new JLabel("Productos activos, incluyendo stock cero. El costo puede modificarse en la orden."));
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        Rectangle pantalla = EstiloHibrido.areaUtilDialogo(dialogo);
        int alto = Math.min(8 * tabla.getRowHeight() + tabla.getTableHeader().getPreferredSize().height + 8,
                Math.max(110, pantalla.height - 270));
        scroll.setPreferredSize(new Dimension(900, alto));
        cuerpo.add(EstiloHibrido.tablaRedondeada(scroll), "grow, wmin 500, hmin 100");
        paginas.activarFilasMultilinea(fila -> Math.max(alturaCodigo.applyAsInt(fila),
                Math.max(alturaProducto.applyAsInt(fila), alturaRubro.applyAsInt(fila))));

        JButton cancelar = new JButton("Cancelar");
        JButton seleccionar = new JButton("Seleccionar");
        EstiloHibrido.botonesSecundarios(cancelar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", cancelar);
        EstiloHibrido.botonesPrimarios(seleccionar);
        EstiloHibrido.alturaAcciones(cancelar, seleccionar);
        seleccionar.setEnabled(false);
        tabla.getSelectionModel().addListSelectionListener(e -> seleccionar.setEnabled(tabla.getSelectedRow() >= 0));
        cancelar.addActionListener(e -> dialogo.dispose());
        seleccionar.addActionListener(e -> {
            int fila = tabla.getSelectedRow();
            if (fila < 0) return;
            Producto p = productos.get(tabla.convertRowIndexToModel(fila));
            aceptar.accept(p);
            dialogo.dispose();
        });
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)
                        && tabla.rowAtPoint(e.getPoint()) >= 0) seleccionar.doClick();
            }
        });
        busqueda.addActionListener(e -> {
            paginas.actualizar();
            String consulta = busqueda.getText().strip();
            for (int fila = 0; fila < tabla.getRowCount(); fila++) {
                if (!consulta.isBlank() && consulta.equalsIgnoreCase(limpio(tabla.getValueAt(fila, 0)))) {
                    tabla.setRowSelectionInterval(fila, fila);
                    seleccionar.doClick();
                    return;
                }
            }
            if (tabla.getRowCount() == 1) {
                tabla.setRowSelectionInterval(0, 0);
                seleccionar.doClick();
            }
        });
        JPanel pie = new JPanel(new MigLayout("insets 0, fillx", "[grow][][]"));
        pie.add(paginas.getControles(), "align center");
        pie.add(cancelar);
        pie.add(seleccionar);
        cuerpo.add(pie, "growx");
        dialogo.setContentPane(cuerpo);
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),
                KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialogo.pack();
        dialogo.setSize(Math.min(dialogo.getWidth(), pantalla.width - 32),
                Math.min(dialogo.getHeight(), pantalla.height - 40));
        EstiloHibrido.centrarDialogo(dialogo);
        SwingUtilities.invokeLater(busqueda::requestFocusInWindow);
        dialogo.setVisible(true);
    }

    private static String limpio(Object valor) { return Objects.toString(valor, "").trim(); }

    private static String nombreProveedor(Producto p) {
        return p.getProveedor() == null ? "" : limpio(p.getProveedor().getRazonSocial());
    }
}
