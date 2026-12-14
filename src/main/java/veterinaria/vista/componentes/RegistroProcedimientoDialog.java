package veterinaria.vista.componentes;

import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import javax.swing.*;
import veterinaria.entidad.Procedimiento;
import veterinaria.entidad.ProcedimientoTransicion;
import veterinaria.util.enums.EstadoProcedimiento;
import veterinaria.util.ui.EstiloHibrido;

/** Ficha clínica de lectura, con resumen y evolución cronológica. */
public final class RegistroProcedimientoDialog extends JDialog {
    private static final DateTimeFormatter FECHA=DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA=DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter MOMENTO=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final Procedimiento procedimiento;
    private final List<ProcedimientoTransicion> pasos;

    public RegistroProcedimientoDialog(Window owner,Procedimiento p,List<ProcedimientoTransicion> pasos){
        super(owner,"Registro de procedimiento",ModalityType.APPLICATION_MODAL);
        this.procedimiento=Objects.requireNonNull(p);
        this.pasos=pasos==null?List.of():List.copyOf(pasos);
        JPanel raiz=new JPanel(new BorderLayout(0,10));
        raiz.setBorder(BorderFactory.createEmptyBorder(12,16,12,16));
        JPanel encabezado=new JPanel(new BorderLayout(8,0));encabezado.setOpaque(false);
        JPanel identidad=new JPanel(new BorderLayout(0,4));identidad.setOpaque(false);
        JLabel titulo=new JLabel("Procedimiento N.º "+p.getIdProcedimiento()+" — "+valor(p.getMascota()==null?null:p.getMascota().getNombre()));
        EstiloHibrido.tituloPrincipal(titulo);identidad.add(titulo,BorderLayout.NORTH);
        identidad.add(secundario(valor(p.getProcedimiento())+"  ·  "+modalidad(p)),BorderLayout.CENTER);
        encabezado.add(identidad,BorderLayout.CENTER);
        JPanel estado=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,2));estado.setOpaque(false);
        estado.add(insignia(p.getEstado()));encabezado.add(estado,BorderLayout.EAST);
        raiz.add(encabezado,BorderLayout.NORTH);

        JTabbedPane tabs=new JTabbedPane();
        tabs.addTab("Datos del procedimiento",construirDatos());
        tabs.addTab("Evolución",construirEvolucion());
        tabs.setPreferredSize(new Dimension(610,380));
        tabs.setMinimumSize(new Dimension(0,0));
        raiz.add(tabs,BorderLayout.CENTER);

        JButton cerrar=new JButton("Cerrar");
        EstiloHibrido.botonesPrimarios(cerrar);EstiloHibrido.alturaAcciones(cerrar);
        cerrar.setPreferredSize(new Dimension(130,34));cerrar.addActionListener(e->dispose());
        JPanel pie=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));pie.setOpaque(false);pie.add(cerrar);
        raiz.add(pie,BorderLayout.SOUTH);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);setContentPane(raiz);
        getRootPane().registerKeyboardAction(e->dispose(),KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();Rectangle area=EstiloHibrido.areaUtilDialogo(this);
        setSize(Math.min(getWidth(),Math.max(1,area.width-32)),Math.min(getHeight(),Math.max(1,area.height-32)));
        setResizable(true);EstiloHibrido.centrarDialogo(this);
    }

    private JComponent construirDatos(){
        var p=procedimiento;var m=p.getMascota();var c=p.getCliente();
        String cliente=c==null?null:c.getPersona()==null?c.getRazonSocial():c.getPersona().getNombre()+" "+c.getPersona().getApellido();
        String fecha=p.getFechaIngreso()==null?"—":p.getFechaIngreso().format(FECHA);
        String hora=p.getHora()==null?"—":p.getHora().format(HORA);
        JPanel cuerpo=listaVertical();
        JPanel paciente=seccion("Paciente y cliente");
        agregarPar(paciente,1,"Paciente",m==null?null:m.getNombre(),"Cliente",cliente);
        agregar(cuerpo,paciente,0,0);
        JPanel intervencion=seccion("Intervención");
        agregarPar(intervencion,1,"Fecha programada",fecha,"Hora programada",hora);
        agregarPar(intervencion,2,"Motivo",p.getMotivo(),"Atención",modalidad(p));
        if(p.getDuracionEstimadaMin()!=null)agregarCampo(intervencion,3,0,2,"Duración estimada",p.getDuracionEstimadaMin()+" min");
        agregar(cuerpo,intervencion,1,7);
        JPanel equipo=seccion("Equipo profesional");
        agregarPar(equipo,1,"Profesional previsto",p.getUsuarioAtiende(),"Anestesiólogo previsto",p.getAnestesiologo());
        agregarCampo(equipo,2,0,2,"Usuario de gestión",p.getUsuarioGestion());
        agregar(cuerpo,equipo,2,7);
        if(p.getObservaciones()!=null&&!p.getObservaciones().isBlank()){
            boolean cancelado=EstadoProcedimiento.fromEtiqueta(p.getEstado())==EstadoProcedimiento.CANCELADO;
            JPanel nota=seccion(cancelado?"Cancelación":"Observaciones");
            agregarCampo(nota,1,0,2,cancelado?"Motivo de cancelación":"Detalle",p.getObservaciones());
            agregar(cuerpo,nota,3,7);
        }
        completar(cuerpo,4);
        return zona(cuerpo);
    }

    private JComponent construirEvolucion(){
        if(pasos.isEmpty()){
            JPanel cuerpo=listaVertical();
            JPanel aviso=seccion("Sin movimientos registrados");
            agregarCampo(aviso,1,0,2,"Estado actual",estadoVisible(procedimiento.getEstado()));
            agregarCampo(aviso,2,0,2,"Evolución","Todavía no hay cambios de estado registrados para este procedimiento.");
            agregar(cuerpo,aviso,0,0);completar(cuerpo,1);
            return zona(cuerpo);
        }
        JPanel panel=new JPanel(new BorderLayout(8,0));panel.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
        // Lista cronológica y detalle seleccionado: no se mezclan distintas intervenciones.
        DefaultListModel<ProcedimientoTransicion> modelo=new DefaultListModel<>();
        for(var paso:pasos)modelo.addElement(paso);
        JList<ProcedimientoTransicion> lista=new JList<>(modelo);
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setFixedCellHeight(54);
        lista.setCellRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> l,Object v,int i,boolean seleccionado,boolean foco){
                var t=(ProcedimientoTransicion)v;
                JLabel label=(JLabel)super.getListCellRendererComponent(l,"",i,seleccionado,foco);
                String fecha=t.getFechaHora()==null?"—":t.getFechaHora().format(MOMENTO);
                label.setText("<html><b>"+html(estadoVisible(t.getEstadoNuevo()))+"</b><br>"+html(fecha)+"</html>");
                label.setBorder(BorderFactory.createEmptyBorder(5,9,5,9));
                return label;
            }
        });
        JScrollPane listaScroll=new JScrollPane(lista);
        listaScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        listaScroll.setPreferredSize(new Dimension(190,210));
        JPanel cronologia=new JPanel(new BorderLayout(0,5));cronologia.setOpaque(false);
        cronologia.add(secundario(pasos.size()+" "+(pasos.size()==1?"movimiento":"movimientos")),BorderLayout.NORTH);
        cronologia.add(listaScroll,BorderLayout.CENTER);panel.add(cronologia,BorderLayout.WEST);
        JPanel detalle=new JPanel(new BorderLayout());detalle.setOpaque(false);
        panel.add(detalle,BorderLayout.CENTER);
        lista.addListSelectionListener(e->{
            if(e.getValueIsAdjusting())return;
            detalle.removeAll();
            var t=lista.getSelectedValue();
            if(t!=null)detalle.add(zona(detallePaso(t)),BorderLayout.CENTER);
            detalle.revalidate();detalle.repaint();
        });
        lista.setSelectedIndex(pasos.size()-1);
        return panel;
    }

    private JPanel detallePaso(ProcedimientoTransicion t){
        JPanel cuerpo=listaVertical();
        JPanel evento=seccion("Cambio de estado");
        agregarCampo(evento,1,0,2,"Fecha y hora real",t.getFechaHora()==null?null:t.getFechaHora().format(MOMENTO));
        agregarPar(evento,2,"Estado anterior",estadoVisible(t.getEstadoAnterior()),"Nuevo estado",estadoVisible(t.getEstadoNuevo()));
        agregar(cuerpo,evento,0,0);
        JPanel responsable=seccion("Responsables");
        agregarCampo(responsable,1,0,2,"Veterinario que confirma",t.getProfesional()==null?"No corresponde":t.getProfesional());
        agregarCampo(responsable,2,0,2,"Usuario del sistema",t.getUsuario());
        agregar(cuerpo,responsable,1,7);
        if(t.getDetalle()!=null&&!t.getDetalle().isBlank()){
            EstadoProcedimiento estado=EstadoProcedimiento.fromEtiqueta(t.getEstadoNuevo());
            String titulo=estado==EstadoProcedimiento.CANCELADO?"Motivo de cancelación":
                estado==EstadoProcedimiento.DADO_DE_ALTA?"Indicaciones médicas":
                estado==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA?"Resultado de la intervención":"Observaciones";
            JPanel nota=seccion(titulo);
            agregarCampo(nota,1,0,2,"Detalle",t.getDetalle());agregar(cuerpo,nota,2,7);
        }
        completar(cuerpo,3);return cuerpo;
    }

    private static String modalidad(Procedimiento p){
        return p.getHospitalizacion()==null?"Ambulatorio":"Hospitalización N.º "+p.getHospitalizacion().getIdHospitalizacion();
    }
    private static JPanel listaVertical(){JPanel p=new JPanel(new GridBagLayout());p.setOpaque(false);p.setBorder(BorderFactory.createEmptyBorder(5,5,5,5));return p;}
    private static void agregar(JPanel p,JComponent comp,int fila,int margen){
        GridBagConstraints g=new GridBagConstraints();g.gridx=0;g.gridy=fila;g.weightx=1;
        g.fill=GridBagConstraints.HORIZONTAL;g.anchor=GridBagConstraints.NORTHWEST;g.insets=new Insets(margen,0,0,0);p.add(comp,g);
    }
    private static void completar(JPanel p,int fila){
        GridBagConstraints g=new GridBagConstraints();g.gridx=0;g.gridy=fila;g.weighty=1;g.fill=GridBagConstraints.BOTH;
        JPanel espacio=new JPanel();espacio.setOpaque(false);espacio.setPreferredSize(new Dimension(0,0));p.add(espacio,g);
    }
    private static JPanel seccion(String titulo){
        JPanel p=new JPanel(new GridBagLayout());p.putClientProperty("FlatLaf.styleClass","tarjeta");
        p.setBorder(BorderFactory.createEmptyBorder(8,11,8,11));
        JLabel l=new JLabel(titulo);l.setFont(l.getFont().deriveFont(Font.BOLD));
        GridBagConstraints g=new GridBagConstraints();g.gridx=0;g.gridy=0;g.gridwidth=2;g.weightx=1;
        g.fill=GridBagConstraints.HORIZONTAL;g.insets=new Insets(0,0,4,0);p.add(l,g);return p;
    }
    private static void agregarPar(JPanel p,int fila,String a,String va,String b,String vb){
        agregarCampo(p,fila,0,1,a,va);agregarCampo(p,fila,1,1,b,vb);
    }
    private static void agregarCampo(JPanel p,int fila,int col,int ancho,String etiqueta,String v){
        JPanel celda=new JPanel(new BorderLayout(0,2));celda.setOpaque(false);celda.setMinimumSize(new Dimension(0,0));
        celda.add(secundario(etiqueta),BorderLayout.NORTH);
        int anchoTexto=ancho==2?310:132;
        // Las etiquetas HTML no simulan campos de edición y respetan saltos de línea.
        JLabel texto=new JLabel("<html><div style='width:"+anchoTexto+"px'>"+html(v).replace("\r","").replace("\n","<br>")+"</div></html>");
        texto.setVerticalAlignment(SwingConstants.TOP);celda.add(texto,BorderLayout.CENTER);
        GridBagConstraints g=new GridBagConstraints();g.gridx=col;g.gridy=fila;g.gridwidth=ancho;g.weightx=ancho;
        g.anchor=GridBagConstraints.NORTHWEST;g.fill=GridBagConstraints.HORIZONTAL;g.insets=new Insets(3,0,3,col==0&&ancho==1?12:0);p.add(celda,g);
    }
    private static JScrollPane zona(JPanel p){
        JScrollPane s=new JScrollPane(p);s.setBorder(BorderFactory.createEmptyBorder());s.setOpaque(false);s.getViewport().setOpaque(false);
        s.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);s.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        s.getVerticalScrollBar().setUnitIncrement(16);return s;
    }
    private static JLabel secundario(String t){
        JLabel l=new JLabel(t);Color color=UIManager.getColor("Label.disabledForeground");if(color!=null)l.setForeground(color);
        l.setFont(l.getFont().deriveFont(Math.max(11f,l.getFont().getSize2D()-1)));return l;
    }
    private static JLabel insignia(String texto){
        JLabel l=new JLabel(estadoVisible(texto));l.setFont(l.getFont().deriveFont(Font.BOLD));
        var estado=EstadoProcedimiento.fromEtiqueta(texto);
        String tipo=estado==EstadoProcedimiento.DADO_DE_ALTA?"ok":estado==EstadoProcedimiento.CANCELADO?"error":
            estado==EstadoProcedimiento.PENDIENTE||estado==EstadoProcedimiento.EN_PREPARACION?"warning":"info";
        Color fg=UIManager.getColor("App.status."+tipo+".foreground");
        Color bg=UIManager.getColor("App.status."+tipo+".background");
        boolean oscuro=com.formdev.flatlaf.FlatLaf.isLafDark();
        if(fg==null)fg=new Color(oscuro?0x9AC6F5:0x185481);
        if(bg==null)bg=new Color(oscuro?0x254D71:0xDFEDFA);
        l.setForeground(fg);l.setBackground(bg);l.setOpaque(true);l.setBorder(BorderFactory.createEmptyBorder(5,10,5,10));return l;
    }
    private static String estadoVisible(String s){var e=EstadoProcedimiento.fromEtiqueta(s);return e==null?valor(s):e.etiquetaBreve();}
    private static String valor(String s){return s==null||s.isBlank()?"—":s;}
    private static String html(String s){return valor(s).replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");}
}
