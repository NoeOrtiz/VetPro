package veterinaria.vista;

import javax.swing.*;
import java.util.*;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.Usuario;
import veterinaria.persistencia.UsuarioDAO;
import veterinaria.servicio.EquipoQuirurgicoService;
import veterinaria.util.SesionUsuario;
import veterinaria.util.ui.EstiloHibrido;

public class PanelConfigEquipoQuirurgico extends JPanel {
    private final JPanel lista=new JPanel(new MigLayout("insets 0,fillx,wrap 2,gapy 8","[grow,fill][grow,fill]"));
    private final Map<Integer,JCheckBox> opciones=new LinkedHashMap<>();
    private final JButton guardar=new JButton("Guardar");
    public PanelConfigEquipoQuirurgico(){
        setLayout(new MigLayout("insets 18,fillx,wrap 1,gapy 10","[grow,fill]"));
        JLabel titulo=new JLabel("Equipo profesional de procedimientos");EstiloHibrido.tituloPrincipal(titulo);add(titulo);
        add(new JLabel("Habilitá únicamente a los veterinarios que la clínica haya autorizado para realizar anestesia."));
        add(new JLabel("La habilitación interna no sustituye la acreditación profesional correspondiente."));
        JScrollPane sp=new JScrollPane(lista);sp.setBorder(BorderFactory.createEmptyBorder());add(sp,"growx,h 180:260:340");
        EstiloHibrido.botonesPrimarios(guardar);EstiloHibrido.iconosBoton("guardar_disquete.svg",guardar);EstiloHibrido.alturaAcciones(guardar);
        add(guardar,"alignx right,w 150!,h 34!");guardar.addActionListener(e->guardar());
    }
    public final void cargar(){
        opciones.clear();lista.removeAll();Set<Integer> seleccion=EquipoQuirurgicoService.habilitados();
        boolean admin=SesionUsuario.getInstancia().isAdministrador();
        for(Usuario u:new UsuarioDAO().obtenerUsuariosVeterinarios()){
            String nombre=u.getPersona()==null?u.getNombreUsuario():u.getPersona().getNombre()+" "+u.getPersona().getApellido();
            JCheckBox check=new JCheckBox(nombre,seleccion.contains(u.getIdUsuario()));check.setEnabled(admin);check.setOpaque(false);
            opciones.put(u.getIdUsuario(),check);lista.add(check);
        }
        if(opciones.isEmpty())lista.add(new JLabel("No hay veterinarios activos registrados."),"span");
        guardar.setEnabled(admin);lista.revalidate();lista.repaint();
    }
    private void guardar(){
        try{
            Set<Integer> ids=new LinkedHashSet<>();opciones.forEach((id,check)->{if(check.isSelected())ids.add(id);});
            EquipoQuirurgicoService.guardar(ids);JOptionPane.showMessageDialog(this,"Configuración guardada.");
        }catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"No se pudo guardar",JOptionPane.WARNING_MESSAGE);}
    }
}
