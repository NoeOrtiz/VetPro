package veterinaria.vista;

import veterinaria.util.ui.EstiloHibrido;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Dimension;
import java.util.List;
import java.math.BigDecimal;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableModel;
import veterinaria.entidad.Rubro;
import veterinaria.persistencia.RubroDAO;

/**
 * Panel CRUD para Rubros (catálogo) con Stock Mínimo Default.
 *
 * Regla de negocio (sugerido):
 * - Si producto.stock_minimo > 0 se usa ese valor.
 * - Si producto.stock_minimo = 0 se usa rubro.stock_minimo_default.
 */
public class PanelRubros extends JPanel {

    private final RubroDAO dao = new RubroDAO();

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[][]{},
            new String[]{"ID", "Nombre", "Stock mínimo por defecto", "% Ganancia", "Activo"}
    ) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
        @Override public Class<?> getColumnClass(int col) {
            switch (col) {
                case 0: return Integer.class;
                case 2: return Integer.class;
                case 4: return Boolean.class;
                default: return String.class;
            }
        }
    };

    private final JTable table = new JTable(model);

    private final JButton btnNuevo = new JButton("Agregar");
    private final JButton btnEditar = new JButton("Modificar");
    private final JButton btnActivarDesactivar = new JButton("Activar/Desactivar");
    private final JButton btnSincronizar = new JButton("Sincronizar desde Productos");
    private final JButton btnRefrescar = new JButton("Actualizar");

    public PanelRubros() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JLabel titulo = new JLabel("Configuración - Rubros");
        EstiloHibrido.tituloPrincipal(titulo);
        EstiloHibrido.botonesPrimarios(btnNuevo);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", btnNuevo);
        EstiloHibrido.estilizarAccionOperacion(btnEditar, "editar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(btnActivarDesactivar, "desactivar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(btnSincronizar, "actualizar.svg");
        EstiloHibrido.estilizarAccionOperacion(btnRefrescar, "actualizar.svg");
        EstiloHibrido.alturaAcciones(btnNuevo, btnEditar, btnActivarDesactivar, btnSincronizar, btnRefrescar);
        table.putClientProperty("FlatLaf.styleClass", "hibridoTabla");

        JPanel top = new JPanel(new BorderLayout());
        top.add(titulo, BorderLayout.WEST);

        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.setOpaque(false);
        acciones.add(btnEditar);
        acciones.add(btnActivarDesactivar);
        acciones.add(btnSincronizar);
        acciones.add(btnRefrescar);
        acciones.add(btnNuevo);

        add(top, BorderLayout.NORTH);
        table.setRowHeight(32);
        table.setIntercellSpacing(new Dimension(12, 3));
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(1).setPreferredWidth(240);
        table.getColumnModel().getColumn(2).setPreferredWidth(190);
        table.getColumnModel().getColumn(3).setPreferredWidth(170);
        table.getColumnModel().getColumn(4).setPreferredWidth(100);
        javax.swing.table.DefaultTableCellRenderer numericRenderer = new javax.swing.table.DefaultTableCellRenderer();
        numericRenderer.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        table.getColumnModel().getColumn(2).setCellRenderer(numericRenderer);
        table.getColumnModel().getColumn(3).setCellRenderer(numericRenderer);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(800, 420));
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        JPanel tableArea = new JPanel(new BorderLayout(0, 4));
        tableArea.setOpaque(false);
        tableArea.add(EstiloHibrido.tablaRedondeada(scroll), BorderLayout.CENTER);
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.add(tableArea, BorderLayout.CENTER);
        content.add(acciones, BorderLayout.SOUTH);
        add(content, BorderLayout.CENTER);
        javax.swing.JTextField buscar = new javax.swing.JTextField();
        buscar.putClientProperty("JTextField.placeholderText","Buscar rubro");
        buscar.setPreferredSize(new java.awt.Dimension(240,34));
        veterinaria.util.PaginacionTablas paginas = new veterinaria.util.PaginacionTablas(table,buscar,10,new int[]{1,2,3,4},new int[]{1,2,3,4});
        paginas.activarBusquedaPorPrefijo();
        paginas.preservarRenderizadoresPersonalizados();
        EstiloHibrido.tablaClientes(table,-1);
        var altoNombre=EstiloHibrido.envolverColumnaAjustada(table,1,buscar);
        for(int c=2;c<=3;c++){
            var renderer=new veterinaria.vista.table.TableGradientCell(-1);
            renderer.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
            table.getColumnModel().getColumn(c).setCellRenderer(renderer);
        }
        table.getColumnModel().getColumn(4).setCellRenderer(new EstadoActivoRenderer());
        paginas.activarFilasMultilinea(altoNombre);
        buscar.setLayout(new BorderLayout());
        buscar.add(paginas.getBotonLimpiar(),BorderLayout.EAST);
        content.add(buscar,BorderLayout.NORTH);
        paginas.getControles().setOpaque(false);
        tableArea.add(paginas.getControles(),BorderLayout.SOUTH);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        table.setCellSelectionEnabled(false);
        table.setRowSelectionAllowed(true);
        table.setColumnSelectionAllowed(false);
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) actualizarAcciones(); });

        wireEvents();
        refrescarTabla();
    }

    private void actualizarAcciones() {
        boolean seleccionada = table.getSelectedRow() >= 0;
        btnEditar.setEnabled(seleccionada);
        btnActivarDesactivar.setEnabled(seleccionada);
    }

    /** Casilla informativa: el estado no controla el resaltado de la fila. */
    private static final class EstadoActivoRenderer extends JPanel implements javax.swing.table.TableCellRenderer {
        private final javax.swing.JCheckBox check = new javax.swing.JCheckBox();
        private boolean seleccion;
        private int offset, ancho;
        private java.awt.Color inicio, fin, fondo;

        EstadoActivoRenderer() {
            super(new BorderLayout());
            setOpaque(false);
            check.setOpaque(false);
            check.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
            check.setFocusable(false);
            add(check, BorderLayout.CENTER);
        }

        @Override public java.awt.Component getTableCellRendererComponent(JTable tabla, Object valor,
                boolean selected, boolean foco, int fila, int columna) {
            check.setSelected(Boolean.TRUE.equals(valor));
            check.setEnabled(tabla.isEnabled());
            seleccion = selected;
            offset = -tabla.getCellRect(fila, columna, true).x;
            ancho = tabla.getWidth();
            inicio = veterinaria.vista.table.TableRowAppearance.inicio(tabla);
            fin = veterinaria.vista.table.TableRowAppearance.fin(tabla);
            fondo = veterinaria.vista.table.TableRowAppearance.fondo(tabla, fila);
            return this;
        }

        @Override protected void paintComponent(java.awt.Graphics g) {
            veterinaria.vista.table.TableRowAppearance.pintar(g, getWidth(), getHeight(),
                    seleccion, offset, ancho, inicio, fin, fondo);
            super.paintComponent(g);
        }
    }

    private void wireEvents() {
        btnRefrescar.addActionListener(e -> refrescarTabla());
        btnNuevo.addActionListener(e -> crearRubro());
        btnEditar.addActionListener(e -> editarRubroSeleccionado());
        btnActivarDesactivar.addActionListener(e -> toggleActivoSeleccionado());
        btnSincronizar.addActionListener(e -> sincronizarDesdeProductos());
    }

    public final void refrescarTabla() {
        model.setRowCount(0);
        List<Rubro> lista = dao.listarTodos();
        for (Rubro r : lista) {
            model.addRow(new Object[]{
                r.getIdRubro(),
                r.getNombre(),
                r.getStockMinimoDefault(),
                r.getPorcentajeGanancia() == null ? "" : r.getPorcentajeGanancia().stripTrailingZeros().toPlainString(),
                r.isActivo()
            });
        }

        // Ocultar ID visualmente (se queda en el modelo)
        try {
            javax.swing.table.TableColumn colId = table.getColumnModel().getColumn(0);
            colId.setMinWidth(0);
            colId.setMaxWidth(0);
            colId.setPreferredWidth(0);
        } catch (Exception ignore) {}
        actualizarAcciones();
    }

    private void crearRubro() {
        JTextField txtNombre = new JTextField();
        JSpinner spMin = new JSpinner(new SpinnerNumberModel(0, 0, 999999, 1));

        JTextField txtGanancia = new JTextField(12);
        Object[] form = {
            "Nombre:", txtNombre,
            "Stock mínimo por defecto:", spMin,
            "% Ganancia (vacío = global):", txtGanancia
        };

        int op = JOptionPane.showConfirmDialog(this, form, "Agregar rubro",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        String nombre = txtNombre.getText().trim();
        int stockMin = (Integer) spMin.getValue();

        if (nombre.isEmpty()) {
            JOptionPane.showMessageDialog(this, "El nombre es obligatorio.", "Validación",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        Rubro existe = dao.buscarPorNombre(nombre);
        if (existe != null) {
            JOptionPane.showMessageDialog(this, "Ya existe un rubro con ese nombre.", "Validación",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        BigDecimal ganancia;
        try {
            ganancia = leerGanancia(txtGanancia.getText());
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validación", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!confirmarCreacionRubro(nombre, stockMin, ganancia)) return;

        Rubro r = new Rubro();
        r.setNombre(nombre);
        r.setStockMinimoDefault(stockMin);
        r.setPorcentajeGanancia(ganancia);
        r.setActivo(true);

        boolean ok = dao.crear(r);
        if (!ok) {
            JOptionPane.showMessageDialog(this, "No se pudo crear el rubro.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        refrescarTabla();
    }

    private void editarRubroSeleccionado() {
        int row = table.getSelectedRow();
        if(row>=0) row=table.convertRowIndexToModel(row);
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un rubro.", "Atención",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        Integer id = (Integer) model.getValueAt(row, 0);
        Rubro r = dao.buscarPorId(id);
        if (r == null) {
            JOptionPane.showMessageDialog(this, "No se encontró el rubro seleccionado.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            refrescarTabla();
            return;
        }

        JTextField txtNombre = new JTextField(r.getNombre());
        JSpinner spMin = new JSpinner(new SpinnerNumberModel(r.getStockMinimoDefault(), 0, 999999, 1));

        JTextField txtGanancia = new JTextField(
                r.getPorcentajeGanancia() == null ? "" : r.getPorcentajeGanancia().stripTrailingZeros().toPlainString(), 12);
        Object[] form = {
            "Nombre:", txtNombre,
            "Stock mínimo por defecto:", spMin,
            "% Ganancia (vacío = global):", txtGanancia
        };

        int op = JOptionPane.showConfirmDialog(this, form, "Modificar rubro",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        String nombre = txtNombre.getText().trim();
        int stockMin = (Integer) spMin.getValue();

        if (nombre.isEmpty()) {
            JOptionPane.showMessageDialog(this, "El nombre es obligatorio.", "Validación",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        Rubro otro = dao.buscarPorNombre(nombre);
        if (otro != null && !otro.getIdRubro().equals(r.getIdRubro())) {
            JOptionPane.showMessageDialog(this, "Ya existe otro rubro con ese nombre.", "Validación",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        BigDecimal ganancia;
        try {
            ganancia = leerGanancia(txtGanancia.getText());
        } catch (IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validación", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!confirmarEdicionRubro(r.getNombre(), nombre, r.getStockMinimoDefault(), stockMin,
                r.getPorcentajeGanancia(), ganancia)) return;

        r.setNombre(nombre);
        r.setStockMinimoDefault(stockMin);
        r.setPorcentajeGanancia(ganancia);

        boolean ok = dao.actualizar(r);
        if (!ok) {
            JOptionPane.showMessageDialog(this, "No se pudo actualizar el rubro.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        refrescarTabla();
    }

    private boolean confirmarCreacionRubro(String nombre, int stockMinimoDefault, BigDecimal ganancia) {
        String msg = "<html><body style='width:320px'>"
                + "<p>Se creará el siguiente rubro:</p>"
                + "<b>Nombre:</b> " + escapeHtml(nombre) + "<br>"
                + "<b>Stock mínimo por defecto:</b> " + stockMinimoDefault
                + "<br><b>Ganancia:</b> " + textoGanancia(ganancia)
                + "<br><br><b>¿Desea confirmar?</b></body></html>";

        int op = JOptionPane.showConfirmDialog(this, msg,
                "Confirmar creación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        return op == JOptionPane.YES_OPTION;
    }

    private boolean confirmarEdicionRubro(String nombreOriginal, String nombreNuevo,
                                          int stockMinOriginal, int stockMinNuevo,
                                          BigDecimal gananciaOriginal, BigDecimal gananciaNueva) {
        StringBuilder msg = new StringBuilder("<html><body style='width:360px'>");
        msg.append("<p>Se modificarán los siguientes datos:</p>");
        int cambios = 0;
        cambios += appendCambio(msg, "Nombre", nombreOriginal, nombreNuevo);
        cambios += appendCambio(msg, "Stock mínimo por defecto", String.valueOf(stockMinOriginal), String.valueOf(stockMinNuevo));

        cambios += appendCambio(msg, "% Ganancia", textoGanancia(gananciaOriginal), textoGanancia(gananciaNueva));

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

    private static BigDecimal leerGanancia(String texto) {
        String valor = texto == null ? "" : texto.trim();
        if (valor.isEmpty()) return null;
        try {
            BigDecimal porcentaje = new BigDecimal(valor.replace(",", "."));
            if (porcentaje.signum() < 0 || porcentaje.compareTo(new BigDecimal("999")) > 0) {
                throw new IllegalArgumentException("La ganancia debe estar entre 0 y 999 %.");
            }
            return porcentaje;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Porcentaje inválido. Ejemplo: 50 o 37,5.");
        }
    }

    private static String textoGanancia(BigDecimal porcentaje) {
        return porcentaje == null ? "Global" : porcentaje.stripTrailingZeros().toPlainString() + " %";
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

    private void toggleActivoSeleccionado() {
        int row = table.getSelectedRow();
        if(row>=0) row=table.convertRowIndexToModel(row);
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un rubro.", "Atención",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        Integer id = (Integer) model.getValueAt(row, 0);
        Rubro r = dao.buscarPorId(id);
        if (r == null) {
            JOptionPane.showMessageDialog(this, "No se encontró el rubro seleccionado.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            refrescarTabla();
            return;
        }

        boolean nuevoEstado = !r.isActivo();
        int op = JOptionPane.showConfirmDialog(this,
                "¿Seguro que desea " + (nuevoEstado ? "ACTIVAR" : "DESACTIVAR") + " el rubro '" + r.getNombre() + "'?",
                "Confirmar",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (op != JOptionPane.YES_OPTION) return;

        r.setActivo(nuevoEstado);
        boolean ok = dao.actualizar(r);
        if (!ok) {
            JOptionPane.showMessageDialog(this, "No se pudo actualizar el estado del rubro.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        refrescarTabla();
    }

    private void sincronizarDesdeProductos() {
        int op = JOptionPane.showConfirmDialog(this,
                "Esto creará rubros activos (stock mínimo default=0) a partir de valores existentes en productos.\n\n¿Continuar?",
                "Sincronizar",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (op != JOptionPane.YES_OPTION) return;

        int insertados = dao.sincronizarDesdeProductos();
        JOptionPane.showMessageDialog(this,
                "Sincronización finalizada. Rubros insertados: " + insertados,
                "OK",
                JOptionPane.INFORMATION_MESSAGE);
        refrescarTabla();
    }
}
