package veterinaria.vista;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.List;
import net.miginfocom.swing.MigLayout;
import veterinaria.controlador.ProfesionalExternoControlador;
import veterinaria.entidad.ProfesionalExterno;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.SesionUsuario;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.table.TableGradientCell;

public class PanelConfigProfesionalesExternos extends JPanel {
    private final ProfesionalExternoControlador controlador=new ProfesionalExternoControlador();
    private final DefaultTableModel modelo=new DefaultTableModel(new String[]{"Nombre y apellido","Matrícula","Especialidad","Teléfono","Estado"},0){
        @Override public boolean isCellEditable(int fila,int col){return false;}
    };
    private final JTable tabla=new JTable(modelo);
    private final JTextField buscar=new JTextField(22);
    private final JButton nuevo=new JButton("Nuevo profesional"),editar=new JButton("Editar"),estado=new JButton("Desactivar"),limpiar=new JButton("Limpiar");
    private final PaginacionTablas paginas;
    private List<ProfesionalExterno> registros=List.of();
    public PanelConfigProfesionalesExternos(){
        setLayout(new BorderLayout(0,8));setBorder(BorderFactory.createEmptyBorder(10,12,10,12));
        JPanel cabecera=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 6","[grow,fill]"));
        JLabel titulo=new JLabel("Gestión de profesionales externos");EstiloHibrido.tituloPrincipal(titulo);cabecera.add(titulo);
        cabecera.add(new JLabel("Profesionales sin acceso al sistema. Registrá únicamente los datos y la especialidad verificados por la clínica."));
        JPanel filtros=new JPanel(new MigLayout("insets 0,fillx,gapx 8","[][0:280:350,fill][][grow][]"));
        buscar.putClientProperty("JTextField.placeholderText","Nombre, matrícula o especialidad");filtros.add(new JLabel("Buscar:"));filtros.add(buscar,"h 34!");filtros.add(limpiar,"h 34!");filtros.add(nuevo,"skip 1,h 34!");
        cabecera.add(filtros);
        JPanel acciones=new JPanel(new MigLayout("insets 0,fillx,gapx 8","[grow][][]"));acciones.add(new JPanel(),"growx");acciones.add(editar,"w 110!,h 34!");acciones.add(estado,"w 130!,h 34!");cabecera.add(acciones);add(cabecera,BorderLayout.NORTH);
        EstiloHibrido.botonesPrimarios(nuevo);EstiloHibrido.botonesSecundarios(editar,estado);EstiloHibrido.botonesSutiles(limpiar);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg",nuevo);EstiloHibrido.iconosBoton("editar_usuario.svg",editar);EstiloHibrido.iconosBoton("limpiar_usuario.svg",limpiar);EstiloHibrido.alturaAcciones(nuevo,editar,estado,limpiar);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);EstiloHibrido.tablaClientes(tabla,-1);
        for(int i=0;i<tabla.getColumnCount();i++)tabla.getColumnModel().getColumn(i).setCellRenderer(new TableGradientCell(-1));
        JScrollPane sp=new JScrollPane(tabla);sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);sp.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        add(EstiloHibrido.tablaRedondeada(sp),BorderLayout.CENTER);
        paginas=new PaginacionTablas(tabla,buscar,10,0,1,2,3,4);paginas.preservarRenderizadoresPersonalizados();paginas.activarTamanoAdaptable();add(paginas.getControles(),BorderLayout.SOUTH);
        nuevo.addActionListener(e->editar(null));editar.addActionListener(e->{var p=seleccion();if(p!=null)editar(p);});
        estado.addActionListener(e->{var p=seleccion();if(p==null)return;boolean activar=!p.isActivo();
            if(JOptionPane.showConfirmDialog(this,"¿"+(activar?"Activar":"Desactivar")+" a "+p.getNombreCompleto()+"? Los registros históricos se conservarán.","Confirmar estado",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION)
                try{controlador.cambiarEstado(p.getIdProfesionalExterno(),activar);cargar();}catch(Exception ex){error(ex);}
        });
        limpiar.addActionListener(e->{paginas.limpiarBusqueda();actualizarAcciones();});
        tabla.getSelectionModel().addListSelectionListener(e->{if(!e.getValueIsAdjusting()){actualizarAcciones();tabla.repaint();}});
        actualizarAcciones();
    }
    private boolean admin(){return SesionUsuario.getInstancia().getUsuario()!=null&&SesionUsuario.getInstancia().isAdministrador();}
    public final void cargar(){
        try{
            tabla.clearSelection();modelo.setRowCount(0);registros=admin()?controlador.listar():List.of();
            for(var p:registros)modelo.addRow(new Object[]{p.getNombreCompleto(),p.getMatricula(),p.getEspecialidad(),p.getTelefono(),p.isActivo()?"Activo":"Inactivo"});
            paginas.actualizar();actualizarAcciones();SwingUtilities.invokeLater(buscar::requestFocusInWindow);
        }catch(Exception e){error(e);}
    }
    private ProfesionalExterno seleccion(){int i=tabla.getSelectedRow();if(i<0)return null;int m=tabla.convertRowIndexToModel(i);return m<registros.size()?registros.get(m):null;}
    private void actualizarAcciones(){var p=seleccion();nuevo.setEnabled(admin());editar.setEnabled(admin()&&p!=null);estado.setEnabled(admin()&&p!=null);estado.setText(p!=null&&!p.isActivo()?"Activar":"Desactivar");}
    private void error(Exception e){JOptionPane.showMessageDialog(this,e.getMessage(),"No se pudo completar la operación",JOptionPane.WARNING_MESSAGE);}
    private JTextField campo(JPanel panel,String etiqueta,String valor){
        JTextField t=new JTextField(java.util.Objects.toString(valor,""),20);
        JPanel c=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 3","[grow,fill]"));c.setOpaque(false);c.add(new JLabel(etiqueta));c.add(t,"h 34!");panel.add(c,"growx");return t;
    }
    private void editar(ProfesionalExterno p){
        JPanel contenido=new JPanel(new MigLayout("insets 14,fillx,wrap 2,gapy 8","[240,fill][240,fill]"));
        JTextField nombre=campo(contenido,"Nombre: *",p==null?null:p.getNombre()),apellido=campo(contenido,"Apellido: *",p==null?null:p.getApellido());
        JTextField dni=campo(contenido,"DNI:",p==null?null:p.getDni()),matricula=campo(contenido,"Matrícula: *",p==null?null:p.getMatricula());
        JComboBox<String> especialidad=new JComboBox<>(new String[]{"Anestesiología","Cirugía","Clínica veterinaria","Otra"});
        especialidad.setEditable(true);if(p!=null)especialidad.setSelectedItem(p.getEspecialidad());
        JPanel especial=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 3","[grow,fill]"));especial.add(new JLabel("Especialidad: *"));especial.add(especialidad,"h 34!");contenido.add(especial,"growx");
        JTextField telefono=campo(contenido,"Teléfono:",p==null?null:p.getTelefono()),correo=campo(contenido,"Correo electrónico:",p==null?null:p.getCorreoElectronico());
        JPanel acciones=new JPanel(new MigLayout("insets 0,fillx,gapx 8","[grow][130!][130!]"));
        JButton cancelar=new JButton("Cancelar"),guardar=new JButton("Guardar");EstiloHibrido.botonesSecundarios(cancelar);EstiloHibrido.botonesPrimarios(guardar);EstiloHibrido.iconosBoton("cancelar_usuario.svg",cancelar);EstiloHibrido.iconosBoton("guardar_disquete.svg",guardar);EstiloHibrido.alturaAcciones(cancelar,guardar);
        acciones.add(new JPanel(),"growx");acciones.add(cancelar,"h 34!");acciones.add(guardar,"h 34!");contenido.add(acciones,"span 2,growx");
        JDialog dialogo=new JDialog(SwingUtilities.getWindowAncestor(this),p==null?"Nuevo profesional externo":"Editar profesional externo",java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);dialogo.setContentPane(contenido);cancelar.addActionListener(e->dialogo.dispose());
        guardar.addActionListener(e->{
            ProfesionalExterno datos=new ProfesionalExterno();datos.setNombre(nombre.getText());datos.setApellido(apellido.getText());datos.setDni(dni.getText());datos.setMatricula(matricula.getText());
            datos.setEspecialidad(java.util.Objects.toString(especialidad.getEditor().getItem(),""));datos.setTelefono(telefono.getText());datos.setCorreoElectronico(correo.getText());
            try{controlador.guardar(p==null?null:p.getIdProfesionalExterno(),datos);dialogo.dispose();cargar();}catch(Exception ex){JOptionPane.showMessageDialog(dialogo,ex.getMessage(),"Verificar datos",JOptionPane.WARNING_MESSAGE);}
        });
        dialogo.pack();dialogo.setResizable(false);EstiloHibrido.centrarDialogo(dialogo);SwingUtilities.invokeLater(nombre::requestFocusInWindow);dialogo.setVisible(true);
    }
}
