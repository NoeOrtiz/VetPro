package veterinaria.vista.componentes;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import veterinaria.entidad.StockMovimientoTipo;
import veterinaria.persistencia.ProductoDAO;
import veterinaria.persistencia.ReciboDAO;
import veterinaria.servicio.ComprobantePdfService;
import veterinaria.servicio.StockMovimientoService;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.table.TableGradientCell;

public class DetalleStockProductoDialog extends JDialog {

    private final DefaultTableModel modelo = modelo("Fecha", "Movimiento", "Cantidad", "Saldo anterior",
            "Saldo resultante", "Operador", "Motivo", "Comprobante", "ID de recibo");
    private final JTable tabla = tabla(modelo);
    private final JButton abrir = new JButton("Abrir comprobante");
    private final SimpleDateFormat fecha = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
    private final NumberFormat moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-AR"));

    public DetalleStockProductoDialog(Window owner, Integer idProducto) {
        super(owner, "Movimientos de stock", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JLabel titulo = new JLabel("Movimientos de stock");
        EstiloHibrido.tituloPrincipal(titulo);
        EstiloHibrido.titulos(titulo);
        JLabel estado = new JLabel();
        try {
            var producto = new ProductoDAO().buscarPorId(idProducto);
            if (producto != null) {
                titulo.setText("Movimientos de stock — " + producto.getCodigo() + " — " + producto.getNombre());
            }
            cargarMovimientos(idProducto);
            if (modelo.getRowCount() == 0) {
                estado.setText("No hay movimientos registrados para este producto.");
            }
        } catch (RuntimeException ex) {
            modelo.setRowCount(0);
            estado.setText("No se pudieron cargar los movimientos de este producto.");
        }

        tabla.removeColumn(tabla.getColumnModel().getColumn(8));
        int[] anchos = {155, 130, 68, 87, 96, 145, 200, 120};
        for (int i = 0; i < anchos.length; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        JScrollPane scroll = new JScrollPane(tabla, JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        PaginacionTablas paginas = paginar(tabla);
        paginas.activarFilasMultilinea(EstiloHibrido.envolverColumnaAjustada(tabla, 6, null));
        tabla.getSelectionModel().addListSelectionListener(e -> abrir.setEnabled(reciboSeleccionado() != null));
        abrir.setEnabled(false);
        abrir.addActionListener(e -> {
            Long id = reciboSeleccionado();
            if (id != null) mostrarComprobante(id);
        });

        JButton cerrar = new JButton("Cerrar");
        cerrar.addActionListener(e -> dispose());
        JPanel pie = new JPanel(new BorderLayout());
        pie.add(paginas.getControles(), BorderLayout.CENTER);
        pie.add(acciones(abrir, cerrar), BorderLayout.EAST);

        JPanel contenido = contenido();
        JPanel encabezado = new JPanel(new BorderLayout(0, 4));
        encabezado.add(titulo, BorderLayout.NORTH);
        if (!estado.getText().isEmpty()) encabezado.add(estado, BorderLayout.SOUTH);
        contenido.add(encabezado, BorderLayout.NORTH);
        contenido.add(EstiloHibrido.tablaRedondeada(scroll), BorderLayout.CENTER);
        contenido.add(pie, BorderLayout.SOUTH);
        mostrarContenido(this, contenido, 1120, 485);
    }

    private void cargarMovimientos(int idProducto) {
        for (var movimiento : new StockMovimientoService().listarPorProducto(idProducto, 0)) {
            var usuario = movimiento.getUsuario();
            var persona = usuario == null ? null : usuario.getPersona();
            String operador = persona == null ? "—" : (persona.getNombre() + " " + persona.getApellido()).trim();
            Long recibo = movimiento.getRecibo() == null ? null : movimiento.getRecibo().getIdRecibo();
            var recepcion = movimiento.getCompraRecepcion();
            String comprobante = recibo != null ? "Recibo #" + recibo
                    : recepcion != null ? "Recepción #" + recepcion.getIdCompraRecepcion() : "—";
            modelo.addRow(new Object[]{
                movimiento.getFecha() == null ? "—" : fecha.format(movimiento.getFecha()),
                tipo(movimiento.getTipo()), movimiento.getCantidad(), movimiento.getStockAntes(),
                movimiento.getStockDespues(), operador, movimiento.getObservacion(), comprobante, recibo
            });
        }
    }

    private static String tipo(StockMovimientoTipo tipo) {
        if (tipo == null) return "—";
        return switch (tipo) {
            case STOCK_INICIAL -> "Stock inicial";
            case ENTRADA_COMPRA -> "Compra";
            case SALIDA_VENTA -> "Venta";
            case AJUSTE_POSITIVO -> "Ajuste de entrada";
            case AJUSTE_NEGATIVO -> "Ajuste de salida";
        };
    }

    private Long reciboSeleccionado() {
        int fila = tabla.getSelectedRow();
        return fila < 0 ? null : (Long) modelo.getValueAt(tabla.convertRowIndexToModel(fila), 8);
    }

    private void mostrarComprobante(long id) {
        try {
            var recibo = new ReciboDAO().obtenerReciboConDetalles(id);
            if (recibo == null) {
                JOptionPane.showMessageDialog(this, "No se encontró el recibo seleccionado.", "Comprobante",
                        JOptionPane.ERROR_MESSAGE);
                return;
            }
            var cliente = recibo.getCliente();
            String nombre = "Consumidor final";
            if (cliente != null) {
                var persona = cliente.getPersona();
                if (cliente.getRazonSocial() != null && !cliente.getRazonSocial().isBlank()) {
                    nombre = cliente.getRazonSocial();
                } else if (persona != null) {
                    nombre = (persona.getNombre() + " " + persona.getApellido()).trim();
                } else {
                    nombre = "Cliente #" + cliente.getIdCliente();
                }
            }

            JDialog detalle = new JDialog(this, "Recibo #" + id, ModalityType.APPLICATION_MODAL);
            detalle.setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            JLabel cabecera = new JLabel("Cliente: " + nombre);
            EstiloHibrido.titulos(cabecera);
            DefaultTableModel productos = modelo("Código", "Producto", "Cantidad", "Total");
            for (var item : recibo.getProductos()) {
                var producto = item.getProducto();
                productos.addRow(new Object[]{producto.getCodigo(), producto.getNombre(),
                    item.getCantidad(), importe(item.getTotalCantidad())});
            }
            JTable items = tabla(productos);
            items.getColumnModel().getColumn(1).setPreferredWidth(260);
            JScrollPane scroll = new JScrollPane(items, JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                    JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            PaginacionTablas paginas = paginar(items);
            paginas.activarFilasMultilinea(EstiloHibrido.envolverColumnaAjustada(items, 1, null));
            JButton cerrar = new JButton("Cerrar");
            cerrar.addActionListener(e -> detalle.dispose());
            JButton pdf = new JButton("Abrir PDF");
            pdf.addActionListener(e -> abrirPdf(detalle, id));
            JPanel acciones = acciones(pdf, cerrar);
            acciones.add(new JLabel("Total: " + importe(recibo.getTotalRecibo())), 0);
            JPanel pie = new JPanel(new BorderLayout());
            pie.add(paginas.getControles(), BorderLayout.CENTER);
            pie.add(acciones, BorderLayout.EAST);

            JPanel contenido = contenido();
            contenido.add(cabecera, BorderLayout.NORTH);
            contenido.add(EstiloHibrido.tablaRedondeada(scroll), BorderLayout.CENTER);
            contenido.add(pie, BorderLayout.SOUTH);
            mostrarContenido(detalle, contenido, 720, 370);
            detalle.setVisible(true);
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo consultar el comprobante.", "Comprobante",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private static void abrirPdf(JDialog padre, long id) {
        try {
            ComprobantePdfService servicio = new ComprobantePdfService();
            servicio.abrirArchivo(servicio.generarReciboVentaPdf(id));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(padre, "No se pudo abrir el PDF del recibo.", "Comprobante",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private String importe(BigDecimal monto) {
        return monto == null ? "—" : moneda.format(monto);
    }

    private static DefaultTableModel modelo(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int fila, int columna) {
                return false;
            }
        };
    }

    private static JTable tabla(DefaultTableModel modelo) {
        JTable tabla = new JTable(modelo) {
            @Override
            public String getToolTipText(java.awt.event.MouseEvent e) {
                int fila = rowAtPoint(e.getPoint());
                int columna = columnAtPoint(e.getPoint());
                return fila < 0 || columna < 0 ? null : java.util.Objects.toString(getValueAt(fila, columna), null);
            }
        };
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        EstiloHibrido.tablaClientes(tabla, -1);
        tabla.getColumnModel().getColumn(0).setCellRenderer(new TableGradientCell(0));
        return tabla;
    }

    private static PaginacionTablas paginar(JTable tabla) {
        var ordenador = new TableRowSorter<>(tabla.getModel());
        for (int columna = 0; columna < tabla.getModel().getColumnCount(); columna++) {
            ordenador.setSortable(columna, false);
        }
        tabla.setRowSorter(ordenador);
        PaginacionTablas paginas = new PaginacionTablas(tabla, new JTextField(), 10);
        paginas.preservarRenderizadoresPersonalizados();
        return paginas;
    }

    private static JPanel acciones(JButton principal, JButton cerrar) {
        EstiloHibrido.botonesPrimarios(principal);
        EstiloHibrido.botonesSecundarios(cerrar);
        EstiloHibrido.alturaAcciones(principal, cerrar);
        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(principal);
        acciones.add(cerrar);
        return acciones;
    }

    private static JPanel contenido() {
        JPanel contenido = new JPanel(new BorderLayout(0, 10));
        contenido.setBorder(BorderFactory.createEmptyBorder(12, 14, 10, 14));
        return contenido;
    }

    private static void mostrarContenido(JDialog dialogo, JPanel contenido, int ancho, int alto) {
        dialogo.setContentPane(contenido);
        var area = EstiloHibrido.areaUtilDialogo(dialogo);
        contenido.setPreferredSize(new Dimension(Math.min(ancho, area.width - 36), Math.min(alto, area.height - 56)));
        dialogo.pack();
        EstiloHibrido.centrarDialogo(dialogo);
    }

    public static void mostrar(Window owner, Integer idProducto) {
        new DetalleStockProductoDialog(owner, idProducto).setVisible(true);
    }
}
