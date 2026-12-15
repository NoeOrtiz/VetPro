package veterinaria.vista;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import veterinaria.persistencia.UsuarioDAO;
import veterinaria.controlador.ProfesionalExternoControlador;
import veterinaria.servicio.TratamientoProfesionalService;
import veterinaria.util.SesionUsuario;
import veterinaria.util.ui.EstiloHibrido;

public class PanelConfigTratamientosProfesionales extends JPanel {
    private record Opcion(boolean externo,Integer id,String nombre){public String toString(){return nombre+(externo?" (externo)":" (veterinario)");}}
    private final JComboBox<Opcion> profesionales=new JComboBox<>();
    private final JComboBox<String> tratamiento=new JComboBox<>(new String[]{"Sin título","Dr.","Dra."});
    private final JButton guardar=new JButton("Guardar cambios");
    private final JLabel vistaPrevia=new JLabel("Seleccioná un profesional");
    public PanelConfigTratamientosProfesionales(){
        setLayout(new java.awt.BorderLayout(0,12));
        setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        JPanel cuerpo=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 12","[grow,fill]"));
        cuerpo.setOpaque(false);
        JLabel titulo=new JLabel("Título profesional en documentos");
        EstiloHibrido.tituloPrincipal(titulo);
        cuerpo.add(titulo);
        cuerpo.add(new JLabel("Configurá cómo se presenta el nombre de cada profesional en los documentos del sistema."));
        JPanel datos=new JPanel(new MigLayout("insets 18,fillx,wrap 2,gapx 20,gapy 8","[grow,fill][pref,fill]"));
        datos.putClientProperty("FlatLaf.styleClass","tarjeta");
        JLabel seccion=new JLabel("Identificación profesional");
        seccion.setFont(seccion.getFont().deriveFont(java.awt.Font.BOLD,15f));
        datos.add(seccion,"span 2,wrap");
        datos.add(new JLabel("Profesional:"));
        datos.add(new JLabel("Título:"));
        datos.add(profesionales,"growx,wmin 0,h 34!");
        datos.add(tratamiento,"w 180!,h 34!,wrap");
        datos.add(new JLabel("Seleccioná el título informado por el profesional. No se deduce a partir del nombre."),"span 2,gaptop 6,wrap");
        cuerpo.add(datos,"growx");
        JPanel previa=new JPanel(new MigLayout("insets 18,fillx,wrap 1,gapy 10","[grow,fill]"));
        previa.putClientProperty("FlatLaf.styleClass","tarjeta");
        JLabel previaTitulo=new JLabel("Vista previa del nombre");
        previaTitulo.setFont(previaTitulo.getFont().deriveFont(java.awt.Font.BOLD,15f));
        previa.add(previaTitulo);
        vistaPrevia.setFont(vistaPrevia.getFont().deriveFont(java.awt.Font.BOLD,18f));
        previa.add(vistaPrevia,"growx");
        cuerpo.add(previa,"growx");
        add(cuerpo,java.awt.BorderLayout.NORTH);
        EstiloHibrido.botonesPrimarios(guardar);
        EstiloHibrido.iconosBoton("guardar_disquete.svg",guardar);
        EstiloHibrido.alturaAcciones(guardar);
        JPanel acciones=EstiloHibrido.filaAcciones();
        acciones.add(guardar);
        add(acciones,java.awt.BorderLayout.SOUTH);
        profesionales.addActionListener(e->actualizar());
        tratamiento.addActionListener(e->actualizarVistaPrevia());
        guardar.addActionListener(e->{
            var p=(Opcion)profesionales.getSelectedItem();if(p==null)return;
            try{TratamientoProfesionalService.guardar(p.externo(),p.id(),tratamiento.getSelectedIndex()==0?"":(String)tratamiento.getSelectedItem());JOptionPane.showMessageDialog(this,"Título profesional guardado correctamente.");}
            catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"No se pudo guardar",JOptionPane.WARNING_MESSAGE);}
        });
    }
    public void cargar(){
        profesionales.removeAllItems();
        var s=SesionUsuario.getInstancia();
        if(s.getUsuario()!=null&&s.isAdministrador()){
            for(var u:new UsuarioDAO().obtenerUsuariosVeterinarios())profesionales.addItem(new Opcion(false,u.getIdUsuario(),u.getPersona()==null?u.getNombreUsuario():u.getPersona().getNombre()+" "+u.getPersona().getApellido()));
            for(var p:new ProfesionalExternoControlador().listar())profesionales.addItem(new Opcion(true,p.getIdProfesionalExterno(),p.getNombreCompleto()));
        }
        actualizar();
    }
    private void actualizar(){
        var p=(Opcion)profesionales.getSelectedItem();guardar.setEnabled(p!=null);tratamiento.setEnabled(p!=null);
        String t=p==null?"":TratamientoProfesionalService.obtener(p.externo(),p.id());
        tratamiento.setSelectedItem(t.isEmpty()?"Sin título":t);
        actualizarVistaPrevia();
    }
    private void actualizarVistaPrevia(){
        var p=(Opcion)profesionales.getSelectedItem();
        if(p==null){vistaPrevia.setText("Seleccioná un profesional");return;}
        String prefijo=tratamiento.getSelectedIndex()<=0?"":tratamiento.getSelectedItem()+" ";
        vistaPrevia.setText(prefijo+p.nombre());
    }

}
