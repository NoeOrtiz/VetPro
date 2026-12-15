package veterinaria.vista;

import java.awt.*;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Objects;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.CompraProveedor;
import veterinaria.entidad.CompraProveedorEstado;
import veterinaria.persistencia.CompraProveedorDAO;
import veterinaria.util.MoneyUtil;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;

/** Consulta administrativa. No registra movimientos de inventario. */
final class PanelFacturasProveedor extends JPanel {
    private final DefaultTableModel modelo=new DefaultTableModel(
            new String[]{"Fecha","Proveedor","Factura","Total","Pagado","Pendiente","Estado"},0){
        @Override public boolean isCellEditable(int r,int c){return false;}
    };
    private final JTable tabla=new JTable(modelo);
    private final JTextField buscar=new JTextField(22);
    private final JComboBox<String> estados=new JComboBox<>(new String[]{"Todas","Pendiente de pago","Pagada parcialmente","Pagada","Anulada"});
    private final JButton ver=new JButton("Ver ficha");
    private final PaginacionTablas paginas;
    private List<CompraProveedor> datos=List.of(), visibles=List.of();
    PanelFacturasProveedor(Runnable nueva,boolean permiso){
        setLayout(new BorderLayout(0,8));
        setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        JPanel cabecera=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 6","[grow,fill]"));
        cabecera.setOpaque(false);
        JLabel titulo=new JLabel("Facturas registradas");EstiloHibrido.tituloPrincipal(titulo);cabecera.add(titulo);
        JPanel acciones=new JPanel(new MigLayout("insets 0,fillx","[][grow,fill][][][][]"));
        acciones.setOpaque(false);
        JButton alta=new JButton("Nueva factura"), actualizar=new JButton("Actualizar");
        EstiloHibrido.botonesPrimarios(alta);EstiloHibrido.estilizarAccionOperacion(ver,"ver_recibo.svg");
        EstiloHibrido.botonesSecundarios(actualizar);EstiloHibrido.alturaAcciones(alta,ver,actualizar);
        alta.setEnabled(permiso);alta.addActionListener(e->nueva.run());
        actualizar.addActionListener(e->cargar());
        acciones.add(new JLabel("Buscar:"));acciones.add(buscar,"h 34!");
        acciones.add(estados,"h 34!");acciones.add(ver);acciones.add(actualizar);acciones.add(alta);
        cabecera.add(acciones);add(cabecera,BorderLayout.NORTH);
        EstiloHibrido.tablaClientes(tabla,-1);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        tabla.setFillsViewportHeight(true);tabla.getTableHeader().setReorderingAllowed(false);
        int[] anchos={90,210,135,105,105,105,150};
        for(int i=0;i<anchos.length;i++)tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        JScrollPane sp=new JScrollPane(tabla,JScrollPane.VERTICAL_SCROLLBAR_NEVER,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setWheelScrollingEnabled(false);
        add(EstiloHibrido.tablaRedondeada(sp),BorderLayout.CENTER);
        paginas=new PaginacionTablas(tabla,buscar,15,0,1,2,6);
        paginas.activarTamanoAdaptable();paginas.preservarRenderizadoresPersonalizados();
        paginas.activarFilasMultilinea(EstiloHibrido.envolverColumnaAjustada(tabla,1,buscar));
        add(paginas.getControles(),BorderLayout.SOUTH);
        estados.addActionListener(e->filtrar());
        ver.addActionListener(e->detalle());
        tabla.getSelectionModel().addListSelectionListener(e->ver.setEnabled(seleccion()!=null));
        ver.setEnabled(false);
    }
    void cargar(){
        try{datos=new CompraProveedorDAO().listarFacturas();filtrar();}
        catch(RuntimeException ex){datos=List.of();filtrar();JOptionPane.showMessageDialog(this,
            "No se pudieron consultar las facturas: "+ex.getMessage(),"Facturas",JOptionPane.ERROR_MESSAGE);}
    }
    private static BigDecimal saldo(CompraProveedor f){return f.getSaldoPendiente()==null?BigDecimal.ZERO:f.getSaldoPendiente();}
    private static String estado(CompraProveedor f){
        if(f.getEstado()==CompraProveedorEstado.ANULADA)return "Anulada";
        if(saldo(f).signum()==0)return "Pagada";
        return saldo(f).compareTo(f.getTotalFactura())>=0?"Pendiente de pago":"Pagada parcialmente";
    }
    private void filtrar(){
        tabla.clearSelection();modelo.setRowCount(0);
        String filtro=Objects.toString(estados.getSelectedItem(),"Todas");
        visibles=datos.stream().filter(f->"Todas".equals(filtro)||filtro.equals(estado(f))).toList();
        var df=new SimpleDateFormat("dd/MM/yyyy");
        for(var f:visibles)modelo.addRow(new Object[]{
            f.getFecha()==null?"":df.format(f.getFecha()),f.getProveedor().getRazonSocial(),f.getNumeroFactura(),
            MoneyUtil.formatPesos(f.getTotalFactura()),
            f.getEstado()==CompraProveedorEstado.ANULADA?"—":MoneyUtil.formatPesos(f.getTotalFactura().subtract(saldo(f))),
            f.getEstado()==CompraProveedorEstado.ANULADA?"—":MoneyUtil.formatPesos(saldo(f)),estado(f)});
        paginas.actualizar();ver.setEnabled(false);
    }
    private CompraProveedor seleccion(){
        int fila=tabla.getSelectedRow();
        return fila<0?null:visibles.get(tabla.convertRowIndexToModel(fila));
    }
    private void detalle(){
        var f=seleccion();if(f==null)return;
        JPanel p=new JPanel(new MigLayout("insets 12,fillx,wrap 1,gapy 8","[grow,fill]"));
        JLabel titulo=new JLabel("Factura "+f.getNumeroFactura());EstiloHibrido.tituloPrincipal(titulo);p.add(titulo);
        p.add(new JLabel("Proveedor: "+f.getProveedor().getRazonSocial()));
        p.add(new JLabel("Estado: "+estado(f)));
        p.add(new JLabel("Total: "+MoneyUtil.formatPesos(f.getTotalFactura())));
        if(f.getEstado()!=CompraProveedorEstado.ANULADA)p.add(new JLabel("Saldo pendiente: "+MoneyUtil.formatPesos(saldo(f))));
        DefaultTableModel m=new DefaultTableModel(new String[]{"Recepción","Orden de compra","Remito"},0){
            @Override public boolean isCellEditable(int r,int c){return false;}
        };
        for(var r:f.getRecepciones())m.addRow(new Object[]{r.getIdCompraRecepcion(),r.getOrden().getNumeroOrden(),r.getNumeroRemito()});
        if(m.getRowCount()==0)p.add(new JLabel("Sin recepción vinculada (registro independiente o anterior)."));
        else{
            p.add(new JLabel("Recepciones vinculadas"));
            JTable t=new JTable(m);EstiloHibrido.tablaClientes(t,-1);
            JScrollPane sp=new JScrollPane(t,JScrollPane.VERTICAL_SCROLLBAR_NEVER,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            sp.setWheelScrollingEnabled(false);p.add(sp,"w 490!, h 160!");
            PaginacionTablas pag=new PaginacionTablas(t,new JTextField(),4,0,1,2);
            pag.activarTamanoAdaptable();p.add(pag.getControles());
        }
        JOptionPane.showMessageDialog(this,p,"Detalle de factura",JOptionPane.PLAIN_MESSAGE);
    }
}
