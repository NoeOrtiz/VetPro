package veterinaria.vista;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import net.miginfocom.swing.MigLayout;
import veterinaria.servicio.CatalogoGastosService;
import veterinaria.servicio.CatalogoGastosService.Categoria;
import veterinaria.util.SesionUsuario;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;

public final class PanelConfigCategoriasGastos extends JPanel {
    private final DefaultTableModel modelo=new DefaultTableModel(new String[]{"Categoría","Estado"},0){
        @Override public boolean isCellEditable(int r,int c){return false;}
    };
    private final JTable tabla=new JTable(modelo);
    private final JTextField buscar=new JTextField(22);
    private final JComboBox<String> filtro=new JComboBox<>(new String[]{"Todas","Activas","Inactivas"});
    private final JButton nuevo=new JButton("Nueva categoría"), editar=new JButton("Editar"),
            estado=new JButton("Desactivar");
    private final PaginacionTablas paginas;
    private List<Categoria> categorias=List.of(), visibles=List.of();
    public PanelConfigCategoriasGastos(){
        setLayout(new BorderLayout(0,8));
        setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        JPanel cabecera=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 6","[grow,fill]"));
        JLabel titulo=new JLabel("Categorías de gastos");EstiloHibrido.tituloPrincipal(titulo);cabecera.add(titulo);
        cabecera.add(new JLabel("Administrá las categorías disponibles en Caja. Los gastos históricos no se modifican."));
        JPanel acciones=new JPanel(new MigLayout("insets 0,fillx,gapx 8","[][grow,fill][][][][][]"));
        buscar.putClientProperty("JTextField.placeholderText","Buscar categoría");
        acciones.add(new JLabel("Buscar:"));acciones.add(buscar,"h 34!");
        acciones.add(new JLabel("Estado:"));acciones.add(filtro,"h 34!");
        acciones.add(nuevo,"h 34!");acciones.add(editar,"h 34!");acciones.add(estado,"h 34!");
        cabecera.add(acciones);add(cabecera,BorderLayout.NORTH);
        EstiloHibrido.botonesPrimarios(nuevo);
        EstiloHibrido.estilizarAccionOperacion(editar,"editar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(estado,"desactivar_usuario.svg");
        EstiloHibrido.alturaAcciones(nuevo,editar,estado);
        EstiloHibrido.tablaClientes(tabla,1);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setFillsViewportHeight(true);tabla.getTableHeader().setReorderingAllowed(false);
        JScrollPane sp=new JScrollPane(tabla);
        sp.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setWheelScrollingEnabled(false);
        add(EstiloHibrido.tablaRedondeada(sp),BorderLayout.CENTER);
        paginas=new PaginacionTablas(tabla,buscar,10,0,1);
        paginas.activarBusquedaPorPrefijo();paginas.activarTamanoAdaptable();
        paginas.activarFilasMultilinea(EstiloHibrido.envolverColumnaAjustada(tabla,0,buscar));
        buscar.setLayout(new BorderLayout());buscar.add(paginas.getBotonLimpiar(),BorderLayout.EAST);
        add(paginas.getControles(),BorderLayout.SOUTH);
        filtro.addActionListener(e->filtrar());
        nuevo.addActionListener(e->formulario(null));
        editar.addActionListener(e->{var c=seleccion();if(c!=null)formulario(c);});
        estado.addActionListener(e->cambiarEstado());
        tabla.getSelectionModel().addListSelectionListener(e->acciones());
        acciones();
    }
    private boolean admin(){
        var s=SesionUsuario.getInstancia();return s.getUsuario()!=null&&s.getUsuario().isActivo()&&s.isAdministrador();
    }
    public void cargar(){
        try{categorias=CatalogoGastosService.listar();filtrar();}
        catch(RuntimeException ex){categorias=List.of();filtrar();error(ex);}
    }
    private void filtrar(){
        tabla.clearSelection();modelo.setRowCount(0);
        int f=filtro.getSelectedIndex();
        visibles=categorias.stream().filter(c->f==0||(f==1&&c.activa())||(f==2&&!c.activa())).toList();
        for(var c:visibles)modelo.addRow(new Object[]{c.nombre(),c.activa()?"Activa":"Inactiva"});
        paginas.actualizar();acciones();
    }
    private Categoria seleccion(){
        int i=tabla.getSelectedRow();
        if(i<0)return null;
        int m=tabla.convertRowIndexToModel(i);
        return m>=0&&m<visibles.size()?visibles.get(m):null;
    }
    private void acciones(){
        var c=seleccion();nuevo.setEnabled(admin());editar.setEnabled(admin()&&c!=null);
        estado.setEnabled(admin()&&c!=null);estado.setText(c!=null&&!c.activa()?"Activar":"Desactivar");
    }
    private void formulario(Categoria c){
        if(!admin())return;
        JTextField nombre=new JTextField(c==null?"":c.nombre(),28);
        JPanel p=new JPanel(new MigLayout("insets 8,fillx,wrap 1,gapy 6","[grow,fill]"));
        p.add(new JLabel("Nombre de la categoría: *"));p.add(nombre,"h 34!");
        p.add(new JLabel("Los cambios no alteran los gastos ya registrados."));
        SwingUtilities.invokeLater(nombre::requestFocusInWindow);
        if(JOptionPane.showConfirmDialog(this,p,c==null?"Nueva categoría":"Editar categoría",
                JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION)
            guardar(c,nombre.getText(),c==null||c.activa());
    }
    private void cambiarEstado(){
        var c=seleccion();if(!admin()||c==null)return;
        String accion=c.activa()?"Desactivar":"Activar";
        if(JOptionPane.showConfirmDialog(this,accion+" la categoría "+c.nombre()+"? Los registros anteriores se conservan.",
                "Confirmar estado",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION)
            guardar(c,c.nombre(),!c.activa());
    }
    private void guardar(Categoria anterior,String nombre,boolean activa){
        try{CatalogoGastosService.guardar(anterior,nombre,activa);cargar();}
        catch(RuntimeException ex){error(ex);}
    }
    private void error(RuntimeException ex){
        JOptionPane.showMessageDialog(this,ex.getMessage(),"Categorías de gastos",JOptionPane.WARNING_MESSAGE);
    }
}
