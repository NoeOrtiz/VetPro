package veterinaria.vista;

import veterinaria.util.ui.EstiloHibrido;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Dimension;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import veterinaria.entidad.MetodoPago;
import veterinaria.persistencia.MetodoPagoDAO;
import veterinaria.util.ui.TableLayoutSupport;
import veterinaria.servicio.ConfiguracionService;

/**
 * Panel CRUD para Métodos de Pago.
 */
public class PanelMetodosPago extends JPanel {

    private final MetodoPagoDAO dao = new MetodoPagoDAO();

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[][]{},
            new String[]{"Seleccionar", "ID", "Nombre", "Descripción", "Recargo (%)", "Descuento (%)", "Estado"}
    ) {
        @Override public boolean isCellEditable(int row, int col) { return col == 0; }
        @Override public Class<?> getColumnClass(int col) {
            if (col == 0) return Boolean.class;
            if (col == 1) return Integer.class;
            return String.class;
        }
    };

    private final JTable table = new JTable(model);

    private int filaMarcada() {
        for (int i = 0; i < model.getRowCount(); i++) {
            if (Boolean.TRUE.equals(model.getValueAt(i, 0)) && table.convertRowIndexToView(i)>=0) return i;
        }
        return -1;
    }

    private int filaObjetivo() {
        int marcada = filaMarcada();
        int vista = table.getSelectedRow();
        return marcada >= 0 ? marcada : vista<0 ? -1 : table.convertRowIndexToModel(vista);
    }

    private final JButton btnNuevo = new JButton("Agregar");
    private final JButton btnEditar = new JButton("Editar");
    private final JButton btnEliminar = new JButton("Eliminar");
    private final JButton btnRefrescar = new JButton("Actualizar");

    public PanelMetodosPago() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JLabel titulo = new JLabel("Configuración - Métodos de Pago");
        EstiloHibrido.tituloPrincipal(titulo);
        EstiloHibrido.botonesPrimarios(btnNuevo);
        EstiloHibrido.estilizarAccionOperacion(btnEditar, "editar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(btnRefrescar, "actualizar.svg");
        EstiloHibrido.botonesPeligro(btnEliminar);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", btnNuevo);
        EstiloHibrido.iconosBoton("desactivar_usuario.svg", btnEliminar);
        EstiloHibrido.alturaAcciones(btnNuevo);
        EstiloHibrido.alturaAcciones(btnEditar, btnRefrescar);
        EstiloHibrido.alturaAcciones(btnEliminar);
        table.putClientProperty("FlatLaf.styleClass", "hibridoTabla");

        JPanel top = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 0 0 4 0, fillx, wrap 1, gapy 9", "[grow,fill]"));
        top.setOpaque(false);
        top.add(titulo, "growx, wrap");

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.add(btnNuevo);
        acciones.add(btnEditar);
        acciones.add(btnEliminar);
        acciones.add(btnRefrescar);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        // La tabla ocupa el área central y se adapta al tamaño de la ventana.
        scroll.setPreferredSize(new Dimension(800, 420));
        JPanel contenido = new JPanel(new BorderLayout(0, 8));
        JPanel tablaYPie = new JPanel(new BorderLayout(0,5));
        tablaYPie.add(EstiloHibrido.tablaRedondeada(scroll),BorderLayout.CENTER);
        contenido.add(tablaYPie, BorderLayout.CENTER);
        contenido.add(acciones, BorderLayout.SOUTH);
        contenido.add(top, BorderLayout.NORTH);
        add(contenido, BorderLayout.CENTER);

        table.setRowHeight(29);
        table.setFillsViewportHeight(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(8, 2));
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        table.setCellSelectionEnabled(false);
        table.setRowSelectionAllowed(true);
        table.setColumnSelectionAllowed(false);
        table.setDefaultRenderer(Boolean.class, table.getDefaultRenderer(Boolean.class));
        model.addTableModelListener(e -> {
            if (e.getColumn() != 0 || e.getFirstRow() < 0
                    || e.getType() != javax.swing.event.TableModelEvent.UPDATE
                    || !Boolean.TRUE.equals(model.getValueAt(e.getFirstRow(), 0))) return;
            for (int i = 0; i < model.getRowCount(); i++) {
                if (i != e.getFirstRow() && Boolean.TRUE.equals(model.getValueAt(i, 0))) {
                    model.setValueAt(Boolean.FALSE, i, 0);
                }
            }
            int vista=table.convertRowIndexToView(e.getFirstRow());
            if(vista>=0) table.setRowSelectionInterval(vista,vista);
        });
        javax.swing.table.DefaultTableCellRenderer centrado = new javax.swing.table.DefaultTableCellRenderer();
        centrado.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        javax.swing.table.DefaultTableCellRenderer izquierda = new javax.swing.table.DefaultTableCellRenderer();
        izquierda.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        izquierda.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        for (int c = 0; c < table.getColumnCount(); c++) {
            if (c != 0) table.getColumnModel().getColumn(c).setCellRenderer(c == 2 || c == 3 ? izquierda : centrado);
        }
        javax.swing.table.DefaultTableCellRenderer cabecera =
                (javax.swing.table.DefaultTableCellRenderer) table.getTableHeader().getDefaultRenderer();
        cabecera.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));
        // Evitar que las descripciones largas parezcan datos cortados sin explicación.
        table.setToolTipText("Seleccione un método y presione Editar para configurar porcentajes.");

        javax.swing.JTextField buscar = new javax.swing.JTextField();
        buscar.putClientProperty("JTextField.placeholderText","Buscar método de pago");
        buscar.setPreferredSize(new java.awt.Dimension(240,34));
        veterinaria.util.PaginacionTablas paginas = new veterinaria.util.PaginacionTablas(table,buscar,10,new int[]{2,3,6},new int[]{2,3,6});
        paginas.activarBusquedaPorPrefijo();
        paginas.preservarRenderizadoresPersonalizados();
        EstiloHibrido.tablaClientes(table,6);
        table.getColumnModel().getColumn(0).setCellRenderer(new veterinaria.vista.table.TableGradientCheckBoxRenderer());
        for(int c=2;c<=5;c++){
            var renderer=new veterinaria.vista.table.TableGradientCell(0);
            renderer.setHorizontalAlignment(c<=3?javax.swing.SwingConstants.LEFT:javax.swing.SwingConstants.CENTER);
            table.getColumnModel().getColumn(c).setCellRenderer(renderer);
        }
        var altoNombre=EstiloHibrido.envolverColumnaAjustada(table,2,buscar);
        var altoDescripcion=EstiloHibrido.envolverColumnaAjustada(table,3,buscar);
        paginas.activarFilasMultilinea(fila -> Math.max(altoNombre.applyAsInt(fila),altoDescripcion.applyAsInt(fila)));
        buscar.setLayout(new BorderLayout());
        buscar.add(paginas.getBotonLimpiar(),BorderLayout.EAST);
        JPanel filaBusqueda = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 0, fillx, gapx 10", "[][grow,fill]"));
        filaBusqueda.setOpaque(false);
        filaBusqueda.add(new JLabel("Buscar:"));
        filaBusqueda.add(buscar, "h 34!, growx");
        top.add(filaBusqueda, "growx, wrap");
        top.add(crearPoliticaDescuentoEfectivo(), "growx, wrap");
        paginas.getControles().setOpaque(false);
        tablaYPie.add(paginas.getControles(),BorderLayout.SOUTH);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                int fila = table.rowAtPoint(e.getPoint()), col = table.columnAtPoint(e.getPoint());
                if(fila >= 0 && col >= 0 && table.convertColumnIndexToModel(col) != 0) {
                    model.setValueAt(Boolean.TRUE, table.convertRowIndexToModel(fila), 0);
                    table.repaint();
                }
            }
        });
        wireEvents();
        refrescarTabla();
        TableLayoutSupport.prepare(this);
    }

    private JPanel crearPoliticaDescuentoEfectivo() {
        ConfiguracionService configuracion = new ConfiguracionService();
        String clave = ConfiguracionService.KEY_VENTAS_DESCUENTO_EFECTIVO_PROPORCIONAL;
        JPanel panel = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 0, fillx, gapx 10", "[grow][][][]"));
        panel.setOpaque(false);
        JComboBox<String> politica = new JComboBox<>(new String[]{
            "Solo pago íntegro en efectivo", "Proporcional al importe asignado a efectivo"
        });
        politica.setSelectedIndex(configuracion.getBoolean(clave, false) ? 1 : 0);
        JButton guardar = new JButton("Guardar regla");
        EstiloHibrido.botonesPrimarios(guardar);
        EstiloHibrido.iconosBoton("guardar_disquete.svg",guardar);
        EstiloHibrido.alturaAcciones(guardar);
        guardar.addActionListener(e -> {
            boolean guardado = configuracion.setBoolean(clave, politica.getSelectedIndex() == 1,
                    "Aplicar el descuento de efectivo al importe asignado en pagos mixtos");
            JOptionPane.showMessageDialog(this,
                    guardado ? "Regla de descuento guardada." : "No se pudo guardar la regla de descuento.",
                    "Descuento en efectivo",
                    guardado ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        });
        panel.add(new JLabel("Descuento en efectivo:"), "cell 1 0");
        panel.add(politica, "cell 2 0, h 34!");
        panel.add(guardar, "cell 3 0, h 34!");
        return panel;
    }

    private void wireEvents() {
        btnRefrescar.addActionListener(e -> refrescarTabla());
        btnNuevo.addActionListener(e -> crearMetodoPago());
        btnEditar.addActionListener(e -> editarMetodoPagoSeleccionado());
        btnEliminar.addActionListener(e -> eliminarMetodoPagoSeleccionado());
    }

    public final void refrescarTabla() {
        model.setRowCount(0);
        List<MetodoPago> lista = dao.buscarTodos();
        for (MetodoPago m : lista) {
            model.addRow(new Object[]{Boolean.FALSE, m.getIdMetodoPago(), m.getNombre(), m.getDescripcion(),
                    formatoPorcentaje(m.getRecargoPorcentaje()), formatoPorcentaje(m.getDescuentoPorcentaje()), m.isActivo() ? "Activo" : "Inactivo"});
        }

        int[] anchos = {90, 0, 175, 300, 125, 125, 95};
        for (int i = 0; i < anchos.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
        javax.swing.table.TableColumn idCol = table.getColumnModel().getColumn(1);
        idCol.setMinWidth(0);
        idCol.setMaxWidth(0);
        idCol.setPreferredWidth(0);
        table.getColumnModel().getColumn(0).setCellRenderer(new veterinaria.vista.table.TableGradientCheckBoxRenderer());
        table.getColumnModel().getColumn(0).setCellEditor(table.getDefaultEditor(Boolean.class));
        table.getColumnModel().getColumn(0).setMinWidth(85);
        table.getColumnModel().getColumn(0).setMaxWidth(100);
        table.repaint();
    }

    private void crearMetodoPago() {
        JTextField txtNombre = new JTextField();
        JTextField txtDesc = new JTextField();
        JTextField txtRecargo = new JTextField("0,00");
        JTextField txtDescuento = new JTextField("0");

        Object[] form = {
            "Nombre:", txtNombre,
            "Descripción:", txtDesc,
            "Recargo (%):", txtRecargo,
            "Descuento (%):", txtDescuento
        };

        int op = JOptionPane.showConfirmDialog(this, form, "Agregar método de pago",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (op != JOptionPane.OK_OPTION) return;

        String nombre = txtNombre.getText().trim();
        String desc = txtDesc.getText().trim();

        if (nombre.isEmpty()) {
            JOptionPane.showMessageDialog(this, "El nombre es obligatorio.", "Validación",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        MetodoPago existe = dao.buscarPorNombre(nombre);
        if (existe != null) {
            JOptionPane.showMessageDialog(this, "Ya existe un método de pago con ese nombre.", "Validación",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!confirmarCreacionMetodoPago(nombre, desc)) return;

        MetodoPago nuevo = new MetodoPago(null, nombre, desc);
        if (!asignarPorcentajes(nuevo, txtRecargo, txtDescuento)) return;
        boolean ok = dao.crear(nuevo);

        if (!ok) {
            JOptionPane.showMessageDialog(this, "No se pudo crear el método de pago.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        refrescarTabla();
    }

    private void editarMetodoPagoSeleccionado() {
        int row = filaObjetivo();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un método de pago.", "Atención",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        Integer id = (Integer) model.getValueAt(row, 1);
        MetodoPago m = dao.buscarPorId(id);
        if (m == null) {
            JOptionPane.showMessageDialog(this, "No se encontró el registro seleccionado.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            refrescarTabla();
            return;
        }

        JTextField txtNombre = new JTextField(m.getNombre());
        JTextField txtDesc = new JTextField(m.getDescripcion() == null ? "" : m.getDescripcion());
        JTextField txtRecargo = new JTextField(formatoPorcentaje(m.getRecargoPorcentaje()));
        JTextField txtDescuento = new JTextField(formatoPorcentaje(m.getDescuentoPorcentaje()));

        Object[] form = {
            "Nombre:", txtNombre,
            "Descripción:", txtDesc,
            "Recargo (%):", txtRecargo,
            "Descuento (%):", txtDescuento
        };

        int op = JOptionPane.showConfirmDialog(this, form, "Modificar método de pago",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (op != JOptionPane.OK_OPTION) return;

        String nombre = txtNombre.getText().trim();
        String desc = txtDesc.getText().trim();

        if (nombre.isEmpty()) {
            JOptionPane.showMessageDialog(this, "El nombre es obligatorio.", "Validación",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Confirmar también cuando solo se modifican porcentajes.
        if (m.getNombre().equals(nombre) && java.util.Objects.equals(m.getDescripcion(), desc)
                && m.getRecargoPorcentaje().compareTo(leerPorcentajeSeguro(txtRecargo)) == 0
                && m.getDescuentoPorcentaje().compareTo(leerPorcentajeSeguro(txtDescuento)) == 0) {
            JOptionPane.showMessageDialog(this, "No se detectaron cambios para guardar.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "¿Guardar los cambios del método de pago?",
                "Confirmar", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        m.setNombre(nombre);
        m.setDescripcion(desc);
        if (!asignarPorcentajes(m, txtRecargo, txtDescuento)) return;

        boolean ok = dao.actualizar(m);
        if (!ok) {
            JOptionPane.showMessageDialog(this, "No se pudo actualizar el método de pago.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        refrescarTabla();
    }

    private String formatoPorcentaje(java.math.BigDecimal valor) {
        return (valor == null ? java.math.BigDecimal.ZERO : valor)
                .setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace(".", ",");
    }

    private java.math.BigDecimal leerPorcentajeSeguro(JTextField campo) {
        try {
            java.math.BigDecimal valor = new java.math.BigDecimal(campo.getText().trim().replace(",", "."));
            if (valor.signum() < 0 || valor.compareTo(new java.math.BigDecimal("100")) > 0
                    || valor.scale() > 2) throw new NumberFormatException();
            return valor;
        } catch (Exception ex) {
            return new java.math.BigDecimal("-1");
        }
    }

    private boolean asignarPorcentajes(MetodoPago metodo, JTextField recargo, JTextField descuento) {
        java.math.BigDecimal r = leerPorcentajeSeguro(recargo);
        java.math.BigDecimal d = leerPorcentajeSeguro(descuento);
        if (r.signum() < 0 || d.signum() < 0) {
            JOptionPane.showMessageDialog(this, "Ingresá porcentajes entre 0 y 100, con hasta 2 decimales.",
                    "Porcentaje inválido", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        metodo.setRecargoPorcentaje(r);
        metodo.setDescuentoPorcentaje(d);
        return true;
    }

    private boolean confirmarCreacionMetodoPago(String nombre, String descripcion) {
        String msg = "<html><body style='width:320px'>"
                + "<p>Se creará el siguiente método de pago:</p>"
                + "<b>Nombre:</b> " + escapeHtml(nombre) + "<br>"
                + "<b>Descripción:</b> " + escapeHtml(descripcion)
                + "<br><br><b>¿Desea confirmar?</b></body></html>";

        int op = JOptionPane.showConfirmDialog(this, msg,
                "Confirmar creación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        return op == JOptionPane.YES_OPTION;
    }

    private boolean confirmarEdicionMetodoPago(String nombreOriginal, String nombreNuevo,
                                               String descripcionOriginal, String descripcionNueva) {
        StringBuilder msg = new StringBuilder("<html><body style='width:360px'>");
        msg.append("<p>Se modificarán los siguientes datos:</p>");
        int cambios = 0;
        cambios += appendCambio(msg, "Nombre", nombreOriginal, nombreNuevo);
        cambios += appendCambio(msg, "Descripción", descripcionOriginal, descripcionNueva);

        if (cambios == 0) {
            JOptionPane.showMessageDialog(this, "No se detectaron cambios para guardar.",
                    "Sin cambios", JOptionPane.INFORMATION_MESSAGE);
            return false;
        }

        msg.append("<br><b>¿Desea confirmar los cambios?</b></body></html>");
        int op = JOptionPane.showConfirmDialog(this, msg.toString(),
                "Confirmar edición",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        return op == JOptionPane.YES_OPTION;
    }

    private int appendCambio(StringBuilder sb, String campo, String valorOriginal, String valorNuevo) {
        String original = safe(valorOriginal);
        String nuevo = safe(valorNuevo);
        if (original.equals(nuevo)) {
            return 0;
        }
        sb.append("• <b>").append(escapeHtml(campo)).append(":</b> ")
          .append(escapeHtml(original))
          .append(" → ")
          .append(escapeHtml(nuevo))
          .append("<br>");
        return 1;
    }

    private String safe(String valor) {
        if (valor == null || valor.trim().isEmpty()) return "(vacío)";
        return valor.trim();
    }

    private String escapeHtml(String valor) {
        return safe(valor)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private void eliminarMetodoPagoSeleccionado() {
        int row = filaObjetivo();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un método de pago.", "Atención",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        Integer id = (Integer) model.getValueAt(row, 1);

        int op = JOptionPane.showConfirmDialog(this,
                "¿Seguro que desea eliminar el método de pago seleccionado?",
                "Confirmar eliminación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (op != JOptionPane.YES_OPTION) return;

        boolean ok = dao.eliminarPorId(id);
        if (!ok) {
            JOptionPane.showMessageDialog(this, "No se pudo eliminar (puede estar en uso).", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        refrescarTabla();
    }
}
