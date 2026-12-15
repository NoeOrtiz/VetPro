package veterinaria.util.ui;

import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import veterinaria.util.PaginacionTablas;
import veterinaria.vista.table.TableGradientCell;

/** Selector de auditoría con los mismos componentes de búsqueda que Clientes y Mascotas. */
final class SelectorFiltroAuditoria {
    private SelectorFiltroAuditoria() {}

    static <T> JComponent campo(JComboBox<T> modelo, String titulo, Function<T,String> rotulo) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        JTextField valor = new JTextField();
        valor.setEditable(false);
        valor.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        JButton desplegar = new JButton();
        // Icono vectorial, independiente de los glifos disponibles en la fuente.
        desplegar.setIcon(new Icon() {
            @Override public int getIconWidth() { return com.formdev.flatlaf.util.UIScale.scale(16); }
            @Override public int getIconHeight() { return com.formdev.flatlaf.util.UIScale.scale(16); }
            @Override public void paintIcon(Component componente, Graphics grafico, int x, int y) {
                Graphics2D g = (Graphics2D) grafico.create();
                try {
                    g.translate(x, y);
                    g.scale(getIconWidth() / 16.0, getIconHeight() / 16.0);
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    Color color = UIManager.getColor("Label.foreground");
                    g.setColor(color != null ? color : componente.getForeground());
                    g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.drawLine(4, 6, 8, 10);
                    g.drawLine(8, 10, 12, 6);
                } finally { g.dispose(); }
            }
        });
        desplegar.putClientProperty("JButton.buttonType","toolBarButton");
        desplegar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        desplegar.setMargin(new Insets(0,4,0,4));
        desplegar.setPreferredSize(new Dimension(
                com.formdev.flatlaf.util.UIScale.scale(26),
                com.formdev.flatlaf.util.UIScale.scale(26)));
        desplegar.setToolTipText("Seleccionar " + titulo.toLowerCase(java.util.Locale.ROOT));
        desplegar.getAccessibleContext().setAccessibleName(desplegar.getToolTipText());
        valor.getAccessibleContext().setAccessibleName(titulo);
        JPanel extremo = new JPanel(new BorderLayout());
        extremo.setOpaque(false);
        extremo.add(desplegar,BorderLayout.CENTER);
        valor.putClientProperty("JTextField.trailingComponent",extremo);
        Runnable actualizar = () -> {
            int indice = modelo.getSelectedIndex();
            T seleccionado = indice < 0 ? null : modelo.getItemAt(indice);
            String texto = seleccionado == null ? "" : "Todas".equals(seleccionado) ? "Todas" : rotulo.apply(seleccionado);
            valor.setText(texto);
            valor.setToolTipText(texto + " — " + desplegar.getToolTipText());
        };
        modelo.addActionListener(e -> actualizar.run());
        actualizar.run();
        Runnable seleccionar = () -> abrir(panel, modelo, titulo, rotulo);
        desplegar.addActionListener(e -> seleccionar.run());
        valor.addMouseListener(new MouseAdapter(){
            @Override public void mouseClicked(MouseEvent e){
                if(SwingUtilities.isLeftMouseButton(e) && e.getClickCount()==1) seleccionar.run();
            }
        });
        String accion = "vetpro.seleccionarFiltro";
        valor.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,0),accion);
        valor.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN,InputEvent.ALT_DOWN_MASK),accion);
        valor.getActionMap().put(accion,new AbstractAction(){
            @Override public void actionPerformed(ActionEvent e){seleccionar.run();}
        });
        panel.add(valor, BorderLayout.CENTER);
        return panel;
    }

    private static <T> void abrir(Component origen, JComboBox<T> opciones, String titulo, Function<T,String> rotulo) {
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(origen), "Buscar " + titulo.toLowerCase(java.util.Locale.ROOT), Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel contenido = new JPanel(new BorderLayout(0,10));
        contenido.setBorder(BorderFactory.createEmptyBorder(12,14,12,14));
        dialogo.setContentPane(contenido);
        JTextField filtro = new JTextField();
        filtro.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT, "Buscar " + titulo.toLowerCase(java.util.Locale.ROOT));
        contenido.add(filtro,BorderLayout.NORTH);
        List<T> codigos = new ArrayList<>();
        DefaultTableModel filas = new DefaultTableModel(new String[]{titulo},0) {
            @Override public boolean isCellEditable(int f,int c) { return false; }
        };
        for (int i=0;i<opciones.getItemCount();i++) {
            T codigo=opciones.getItemAt(i);
            codigos.add(codigo);
            filas.addRow(new Object[]{"Todas".equals(codigo) ? "Todas" : rotulo.apply(codigo)});
        }
        JTable tabla = new JTable(filas);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowSelectionAllowed(true);
        tabla.setColumnSelectionAllowed(false);
        tabla.setRowHeight(32);
        tabla.setFillsViewportHeight(true);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.setDefaultRenderer(Object.class,new TableGradientCell(-1));
        EstiloHibrido.tablaClientes(tabla,-1);
        tabla.getColumnModel().getColumn(0).setCellRenderer(new TableGradientCell(-1));
        tabla.setPreferredScrollableViewportSize(new Dimension(480,330));
        JScrollPane scroll = new JScrollPane(tabla,JScrollPane.VERTICAL_SCROLLBAR_NEVER,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        contenido.add(EstiloHibrido.tablaRedondeada(scroll),BorderLayout.CENTER);
        PaginacionTablas paginas = new PaginacionTablas(tabla,filtro,10,new int[]{0},new int[]{0});
        paginas.activarBusquedaPorPrefijo();
        paginas.preservarRenderizadoresPersonalizados();
        filtro.setLayout(new BorderLayout());
        filtro.add(paginas.getBotonLimpiar(),BorderLayout.EAST);
        JButton cancelar = new JButton("Cancelar");
        JButton seleccionar = new JButton("Seleccionar");
        EstiloHibrido.botonesSecundarios(cancelar);
        EstiloHibrido.botonesPrimarios(seleccionar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg",cancelar);
        EstiloHibrido.alturaAcciones(cancelar,seleccionar);
        seleccionar.setEnabled(false);
        JPanel botones = EstiloHibrido.filaAcciones();
        botones.add(cancelar);
        botones.add(seleccionar);
        JPanel pie = new JPanel(new BorderLayout(8,0));
        pie.add(paginas.getControles(),BorderLayout.CENTER);
        pie.add(botones,BorderLayout.EAST);
        contenido.add(pie,BorderLayout.SOUTH);
        cancelar.addActionListener(e -> dialogo.dispose());
        seleccionar.addActionListener(e -> {
            int f=tabla.getSelectedRow();
            if(f<0) return;
            int indice=tabla.convertRowIndexToModel(f);
            if(indice<0 || indice>=codigos.size()) return;
            opciones.setSelectedItem(codigos.get(indice));
            dialogo.dispose();
        });
        tabla.getSelectionModel().addListSelectionListener(e -> seleccionar.setEnabled(tabla.getSelectedRow()>=0));
        tabla.addMouseListener(new MouseAdapter(){
            @Override public void mouseClicked(MouseEvent e){
                if(e.getClickCount()==2 && tabla.rowAtPoint(e.getPoint())>=0) seleccionar.doClick();
            }
        });
        dialogo.getRootPane().setDefaultButton(seleccionar);
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        paginas.actualizar();
        dialogo.pack();
        paginas.activarTamanoAdaptable();
        EstiloHibrido.centrarDialogo(dialogo);
        SwingUtilities.invokeLater(filtro::requestFocusInWindow);
        dialogo.setVisible(true);
    }
}
