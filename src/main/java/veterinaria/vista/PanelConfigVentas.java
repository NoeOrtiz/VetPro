package veterinaria.vista;

import veterinaria.util.ui.EstiloHibrido;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.JOptionPane;

import veterinaria.controlador.ClienteControlador;
import veterinaria.controlador.MetodoPagoControlador;
import veterinaria.controlador.RubroControlador;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Rubro;
import veterinaria.servicio.ConfiguracionService;

/**
 * Configuraciones de Ventas (persistidas en tabla configuracion).
 */
public class PanelConfigVentas extends JPanel {

    private final ConfiguracionService configService = new ConfiguracionService();
    private final RubroControlador rubroControlador = new RubroControlador();
    private final ClienteControlador clienteControlador = new ClienteControlador();
    private final MetodoPagoControlador metodoPagoControlador = new MetodoPagoControlador();

    private final JSpinner spGananciaGlobal = new JSpinner(new SpinnerNumberModel(40, 0, 999, 1));
    private final JSpinner spDecimales = new JSpinner(new SpinnerNumberModel(2, 0, 4, 1));
    private final JComboBox<RedondeoItem> cbRedondeo = new JComboBox<>(new RedondeoItem[]{
        new RedondeoItem("HALF_UP", "Mitad hacia arriba"),
        new RedondeoItem("HALF_EVEN", "Mitad par"),
        new RedondeoItem("UP", "Siempre hacia arriba"),
        new RedondeoItem("DOWN", "Siempre hacia abajo")
    });

    private final JCheckBox chkStockNegativo = new JCheckBox("Permitir vender sin stock (stock negativo)");
    private final JCheckBox chkAbrirPdf = new JCheckBox("Abrir comprobante PDF al generar");
    private final JCheckBox chkImprimirAuto = new JCheckBox("Imprimir automáticamente el comprobante de venta");

    private final JComboBox<ClienteItem> cbClienteDefault = new JComboBox<>();
    private final JComboBox<MetodoPagoItem> cbMetodoPagoDefault = new JComboBox<>();

    private final RubroTableModel rubroModel = new RubroTableModel();
    private final JTable tblRubros = new JTable(rubroModel);

    private final JButton btnGuardar = new JButton("Guardar cambios");
    private final JButton btnEditarGanancia = new JButton("Editar ganancia");
    private final JButton btnRecargar = new JButton("Recargar");

    public PanelConfigVentas() {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JLabel title = new JLabel("Configuraciones de Ventas");
        EstiloHibrido.tituloPrincipal(title);
        EstiloHibrido.botonesPrimarios(btnGuardar);
        EstiloHibrido.iconosBoton("guardar_disquete.svg",btnGuardar);
        EstiloHibrido.estilizarAccionOperacion(btnEditarGanancia,"editar_usuario.svg");
        EstiloHibrido.alturaAcciones(btnEditarGanancia);
        btnEditarGanancia.setEnabled(false);
        EstiloHibrido.botonesSecundarios(btnRecargar);
        EstiloHibrido.iconosBoton("actualizar.svg", btnRecargar);
        EstiloHibrido.alturaAcciones(btnGuardar);
        EstiloHibrido.alturaAcciones(btnRecargar);
        tblRubros.putClientProperty("FlatLaf.styleClass", "hibridoTabla");
        JPanel header = new JPanel(new BorderLayout());
        header.add(title, BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        JPanel campos = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 0,fillx,wrap 4,gapx 10,gapy 5","[][grow,fill][][grow,fill]"));
        campos.add(new JLabel("% Ganancia global (por defecto)")); campos.add(spGananciaGlobal,"h 34!");
        campos.add(new JLabel("Decimales en montos")); campos.add(spDecimales,"h 34!");
        campos.add(new JLabel("Modo de redondeo")); campos.add(cbRedondeo,"h 34!");
        campos.add(new JLabel("Método de pago por defecto")); campos.add(cbMetodoPagoDefault,"h 34!");
        campos.add(new JLabel("Cliente por defecto")); campos.add(cbClienteDefault,"span 3,growx,h 34!");
        campos.add(chkStockNegativo,"span 4");
        campos.add(chkAbrirPdf,"span 2"); campos.add(chkImprimirAuto,"span 2");

        JLabel lbRubros = new JLabel("Ganancia por rubro (opcional, si está vacío usa el global)");
        EstiloHibrido.titulos(lbRubros);
        tblRubros.setRowHeight(30);
        tblRubros.setFillsViewportHeight(true);
        tblRubros.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        tblRubros.setToolTipText("Seleccioná un rubro y presioná Editar ganancia.");
        tblRubros.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tblRubros.setCellSelectionEnabled(false);
        tblRubros.setRowSelectionAllowed(true);
        tblRubros.setColumnSelectionAllowed(false);
        for(int c=0;c<tblRubros.getColumnCount();c++){
            var renderer=new veterinaria.vista.table.TableGradientCell(-1);
            renderer.setHorizontalAlignment(c==1?javax.swing.SwingConstants.LEFT:javax.swing.SwingConstants.CENTER);
            tblRubros.getColumnModel().getColumn(c).setCellRenderer(renderer);
        }
        tblRubros.getSelectionModel().addListSelectionListener(e->btnEditarGanancia.setEnabled(tblRubros.getSelectedRow()>=0));
        btnEditarGanancia.addActionListener(e->editarGanancia());
        tblRubros.getTableHeader().setReorderingAllowed(false);
        JScrollPane sp = new JScrollPane(tblRubros);
        sp.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setWheelScrollingEnabled(false);
        JPanel rubros = new JPanel(new BorderLayout(0,5));
        rubros.add(EstiloHibrido.tablaRedondeada(sp),BorderLayout.CENTER);
        javax.swing.JTextField buscar = new javax.swing.JTextField();
        buscar.putClientProperty("JTextField.placeholderText","Buscar rubro");
        buscar.setPreferredSize(new Dimension(230,34));
        veterinaria.util.PaginacionTablas paginas = new veterinaria.util.PaginacionTablas(tblRubros,buscar,10,1,2);
        paginas.activarBusquedaPorPrefijo();
        paginas.preservarRenderizadoresPersonalizados();
        paginas.activarTamanoAdaptable();
        buscar.setLayout(new BorderLayout());
        buscar.add(paginas.getBotonLimpiar(),BorderLayout.EAST);
        JPanel encabezadoRubros = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 0, fillx, wrap 2, gapx 10, gapy 5", "[grow,fill][]"));
        encabezadoRubros.setOpaque(false);
        encabezadoRubros.add(lbRubros,"span 2, wrap");
        encabezadoRubros.add(buscar,"growx, h 34!");
        encabezadoRubros.add(btnEditarGanancia,"h 34!, wrap");
        rubros.add(encabezadoRubros,BorderLayout.NORTH);
        paginas.getControles().setOpaque(false);
        rubros.add(paginas.getControles(),BorderLayout.SOUTH);
        // El modelo completo de rubros sigue siendo la fuente de guardado.
        rubroModel.addTableModelListener(e -> {
            if(e.getFirstRow()==0 && e.getLastRow()==Integer.MAX_VALUE)
                SwingUtilities.invokeLater(paginas::actualizar);
        });
        JPanel body = new JPanel(new BorderLayout(0,10));
        body.add(campos,BorderLayout.NORTH);
        body.add(rubros,BorderLayout.CENTER);
        add(body,BorderLayout.CENTER);

        JPanel south = EstiloHibrido.filaAcciones();
        south.setOpaque(false);
        south.add(btnRecargar);
        south.add(btnGuardar);
        add(south, BorderLayout.SOUTH);

        btnRecargar.addActionListener(e -> cargar());
        btnGuardar.addActionListener(e -> guardar());

        // carga inicial
        SwingUtilities.invokeLater(this::cargar);
    }

    private void editarGanancia() {
        int vista=tblRubros.getSelectedRow();
        if(vista<0)return;
        int fila=tblRubros.convertRowIndexToModel(vista);
        Rubro rubro=rubroModel.getData().get(fila);
        javax.swing.JTextField importe=new javax.swing.JTextField(rubro.getPorcentajeGanancia()==null?"":rubro.getPorcentajeGanancia().toPlainString().replace(".",","));
        importe.setColumns(12);
        JCheckBox activo=new JCheckBox("Rubro activo",rubro.isActivo());
        JPanel datos=new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 10, fillx, wrap 1, gapy 8", "[grow,fill]"));
        datos.add(new JLabel("Rubro: "+rubro.getNombre()));
        datos.add(new JLabel("Ganancia sobre costo (%)"));
        datos.add(importe,"h 34!");
        datos.add(new JLabel("Dejá vacío para utilizar la ganancia global."));
        datos.add(activo);
        datos.add(new JLabel("Los cambios se aplican al guardar la configuración."));
        while(JOptionPane.showConfirmDialog(this,datos,"Editar ganancia",JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
            try{
                String valor=importe.getText().trim();
                BigDecimal porcentaje=valor.isEmpty()?null:new BigDecimal(valor.replace(",","."));
                if(porcentaje!=null&&(porcentaje.signum()<0||porcentaje.compareTo(new BigDecimal("999"))>0
                        ||porcentaje.stripTrailingZeros().scale()>2))throw new NumberFormatException();
                rubro.setPorcentajeGanancia(porcentaje);
                rubro.setActivo(activo.isSelected());
                rubroModel.fireTableRowsUpdated(fila,fila);
                return;
            }catch(NumberFormatException ex){
                JOptionPane.showMessageDialog(this,"Ingresá un porcentaje entre 0 y 999, con hasta dos decimales.",
                        "Ganancia inválida",JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    public final void cargar() {
        try {
            // Controles simples
            spGananciaGlobal.setValue(configService.getInt(
                    ConfiguracionService.KEY_VENTAS_PORC_GANANCIA_GLOBAL,
                    ConfiguracionService.DEFAULT_VENTAS_PORC_GANANCIA_GLOBAL
            ));
            spDecimales.setValue(configService.getInt(
                    ConfiguracionService.KEY_VENTAS_DECIMALES,
                    ConfiguracionService.DEFAULT_VENTAS_DECIMALES
            ));
            String rm = configService.getString(
                    ConfiguracionService.KEY_VENTAS_REDONDEO,
                    ConfiguracionService.DEFAULT_VENTAS_REDONDEO
            );
                        // Seleccionar por código (la UI muestra texto en español)
            for (int i = 0; i < cbRedondeo.getItemCount(); i++) {
                RedondeoItem it = cbRedondeo.getItemAt(i);
                if (it != null && it.getCode() != null && it.getCode().equalsIgnoreCase(rm)) {
                    cbRedondeo.setSelectedIndex(i);
                    break;
                }
            }

            chkStockNegativo.setSelected(configService.getBoolean(
                    ConfiguracionService.KEY_VENTAS_PERMITIR_STOCK_NEGATIVO,
                    ConfiguracionService.DEFAULT_VENTAS_PERMITIR_STOCK_NEGATIVO != 0
            ));
            chkAbrirPdf.setSelected(configService.getBoolean(
                    ConfiguracionService.KEY_VENTAS_ABRIR_COMPROBANTE_PDF,
                    ConfiguracionService.DEFAULT_VENTAS_ABRIR_COMPROBANTE_PDF != 0
            ));
            chkImprimirAuto.setSelected(configService.getBoolean(
                    ConfiguracionService.KEY_VENTAS_IMPRIMIR_COMPROBANTE_AUTOMATICO,
                    ConfiguracionService.DEFAULT_VENTAS_IMPRIMIR_COMPROBANTE_AUTOMATICO != 0
            ));

            // Combos defaults
            cargarClientesCombo();
            cargarMetodosPagoCombo();

            // Tabla rubros
            List<Rubro> rubros = rubroControlador.listarTodos();
            rubroModel.setData(rubros);

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo cargar Config Ventas: " + ex.getMessage(),
                    "Config Ventas", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void cargarClientesCombo() {
        cbClienteDefault.removeAllItems();
        cbClienteDefault.addItem(new ClienteItem(0, "Consumidor Final"));

        List<Cliente> clientes = clienteControlador.buscarTodosLosClientes();
        for (Cliente c : clientes) {
            String nombre = (c.getPersona() != null)
                    ? (c.getPersona().getNombre() + " " + c.getPersona().getApellido())
                    : (c.getRazonSocial() != null ? c.getRazonSocial() : ("Cliente #" + c.getIdCliente()));
            cbClienteDefault.addItem(new ClienteItem(c.getIdCliente(), nombre));
        }

        int idDefault = configService.getInt(
                ConfiguracionService.KEY_VENTAS_CLIENTE_DEFAULT_ID,
                ConfiguracionService.DEFAULT_VENTAS_CLIENTE_DEFAULT_ID
        );
        seleccionarClienteCombo(idDefault);
    }

    private void seleccionarClienteCombo(int idDefault) {
        if (idDefault <= 0) return;
        for (int i = 0; i < cbClienteDefault.getItemCount(); i++) {
            ClienteItem it = cbClienteDefault.getItemAt(i);
            if (it != null && it.id == idDefault) {
                cbClienteDefault.setSelectedIndex(i);
                break;
            }
        }
    }

    private void cargarMetodosPagoCombo() {
        cbMetodoPagoDefault.removeAllItems();
        cbMetodoPagoDefault.addItem(new MetodoPagoItem(0, "Sin seleccionar"));

        List<MetodoPago> metodos = metodoPagoControlador.obtenerTodosLosMetodosPago();
        for (MetodoPago mp : metodos) {
            cbMetodoPagoDefault.addItem(new MetodoPagoItem(mp.getIdMetodoPago(), mp.getNombre()));
        }

        int idDefault = configService.getInt(
                ConfiguracionService.KEY_VENTAS_METODO_PAGO_DEFAULT_ID,
                ConfiguracionService.DEFAULT_VENTAS_METODO_PAGO_DEFAULT_ID
        );
        seleccionarMetodoPagoCombo(idDefault);
    }

    private void seleccionarMetodoPagoCombo(int idDefault) {
        if (idDefault <= 0) return;
        for (int i = 0; i < cbMetodoPagoDefault.getItemCount(); i++) {
            MetodoPagoItem it = cbMetodoPagoDefault.getItemAt(i);
            if (it != null && it.id == idDefault) {
                cbMetodoPagoDefault.setSelectedIndex(i);
                break;
            }
        }
    }

    private void guardar() {
        try {
            if (tblRubros.isEditing() && !tblRubros.getCellEditor().stopCellEditing()) {
                JOptionPane.showMessageDialog(this, "Terminá de editar el porcentaje antes de guardar.");
                return;
            }
            int ganGlobal = (Integer) spGananciaGlobal.getValue();
            int dec = (Integer) spDecimales.getValue();
                        RedondeoItem rmItem = (RedondeoItem) cbRedondeo.getSelectedItem();
            String rm = (rmItem != null ? rmItem.getCode() : ConfiguracionService.DEFAULT_VENTAS_REDONDEO);

            // Validaciones básicas
            if (ganGlobal < 0 || ganGlobal > 999) {
                JOptionPane.showMessageDialog(this, "El % global debe estar entre 0 y 999.");
                return;
            }
            try {
                RoundingMode.valueOf(rm);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "Modo de redondeo inválido.");
                return;
            }

            configService.setInt(ConfiguracionService.KEY_VENTAS_PORC_GANANCIA_GLOBAL, ganGlobal, "Porcentaje de ganancia global (fallback).");
            configService.setInt(ConfiguracionService.KEY_VENTAS_DECIMALES, dec, "Cantidad de decimales en montos de ventas.");
            configService.setString(ConfiguracionService.KEY_VENTAS_REDONDEO, rm, "Modo de redondeo.");

            configService.setBoolean(ConfiguracionService.KEY_VENTAS_PERMITIR_STOCK_NEGATIVO, chkStockNegativo.isSelected(), "Permitir stock negativo.");
            configService.setBoolean(ConfiguracionService.KEY_VENTAS_ABRIR_COMPROBANTE_PDF, chkAbrirPdf.isSelected(), "Abrir comprobante PDF (venta).");
            configService.setBoolean(ConfiguracionService.KEY_VENTAS_IMPRIMIR_COMPROBANTE_AUTOMATICO, chkImprimirAuto.isSelected(), "Imprimir comprobante de venta.");

            ClienteItem cli = (ClienteItem) cbClienteDefault.getSelectedItem();
            MetodoPagoItem mp = (MetodoPagoItem) cbMetodoPagoDefault.getSelectedItem();
            configService.setInt(ConfiguracionService.KEY_VENTAS_CLIENTE_DEFAULT_ID, cli == null ? 0 : cli.id, "Cliente por defecto (venta).");
            configService.setInt(ConfiguracionService.KEY_VENTAS_METODO_PAGO_DEFAULT_ID, mp == null ? 0 : mp.id, "Método de pago por defecto (venta).");

            // Rubros: guardar porcentaje (nullable) + activo
            List<Rubro> rubros = rubroModel.getData();
            for (Rubro r : rubros) {
                rubroControlador.actualizar(r);
            }

            ConfiguracionService.invalidateCache();
            JOptionPane.showMessageDialog(this, "Configuración de ventas guardada.");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar Config Ventas: " + ex.getMessage(),
                    "Config Ventas", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ---------------- Items ----------------

    private static class ClienteItem {
        final int id;
        final String label;
        ClienteItem(int id, String label) { this.id = id; this.label = label; }
        @Override public String toString() { return label; }
    }

    private static class MetodoPagoItem {
        final int id;
        final String label;
        MetodoPagoItem(int id, String label) { this.id = id; this.label = label; }
        @Override public String toString() { return label; }
    }

    // ---------------- Table model Rubro ----------------

    
    private static class RedondeoItem {
        private final String code;
        private final String label;

        RedondeoItem(String code, String label) {
            this.code = code;
            this.label = label;
        }

        String getCode() {
            return code;
        }

        @Override
        public String toString() {
            return label;
        }
    }

private static class RubroTableModel extends AbstractTableModel {
        private final String[] cols = {"ID", "Nombre", "% Ganancia (opcional)", "Activo"};
        private List<Rubro> data = java.util.Collections.emptyList();

        void setData(List<Rubro> rubros) {
            this.data = (rubros == null) ? java.util.Collections.emptyList() : rubros;
            fireTableDataChanged();
        }

        List<Rubro> getData() { return data; }

        @Override public int getRowCount() { return data.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int column) { return cols[column]; }
        @Override public boolean isCellEditable(int rowIndex, int columnIndex) {
            return false;
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            Rubro r = data.get(rowIndex);
            switch (columnIndex) {
                case 0: return r.getIdRubro();
                case 1: return r.getNombre();
                case 2: return r.getPorcentajeGanancia() == null ? "Ganancia global" : r.getPorcentajeGanancia().setScale(2,RoundingMode.HALF_UP).toPlainString().replace(".",",")+" %";
                case 3: return r.isActivo() ? "Activo" : "Inactivo";
                default: return "";
            }
        }

        @Override
        public void setValueAt(Object aValue, int rowIndex, int columnIndex) {
            Rubro r = data.get(rowIndex);
            if (columnIndex == 2) {
                String s = (aValue == null) ? "" : aValue.toString().trim();
                if (s.isEmpty()) {
                    r.setPorcentajeGanancia(null);
                } else {
                    try {
                        BigDecimal bd = new BigDecimal(s.replace(",", "."));
                        if (bd.signum() < 0 || bd.compareTo(new BigDecimal("999")) > 0) {
                            JOptionPane.showMessageDialog(null, "La ganancia debe estar entre 0 y 999 %.");
                            return;
                        }
                        r.setPorcentajeGanancia(bd);
                    } catch (Exception e) {
                        JOptionPane.showMessageDialog(null, "Porcentaje inválido. Ejemplo: 50 o 37,5.");
                        return;
                    }
                }
            } else if (columnIndex == 3) {
                boolean v = false;
                if (aValue instanceof Boolean) v = (Boolean) aValue;
                r.setActivo(v);
            }
            fireTableRowsUpdated(rowIndex, rowIndex);
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return String.class;
        }
    }
}
