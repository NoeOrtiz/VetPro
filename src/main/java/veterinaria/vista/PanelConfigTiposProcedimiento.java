package veterinaria.vista;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import net.miginfocom.swing.MigLayout;
import veterinaria.servicio.CatalogoProcedimientosService;
import veterinaria.servicio.CatalogoProcedimientosService.Tipo;
import veterinaria.util.SesionUsuario;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.util.PaginacionTablas;

public class PanelConfigTiposProcedimiento extends JPanel {
    private final DefaultTableModel modelo=new DefaultTableModel(new String[]{"Procedimiento","Duración (min)","Circuito","Anestesiólogo","Estado"},0){public boolean isCellEditable(int r,int c){return false;}};
    private final JTable tabla=new JTable(modelo);
    private final JTextField buscar=new JTextField(22);
    private final JButton nuevo=new JButton("Nuevo tipo"),editar=new JButton("Editar"),estado=new JButton("Desactivar");
    private final PaginacionTablas paginas;
    private List<Tipo> tipos=List.of();
    public PanelConfigTiposProcedimiento(){
        setLayout(new BorderLayout(0,8));setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        JPanel cabecera=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 6","[grow,fill]"));
        JLabel titulo=new JLabel("Tipos de procedimientos");EstiloHibrido.tituloPrincipal(titulo);cabecera.add(titulo);
        cabecera.add(new JLabel("Duraciones orientativas: confirmá los tiempos y servicios reales de la clínica."));
        JPanel acciones=new JPanel(new MigLayout("insets 0,fillx,gapx 8","[][0:270:330,fill][grow][][][]"));
        buscar.putClientProperty("JTextField.placeholderText","Buscar procedimiento");acciones.add(new JLabel("Buscar:"));acciones.add(buscar,"h 34!");
        acciones.add(nuevo,"skip 1,h 34!");acciones.add(editar,"h 34!");acciones.add(estado,"h 34!");cabecera.add(acciones);add(cabecera,BorderLayout.NORTH);
        EstiloHibrido.botonesPrimarios(nuevo);EstiloHibrido.estilizarAccionOperacion(editar,"editar_usuario.svg");EstiloHibrido.estilizarAccionOperacion(estado,"desactivar_usuario.svg");
        EstiloHibrido.alturaAcciones(nuevo,editar,estado);EstiloHibrido.tablaClientes(tabla,-1);tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane sp=new JScrollPane(tabla);sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);sp.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        add(EstiloHibrido.tablaRedondeada(sp),BorderLayout.CENTER);
        paginas=new PaginacionTablas(tabla,buscar,10,0,1,2,3,4);paginas.activarTamanoAdaptable();add(paginas.getControles(),BorderLayout.SOUTH);
        nuevo.addActionListener(e->formulario(null));editar.addActionListener(e->{var t=seleccion();if(t!=null)formulario(t);});
        estado.addActionListener(e->{var t=seleccion();if(t==null)return;if(JOptionPane.showConfirmDialog(this,(t.activo()?"¿Desactivar ":"¿Activar ")+t.nombre()+"? Los registros existentes se conservan.","Confirmar estado",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION)guardar(new Tipo(t.nombre(),t.minutos(),t.quirurgico(),t.anestesia(),!t.activo()),false);});
        tabla.getSelectionModel().addListSelectionListener(e->acciones());acciones();
    }
    private boolean admin(){var s=SesionUsuario.getInstancia();return s.getUsuario()!=null&&s.isAdministrador();}
    public void cargar(){tabla.clearSelection();modelo.setRowCount(0);tipos=CatalogoProcedimientosService.listar();for(var t:tipos)modelo.addRow(new Object[]{t.nombre(),t.minutos(),t.quirurgico()?"Quirúrgico":"Ambulatorio",t.anestesia()?"Requerido":"No requerido",t.activo()?"Activo":"Inactivo"});paginas.actualizar();acciones();}
    private Tipo seleccion(){int i=tabla.getSelectedRow();return i<0?null:tipos.get(tabla.convertRowIndexToModel(i));}
    private void acciones(){var t=seleccion();nuevo.setEnabled(admin());editar.setEnabled(admin()&&t!=null);estado.setEnabled(admin()&&t!=null);estado.setText(t!=null&&!t.activo()?"Activar":"Desactivar");}
    private void guardar(Tipo t,boolean nuevo){try{CatalogoProcedimientosService.guardar(t,nuevo);cargar();}catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"Verificar datos",JOptionPane.WARNING_MESSAGE);}}
    private void formulario(Tipo t){
        JTextField nombre=new JTextField(t==null?"":t.nombre(),25);nombre.setEditable(t==null);
        JSpinner minutos=new JSpinner(new SpinnerNumberModel(t==null?30:t.minutos(),5,480,5));
        JCheckBox cirugia=new JCheckBox("Circuito quirúrgico",t!=null&&t.quirurgico()),anestesia=new JCheckBox("Requiere anestesiólogo",t!=null&&t.anestesia());
        JPanel p=new JPanel(new MigLayout("insets 8,fillx,wrap 1,gapy 6","[grow,fill]"));p.add(new JLabel("Nombre: *"));p.add(nombre,"h 34!");p.add(new JLabel("Duración estimada en minutos: *"));p.add(minutos,"h 34!");p.add(cirugia);p.add(anestesia);p.add(new JLabel("Las cirugías incluyen etapa de recuperación."));
        if(JOptionPane.showConfirmDialog(this,p,t==null?"Nuevo procedimiento":"Editar tipo",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){try{minutos.commitEdit();guardar(new Tipo(nombre.getText(),(Integer)minutos.getValue(),cirugia.isSelected(),anestesia.isSelected(),t==null||t.activo()),t==null);}catch(java.text.ParseException ex){JOptionPane.showMessageDialog(this,"Ingrese minutos válidos.");}}
    }
}
