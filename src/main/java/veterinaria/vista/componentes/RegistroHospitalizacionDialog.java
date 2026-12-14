package veterinaria.vista.componentes;

import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.*;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.util.PaginacionTablas;
import veterinaria.vista.table.TableGradientCell;

/** Ficha de hospitalización por secciones, basada en el diseño de Samuel. */
public class RegistroHospitalizacionDialog extends JDialog {
    private static final DateTimeFormatter FECHA=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    public RegistroHospitalizacionDialog(Window owner,Hospitalizacion h){
        super(owner,"Registro de hospitalización",ModalityType.APPLICATION_MODAL);
        JPanel cuerpo=new JPanel(new BorderLayout(0,8)); cuerpo.setBorder(BorderFactory.createEmptyBorder(14,16,14,16));
        JPanel encabezado=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 5","[grow,fill]")); encabezado.setOpaque(false);
        JLabel titulo=new JLabel("Hospitalización #"+h.getIdHospitalizacion()+" — "+(h.getMascota()==null?"":h.getMascota().getNombre()));
        EstiloHibrido.tituloPrincipal(titulo);encabezado.add(titulo);
        encabezado.add(new JLabel(h.getModalidad()+"  |  "+h.estadoVisible()+"  |  "+("Pendiente".equalsIgnoreCase(h.getEstado())?"Ingreso previsto: ":"Ingreso: ")+ingreso(h))); cuerpo.add(encabezado,BorderLayout.NORTH);
        JTabbedPane tabs=new JTabbedPane();
        JPanel datos=new JPanel(new MigLayout("insets 12,fillx,wrap 1,gapy 10","[grow,fill]"));
        JPanel paciente=tarjeta("Paciente y atención","[grow,fill][grow,fill]");
        var m=h.getMascota();var c=h.getCliente();
        paciente.add(campo("Cliente",c==null||c.getPersona()==null?"":c.getPersona().getNombre()+" "+c.getPersona().getApellido()));
        paciente.add(campo("Veterinario previsto",nombre(h.getVeterinarioPrevisto())),"wrap");
        paciente.add(campo("Veterinario de ingreso",nombre(h.getVeterinarioIngreso())));
        paciente.add(campo("Veterinario del alta",nombre(h.getVeterinarioAlta())),"wrap");
        paciente.add(campo("Usuario que registró el ingreso",h.getUsuarioIngreso()==null?"Sin registrar":h.getUsuarioIngreso().getNombreUsuario()));
        paciente.add(campo("Usuario que registró el alta",h.getUsuarioAlta()==null?"Sin registrar":h.getUsuarioAlta().getNombreUsuario()),"wrap");
        paciente.add(campo("Especie",m==null?"":m.getEspecie()));paciente.add(campo("Raza",m==null?"":m.getRaza()),"wrap");
        paciente.add(campo("Sexo",m==null?"":m.getSexo()));paciente.add(campo("Castrado/a",m==null?"Sin registrar":Objects.toString(m.getCastrado(),"Sin registrar")),"wrap");
        paciente.add(campo("Ingreso",ingreso(h)));paciente.add(campo("Alta",h.getFechaAlta()==null?"—":h.getFechaAlta().format(FECHA)),"wrap");
        datos.add(paciente);
        JPanel motivo=tarjeta("Motivo","[grow,fill]");motivo.add(campo("Motivo de ingreso",h.getMotivo()));datos.add(motivo);
        tabs.addTab("Paciente y atención",datos);
        if ("Cancelado".equalsIgnoreCase(h.getEstado())) {
            JPanel cancelacion=new JPanel(new MigLayout("insets 12,fill,wrap 1,gapy 10","[grow,fill]","[][grow,fill]"));
            JPanel datosCancelacion=tarjeta("Datos de cancelación","[grow,fill][grow,fill]");
            datosCancelacion.add(campo("Fecha y hora",h.getFechaCancelacion()==null?"Sin registrar":h.getFechaCancelacion().format(FECHA)));
            datosCancelacion.add(campo("Usuario",h.getUsuarioCancelacion()==null?"Sin registrar":h.getUsuarioCancelacion().getNombreUsuario()),"wrap");
            cancelacion.add(datosCancelacion,"growx");
            cancelacion.add(texto("Motivo de cancelación",h.getMotivoCancelacion()==null?"Sin registrar (registro anterior)":h.getMotivoCancelacion()),"grow");
            tabs.addTab("Cancelación",cancelacion);
        }
        JPanel clinica=new JPanel(new MigLayout("insets 12,fill,wrap 1,gapy 10","[grow,fill]","[grow,fill][grow,fill]"));
        clinica.add(texto("Diagnóstico",h.getDiagnostico()),"grow");clinica.add(texto("Tratamiento e indicaciones",h.getTratamiento()),"grow");
        tabs.addTab("Evolución clínica",clinica);
        JPanel procedimientos=new JPanel(new BorderLayout(0,8));
        procedimientos.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        DefaultTableModel modelo=new DefaultTableModel(new String[]{"Fecha","Procedimiento","Motivo","Estado"},0){@Override public boolean isCellEditable(int r,int col){return false;}};
        JLabel info=new JLabel("Procedimientos asociados");
        try{
            var lista=new veterinaria.persistencia.ProcedimientoDAO().obtenerPorHospitalizacion(h.getIdHospitalizacion());
            if(lista!=null)for(var p:lista)modelo.addRow(new Object[]{p.getFechaIngreso()==null?"":p.getFechaIngreso().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" "+Objects.toString(p.getHora(),""),p.getProcedimiento(),p.getMotivo(),p.getEstado()});
            if(modelo.getRowCount()==0)info.setText("No hay procedimientos asociados.");
        }catch(RuntimeException ex){info.setText("No se pudieron consultar los procedimientos.");}
        JTable tabla=new JTable(modelo);EstiloHibrido.tablaClientes(tabla,-1);for(int i=0;i<4;i++)tabla.getColumnModel().getColumn(i).setCellRenderer(new TableGradientCell(-1));
        JScrollPane sp=new JScrollPane(tabla);sp.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);sp.setWheelScrollingEnabled(false);
        procedimientos.add(info,BorderLayout.NORTH);procedimientos.add(EstiloHibrido.tablaRedondeada(sp),BorderLayout.CENTER);
        var paginas=new PaginacionTablas(tabla,new JTextField(),30,0,1,2);paginas.preservarRenderizadoresPersonalizados();paginas.activarTamanoAdaptable();procedimientos.add(paginas.getControles(),BorderLayout.SOUTH);
        tabs.addTab("Procedimientos asociados",procedimientos);tabs.setMinimumSize(new Dimension(0,0));cuerpo.add(tabs,BorderLayout.CENTER);
        JPanel pie=EstiloHibrido.filaAcciones();JButton cerrar=new JButton("Cerrar");EstiloHibrido.botonesPrimarios(cerrar);EstiloHibrido.alturaAcciones(cerrar);cerrar.addActionListener(e->dispose());pie.add(cerrar);cuerpo.add(pie,BorderLayout.SOUTH);
        setContentPane(cuerpo);pack();Rectangle area=EstiloHibrido.areaUtilDialogo(this);setSize(Math.min(940,area.width-32),Math.min(650,area.height-40));EstiloHibrido.centrarDialogo(this);
    }
    private static JPanel tarjeta(String titulo,String cols){JPanel p=new JPanel(new MigLayout("insets 8,fillx,gapy 5",cols));p.putClientProperty("FlatLaf.styleClass","tarjeta");JLabel l=new JLabel(titulo);l.setFont(l.getFont().deriveFont(Font.BOLD));p.add(l,"span,wrap");return p;}
    private static JPanel campo(String titulo,Object valor){JPanel p=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 4","[grow,fill]"));p.setOpaque(false);p.add(new JLabel(titulo));p.add(new JLabel(Objects.toString(valor,"—")));return p;}
    private static JPanel texto(String titulo,String valor){JPanel p=new JPanel(new MigLayout("insets 12,fill,wrap 1,gapy 8","[grow,fill]","[][grow,fill]"));p.putClientProperty("FlatLaf.styleClass","tarjeta");JLabel l=new JLabel(titulo);l.setFont(l.getFont().deriveFont(Font.BOLD));p.add(l);JTextArea t=new JTextArea(Objects.toString(valor,"—"));t.setLineWrap(true);t.setWrapStyleWord(true);t.setEditable(false);t.setFocusable(false);t.setCaretPosition(0);p.add(new JScrollPane(t),"grow");return p;}
    private static String ingreso(Hospitalizacion h){return h.getFechaIngreso()==null?"—":h.getFechaIngreso().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" "+(h.getHora()==null?"":h.getHora().format(DateTimeFormatter.ofPattern("HH:mm")));}
    private static String nombre(Usuario u){return u==null?"Sin asignar":u.getPersona()==null?u.getNombreUsuario():u.getPersona().getNombre()+" "+u.getPersona().getApellido();}
    public static void mostrar(Window owner,Hospitalizacion h){if(h!=null)new RegistroHospitalizacionDialog(owner,h).setVisible(true);}
}
