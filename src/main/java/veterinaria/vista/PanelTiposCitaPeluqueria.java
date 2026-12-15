package veterinaria.vista;

import veterinaria.util.ui.EstiloHibrido;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Dimension;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import veterinaria.entidad.TipoCitaPeluqueria;
import veterinaria.servicio.TipoCitaPeluqueriaService;

public class PanelTiposCitaPeluqueria extends JPanel {

    private final TipoCitaPeluqueriaService service = new TipoCitaPeluqueriaService();

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", "Orden", "Descripción", "Precio", "Activo"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 0) return Integer.class;
            if (columnIndex == 1) return Integer.class;
            if (columnIndex == 3) return String.class;
            if (columnIndex == 4) return Boolean.class;
            return String.class;
        }
    };

    private final JTable table = new JTable(model);

    private final JButton btnNuevo = new JButton("Nuevo");
    private final JButton btnEditar = new JButton("Editar");
    private final JButton btnDesactivar = new JButton("Desactivar");
    private final JButton btnActivar = new JButton("Activar");
    private final JButton btnSubir = new JButton("Subir");
    private final JButton btnBajar = new JButton("Bajar");
    private final JButton btnOrden = new JButton("Cambiar orden");
    private final JButton btnRefrescar = new JButton("Actualizar");

    public PanelTiposCitaPeluqueria() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        EstiloHibrido.botonesPrimarios(btnNuevo);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", btnNuevo);
        EstiloHibrido.estilizarAccionOperacion(btnEditar, "editar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(btnDesactivar, "desactivar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(btnRefrescar, "actualizar.svg");
        for (JButton boton : new JButton[]{btnActivar, btnSubir, btnBajar, btnOrden}) {
            EstiloHibrido.estilizarAccionOperacion(boton, "actualizar.svg");
            javax.swing.Icon icono = new IconoAccion(boton == btnActivar ? 0 : boton == btnSubir ? 1 : boton == btnBajar ? 2 : 3);
            boton.setIcon(icono);
            boton.setDisabledIcon(icono);
        }
        EstiloHibrido.alturaAcciones(btnNuevo, btnEditar, btnDesactivar, btnActivar, btnSubir, btnBajar, btnOrden, btnRefrescar);
        table.putClientProperty("FlatLaf.styleClass", "hibridoTabla");

        JPanel top = EstiloHibrido.filaAcciones();
        top.setOpaque(false);
        top.add(btnEditar);
        top.add(btnDesactivar);
        top.add(btnActivar);
        top.add(btnSubir);
        top.add(btnBajar);
        top.add(btnOrden);
        top.add(btnRefrescar);
        top.add(btnNuevo);

        // ID técnico oculto: se conserva en el modelo para editar y ordenar.
        javax.swing.table.TableColumn id = table.getColumnModel().getColumn(0);
        id.setMinWidth(0);
        id.setMaxWidth(0);
        id.setPreferredWidth(0);
        id.setResizable(false);
        table.getColumnModel().getColumn(1).setPreferredWidth(75);
        table.getColumnModel().getColumn(2).setPreferredWidth(350);
        table.getColumnModel().getColumn(3).setPreferredWidth(115);
        table.getColumnModel().getColumn(3).setCellRenderer(new veterinaria.vista.table.TableGradientCell(-1){
            {setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);}
            @Override protected void setValue(Object v){try{setText("$ "+new java.text.DecimalFormat("#,##0.00",java.text.DecimalFormatSymbols.getInstance(java.util.Locale.forLanguageTag("es-AR"))).format(new BigDecimal(String.valueOf(v))));}catch(RuntimeException ex){super.setValue(v);}}
        });
        table.getColumnModel().getColumn(4).setPreferredWidth(80);
        table.getColumnModel().getColumn(4).setCellRenderer(new EstadoActivoRenderer());
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(800, 430));
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        JPanel tableArea = new JPanel(new BorderLayout(0,4));
        tableArea.setOpaque(false);
        tableArea.add(EstiloHibrido.tablaRedondeada(scroll), BorderLayout.CENTER);
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.add(tableArea, BorderLayout.CENTER);
        content.add(top, BorderLayout.SOUTH);
        add(content, BorderLayout.CENTER);
        javax.swing.JLabel titulo = new javax.swing.JLabel("Tipos de cita de peluquería");
        EstiloHibrido.tituloPrincipal(titulo);
        JPanel cabecera = new JPanel(new BorderLayout(0,6));
        cabecera.add(titulo,BorderLayout.NORTH);
        javax.swing.JTextField buscar = new javax.swing.JTextField();
        buscar.putClientProperty("JTextField.placeholderText","Buscar tipo de cita");
        buscar.setPreferredSize(new java.awt.Dimension(240,34));
        veterinaria.util.PaginacionTablas paginas = new veterinaria.util.PaginacionTablas(table,buscar,10,new int[]{1,2,3},new int[]{1,2,3});
        paginas.activarBusquedaPorPrefijo();
        paginas.preservarRenderizadoresPersonalizados();
        EstiloHibrido.tablaClientes(table,-1);
        var ordenRenderer=new veterinaria.vista.table.TableGradientCell(-1);
        ordenRenderer.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        table.getColumnModel().getColumn(1).setCellRenderer(ordenRenderer);
        var altoDescripcion=EstiloHibrido.envolverColumnaAjustada(table,2,buscar);
        paginas.activarFilasMultilinea(altoDescripcion);
        buscar.setLayout(new BorderLayout());
        buscar.add(paginas.getBotonLimpiar(),BorderLayout.EAST);
        cabecera.add(buscar,BorderLayout.CENTER);
        content.add(cabecera,BorderLayout.NORTH);
        paginas.getControles().setOpaque(false);
        tableArea.add(paginas.getControles(),BorderLayout.SOUTH);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        table.setCellSelectionEnabled(false);
        table.setRowSelectionAllowed(true);
        table.setColumnSelectionAllowed(false);
        table.getSelectionModel().addListSelectionListener(e -> {if(!e.getValueIsAdjusting())actualizarAcciones();});

        btnNuevo.addActionListener(e -> onNuevo());
        btnEditar.addActionListener(e -> onEditar());
        btnDesactivar.addActionListener(e -> onSetActivo(false));
        btnActivar.addActionListener(e -> onSetActivo(true));
        btnSubir.addActionListener(e -> onSubir());
        btnBajar.addActionListener(e -> onBajar());
        btnOrden.addActionListener(e -> onOrdenManual());
        btnRefrescar.addActionListener(e -> cargarTabla());

        cargarTabla();
    }

    private void actualizarAcciones() {
        int vista=table.getSelectedRow();
        int fila=vista<0?-1:table.convertRowIndexToModel(vista);
        boolean seleccion=fila>=0 && fila<model.getRowCount();
        boolean activo=seleccion && Boolean.TRUE.equals(model.getValueAt(fila,4));
        btnEditar.setEnabled(seleccion);
        btnDesactivar.setEnabled(activo);
        btnActivar.setEnabled(seleccion&&!activo);
        btnSubir.setEnabled(seleccion&&fila>0);
        btnBajar.setEnabled(seleccion&&fila<model.getRowCount()-1);
        btnOrden.setEnabled(seleccion);
    }

    /** El estado es de solo lectura y no determina la selección de fila. */
    private static final class EstadoActivoRenderer extends JPanel implements javax.swing.table.TableCellRenderer {
        private final javax.swing.JCheckBox check=new javax.swing.JCheckBox();
        private boolean seleccion;
        private int offset, ancho;
        private java.awt.Color inicio, fin, fondo;
        EstadoActivoRenderer(){
            super(new BorderLayout());
            setOpaque(false);
            check.setOpaque(false);
            check.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
            check.setFocusable(false);
            add(check,BorderLayout.CENTER);
        }
        @Override public java.awt.Component getTableCellRendererComponent(JTable t,Object valor,boolean selected,boolean foco,int fila,int col){
            check.setSelected(Boolean.TRUE.equals(valor));
            check.setEnabled(t.isEnabled());
            seleccion=selected;
            offset=-t.getCellRect(fila,col,true).x;
            ancho=t.getWidth();
            inicio=veterinaria.vista.table.TableRowAppearance.inicio(t);
            fin=veterinaria.vista.table.TableRowAppearance.fin(t);
            fondo=veterinaria.vista.table.TableRowAppearance.fondo(t,fila);
            return this;
        }
        @Override protected void paintComponent(java.awt.Graphics g){
            veterinaria.vista.table.TableRowAppearance.pintar(g,getWidth(),getHeight(),seleccion,offset,ancho,inicio,fin,fondo);
            super.paintComponent(g);
        }
    }

    /** Pictogramas lineales de 16 px para las acciones de orden y activación. */
    private static final class IconoAccion implements javax.swing.Icon {
        private final int tipo;
        IconoAccion(int tipo){this.tipo=tipo;}
        public int getIconWidth(){return 16;}
        public int getIconHeight(){return 16;}
        @Override public void paintIcon(java.awt.Component c,java.awt.Graphics g,int x,int y){
            java.awt.Graphics2D p=(java.awt.Graphics2D)g.create();
            try{
                p.translate(x,y);
                p.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                p.setColor(c.isEnabled()?java.awt.Color.WHITE:new java.awt.Color(0xC2CBD1));
                p.setStroke(new java.awt.BasicStroke(1.4f,java.awt.BasicStroke.CAP_ROUND,java.awt.BasicStroke.JOIN_ROUND));
                if(tipo==0){
                    p.drawOval(2,2,12,12);
                    p.drawPolyline(new int[]{5,7,11},new int[]{8,10,6},3);
                }else if(tipo==1||tipo==2){
                    flecha(p,8,tipo==1);
                }else{
                    flecha(p,5,true);flecha(p,11,false);
                }
            }finally{p.dispose();}
        }
        private static void flecha(java.awt.Graphics2D p,int x,boolean arriba){
            p.drawLine(x,3,x,13);
            int y=arriba?3:13,dy=arriba?3:-3;
            p.drawLine(x,y,x-3,y+dy);p.drawLine(x,y,x+3,y+dy);
        }
    }

    public void cargarTabla() {
        model.setRowCount(0);
        List<TipoCitaPeluqueria> lista = service.listarTodos();
        for (TipoCitaPeluqueria t : lista) {
            model.addRow(new Object[]{
                t.getId(),
                t.getOrden(),
                t.getDescripcion(),
                formatPrecio(t.getPrecio()),
                t.isActivo()
            });
        }
        actualizarAcciones();
    }

    private void onNuevo() {
        String desc = JOptionPane.showInputDialog(this, "Descripción del tipo de cita:", "Nuevo", JOptionPane.QUESTION_MESSAGE);
        if (desc == null) return;
        desc = desc.trim();
        if (desc.isEmpty()) {
            JOptionPane.showMessageDialog(this, "La descripción no puede estar vacía.");
            return;
        }

        BigDecimal precio = pedirPrecio(null);
        if (precio == null) return;

        if (!confirmarCreacionTipoCita(desc, precio)) return;

        try {
            service.guardarNuevo(desc, precio);
            cargarTabla();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar. Detalle: " + ex.getMessage());
        }
    }

    private void onEditar() {
        int row = table.getSelectedRow();
        if(row>=0) row=table.convertRowIndexToModel(row);
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro para editar.");
            return;
        }

        Integer id = (Integer) model.getValueAt(row, 0);
        Integer ordenActual = (Integer) model.getValueAt(row, 1);
        String descActual = String.valueOf(model.getValueAt(row, 2));
        String precioActual = String.valueOf(model.getValueAt(row, 3));
        Boolean activo = (Boolean) model.getValueAt(row, 4);

        String desc = JOptionPane.showInputDialog(this, "Descripción:", descActual);
        if (desc == null) return;
        desc = desc.trim();
        if (desc.isEmpty()) {
            JOptionPane.showMessageDialog(this, "La descripción no puede estar vacía.");
            return;
        }

        BigDecimal precio = pedirPrecio(precioActual);
        if (precio == null) return;

        if (!confirmarEdicionTipoCita(descActual, desc, precioActual, formatPrecio(precio))) return;

        try {
            service.actualizar(id, desc, precio, activo != null ? activo : true);
            cargarTabla();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo actualizar. Detalle: " + ex.getMessage());
        }
    }

    private boolean confirmarCreacionTipoCita(String descripcion, BigDecimal precio) {
        String msg = "<html><body style='width:320px'>"
                + "<p>Se creará el siguiente tipo de cita:</p>"
                + "<b>Descripción:</b> " + escapeHtml(descripcion) + "<br>"
                + "<b>Precio:</b> " + escapeHtml(formatPrecio(precio))
                + "<br><br><b>¿Desea confirmar?</b></body></html>";

        int ok = JOptionPane.showConfirmDialog(this, msg,
                "Confirmar creación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        return ok == JOptionPane.YES_OPTION;
    }

    private boolean confirmarEdicionTipoCita(String descripcionOriginal, String descripcionNueva,
                                             String precioOriginal, String precioNuevo) {
        StringBuilder msg = new StringBuilder("<html><body style='width:360px'>");
        msg.append("<p>Se modificarán los siguientes datos:</p>");
        int cambios = 0;
        cambios += appendCambio(msg, "Descripción", descripcionOriginal, descripcionNueva);
        cambios += appendCambio(msg, "Precio", precioOriginal, precioNuevo);

        if (cambios == 0) {
            JOptionPane.showMessageDialog(this, "No se detectaron cambios para guardar.",
                    "Sin cambios", JOptionPane.INFORMATION_MESSAGE);
            return false;
        }

        msg.append("<br><b>¿Desea confirmar los cambios?</b></body></html>");
        int ok = JOptionPane.showConfirmDialog(this, msg.toString(),
                "Confirmar edición",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        return ok == JOptionPane.YES_OPTION;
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

    private void onSetActivo(boolean activo) {
        int row = table.getSelectedRow();
        if(row>=0) row=table.convertRowIndexToModel(row);
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro.");
            return;
        }
        Integer id = (Integer) model.getValueAt(row, 0);
        String desc = String.valueOf(model.getValueAt(row, 2));
        int ok = JOptionPane.showConfirmDialog(this,
                (activo ? "¿Activar" : "¿Desactivar") + " '" + desc + "'?",
                "Confirmación",
                JOptionPane.YES_NO_OPTION
        );
        if (ok != JOptionPane.YES_OPTION) return;

        try {
            service.setActivo(id, activo);
            cargarTabla();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo cambiar estado. Detalle: " + ex.getMessage());
        }
    }

    private BigDecimal pedirPrecio(String valorInicial) {
        String input = JOptionPane.showInputDialog(this, "Precio (ej: 3500 o 3500.00):", valorInicial == null ? "" : valorInicial);
        if (input == null) return null;
        input = input.trim().replace(",", ".");
        if (input.isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(input);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Precio inválido.");
            return null;
        }
    }

    private String formatPrecio(BigDecimal precio) {
        if (precio == null) return "0.00";
        // Dos decimales, sin depender de Locale
        return precio.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString();
    }


    private void onSubir() {
        int row = table.getSelectedRow();
        if(row>=0) row=table.convertRowIndexToModel(row);
        if (row <= 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro (que no sea el primero) para subir.");
            return;
        }
        Integer idActual = (Integer) model.getValueAt(row, 0);
        Integer idArriba = (Integer) model.getValueAt(row - 1, 0);
        try {
            if (service.swapOrden(idActual, idArriba)) {
                cargarTabla();
                seleccionarFilaModelo(row - 1);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo reordenar. Detalle: " + ex.getMessage());
        }
    }

    private void onBajar() {
        int row = table.getSelectedRow();
        if(row>=0) row=table.convertRowIndexToModel(row);
        if (row < 0 || row >= model.getRowCount() - 1) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro (que no sea el último) para bajar.");
            return;
        }
        Integer idActual = (Integer) model.getValueAt(row, 0);
        Integer idAbajo = (Integer) model.getValueAt(row + 1, 0);
        try {
            if (service.swapOrden(idActual, idAbajo)) {
                cargarTabla();
                seleccionarFilaModelo(row + 1);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo reordenar. Detalle: " + ex.getMessage());
        }
    }

    private void seleccionarFilaModelo(int fila){
        if(fila<0 || fila>=model.getRowCount())return;
        int vista=table.convertRowIndexToView(fila);
        if(vista>=0)table.setRowSelectionInterval(vista,vista);
        else table.clearSelection();
    }

    private void onOrdenManual() {
        int row = table.getSelectedRow();
        if(row>=0) row=table.convertRowIndexToModel(row);
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro para asignar orden.");
            return;
        }
        Integer id = (Integer) model.getValueAt(row, 0);
        Integer ordenActual = (Integer) model.getValueAt(row, 1);

        String input = JOptionPane.showInputDialog(this, "Orden (número entero):", ordenActual);
        if (input == null) return;
        input = input.trim();
        if (input.isEmpty()) return;

        int orden;
        try {
            orden = Integer.parseInt(input);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Orden inválido. Ingrese un número entero.");
            return;
        }
        if (orden < 0) {
            JOptionPane.showMessageDialog(this, "El orden no puede ser negativo.");
            return;
        }

        try {
            if (service.setOrden(id, orden)) {
                cargarTabla();
                // re-seleccionar por id
                for (int i = 0; i < model.getRowCount(); i++) {
                    Integer rid = (Integer) model.getValueAt(i, 0);
                    if (rid != null && rid.equals(id)) {
                        seleccionarFilaModelo(i);
                        break;
                    }
                }
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar el orden. Detalle: " + ex.getMessage());
        }
    }
}
