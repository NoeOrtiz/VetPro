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
    private final JComboBox<String> tratamiento=new JComboBox<>(new String[]{"Sin tratamiento","Dr.","Dra."});
    private final JButton guardar=new JButton("Guardar");
    public PanelConfigTratamientosProfesionales(){
        setLayout(new MigLayout("insets 18,fillx,wrap 1,gapy 8","[grow,fill]"));
        JLabel titulo=new JLabel("Tratamientos profesionales");EstiloHibrido.tituloPrincipal(titulo);add(titulo);
        add(new JLabel("Elegí el tratamiento informado por cada profesional. No se deduce a partir del nombre."));
        add(new JLabel("Profesional:"));add(profesionales,"w 420!,h 34!");
        add(new JLabel("Tratamiento:"));add(tratamiento,"w 180!,h 34!");
        EstiloHibrido.botonesPrimarios(guardar);EstiloHibrido.iconosBoton("guardar_disquete.svg",guardar);EstiloHibrido.alturaAcciones(guardar);add(guardar,"w 150!,h 34!");
        profesionales.addActionListener(e->actualizar());guardar.addActionListener(e->{
            var p=(Opcion)profesionales.getSelectedItem();if(p==null)return;
            try{TratamientoProfesionalService.guardar(p.externo(),p.id(),tratamiento.getSelectedIndex()==0?"":(String)tratamiento.getSelectedItem());JOptionPane.showMessageDialog(this,"Tratamiento guardado correctamente.");}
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
        tratamiento.setSelectedItem(t.isEmpty()?"Sin tratamiento":t);
    }
}
