package veterinaria.vista.componentes;

import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.*;
import javax.swing.text.*;
import veterinaria.entidad.HistoriaEvento;
import veterinaria.entidad.ProcedimientoTransicion;
import veterinaria.util.enums.EstadoProcedimiento;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.util.ui.PresentacionHistoriaClinica;
import veterinaria.vista.application.form.FichaDialog;

/** Consulta clínica: conserva la información completa, con un pie siempre visible. */
public final class FichaRegistroClinicoDialog extends JDialog {
    private static final DateTimeFormatter FECHA=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    public FichaRegistroClinicoDialog(Window owner,HistoriaEvento evento,String paciente,
            boolean procedimiento,List<ProcedimientoTransicion> pasos,String avisoEvolucion) {
        super(owner,"Ficha del registro clínico",ModalityType.APPLICATION_MODAL);
        JPanel raiz=new JPanel(new BorderLayout(0,14));
        raiz.setBorder(BorderFactory.createEmptyBorder(16,20,16,20));
        JPanel cabecera=new JPanel(new BorderLayout(0,5));cabecera.setOpaque(false);
        JLabel titulo=new JLabel(dato(paciente));EstiloHibrido.tituloPrincipal(titulo);
        cabecera.add(titulo,BorderLayout.NORTH);
        cabecera.add(secundario("Registro clínico N.º "+evento.getIdEvento()+"  ·  "+tipo(evento.getTipo())),BorderLayout.CENTER);
        raiz.add(cabecera,BorderLayout.NORTH);

        JPanel contenido=vertical();
        JPanel datos=tarjeta("DATOS DEL REGISTRO");
        JPanel fila=new JPanel(new GridLayout(1,2,22,0));fila.setOpaque(false);
        fila.add(campo("Fecha del registro",evento.getFecha()==null?null:evento.getFecha().format(FECHA)));
        fila.add(campo("Profesional",evento.getProfesional()));
        datos.add(fila,BorderLayout.CENTER);agregar(contenido,datos,0);
        JPanel resumen=tarjeta("INFORMACIÓN CLÍNICA");
        resumen.add(campo("Resumen",evento.getResumen()),BorderLayout.CENTER);agregar(contenido,resumen,1);
        JPanel observaciones=tarjeta("OBSERVACIONES");
        observaciones.add(observacionesFormateadas(evento.getObservaciones()),BorderLayout.CENTER);agregar(contenido,observaciones,2);
        completar(contenido,3);
        JComponent central=zona(contenido);
        if(procedimiento) {
            JTabbedPane solapas=new JTabbedPane();
            solapas.addTab("Registro clínico",central);
            solapas.addTab("Evolución",evolucion(pasos,avisoEvolucion));
            central=solapas;
        }
        central.setPreferredSize(new Dimension(790,485));central.setMinimumSize(new Dimension(0,0));
        raiz.add(central,BorderLayout.CENTER);
        JButton cerrar=new JButton("Cerrar");EstiloHibrido.botonesPrimarios(cerrar);EstiloHibrido.alturaAcciones(cerrar);
        cerrar.setPreferredSize(new Dimension(130,34));cerrar.addActionListener(e->dispose());
        JPanel pie=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));pie.setOpaque(false);pie.add(cerrar);
        raiz.add(pie,BorderLayout.SOUTH);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);setContentPane(raiz);
        getRootPane().setDefaultButton(cerrar);
        getRootPane().registerKeyboardAction(e->dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();Rectangle area=EstiloHibrido.areaUtilDialogo(this);
        setSize(Math.min(getWidth(),Math.max(1,area.width-32)),Math.min(getHeight(),Math.max(1,area.height-32)));
        setResizable(true);EstiloHibrido.centrarDialogo(this);
    }
    private static JComponent evolucion(List<ProcedimientoTransicion> pasos,String aviso){
        if(aviso!=null || pasos==null || pasos.isEmpty()){
            JPanel cuerpo=vertical();JPanel tarjeta=tarjeta("EVOLUCIÓN CLÍNICA");
            tarjeta.add(texto(aviso==null?"Todavía no hay cambios de estado registrados para este procedimiento.":aviso),BorderLayout.CENTER);
            agregar(cuerpo,tarjeta,0);completar(cuerpo,1);return zona(cuerpo);
        }
        DefaultListModel<ProcedimientoTransicion> modelo=new DefaultListModel<>();
        for(var paso:pasos)modelo.addElement(paso);
        JList<ProcedimientoTransicion> lista=new JList<>(modelo);lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setFixedCellHeight(66);
        lista.setCellRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> l,Object v,int i,boolean seleccionado,boolean foco){
                JLabel etiqueta=(JLabel)super.getListCellRendererComponent(l,"",i,seleccionado,foco);
                var t=(ProcedimientoTransicion)v;
                etiqueta.setText("<html><b>"+html(estado(t.getEstadoNuevo()))+"</b><br>"+html(t.getFechaHora()==null?"":t.getFechaHora().format(FECHA))+"</html>");
                if(seleccionado){
                    Color fondo=UIManager.getColor("App.status.ok.background");
                    Color frente=UIManager.getColor("App.status.ok.foreground");
                    if(fondo!=null)etiqueta.setBackground(fondo);
                    if(frente!=null)etiqueta.setForeground(frente);
                }
                etiqueta.setBorder(BorderFactory.createEmptyBorder(7,12,7,12));return etiqueta;
            }
        });
        JScrollPane izquierda=new JScrollPane(lista);izquierda.setPreferredSize(new Dimension(190,200));
        izquierda.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        JPanel panel=new JPanel(new BorderLayout(14,0));panel.setBorder(BorderFactory.createEmptyBorder(9,6,6,6));
        JPanel cronologia=new JPanel(new BorderLayout(0,8));cronologia.setOpaque(false);
        cronologia.add(secundario("Movimientos ("+pasos.size()+")"),BorderLayout.NORTH);
        cronologia.add(izquierda,BorderLayout.CENTER);panel.add(cronologia,BorderLayout.WEST);
        JPanel detalle=new JPanel(new BorderLayout());detalle.setOpaque(false);panel.add(detalle,BorderLayout.CENTER);
        lista.addListSelectionListener(e->{
            if(e.getValueIsAdjusting())return;
            detalle.removeAll();var t=lista.getSelectedValue();
            if(t!=null) {
                JPanel cuerpo=vertical();
                JPanel cambio=tarjeta("CAMBIO DE ESTADO");
                JPanel cambioDatos=new JPanel(new BorderLayout(0,10));cambioDatos.setOpaque(false);
                JLabel fecha=new JLabel(t.getFechaHora()==null?"Fecha no registrada":t.getFechaHora().format(FECHA));
                fecha.setFont(fecha.getFont().deriveFont(Font.BOLD,14f));fecha.setForeground(colorFecha());
                cambioDatos.add(fecha,BorderLayout.NORTH);
                JPanel estados=new JPanel(new GridLayout(1,2,18,0));estados.setOpaque(false);
                estados.add(campo("Estado anterior",estado(t.getEstadoAnterior())));
                estados.add(campo("Nuevo estado",estado(t.getEstadoNuevo())));
                cambioDatos.add(estados,BorderLayout.CENTER);cambio.add(cambioDatos,BorderLayout.CENTER);
                agregar(cuerpo,cambio,0);
                JPanel responsables=tarjeta("RESPONSABLES");JPanel campos=new JPanel(new GridLayout(1,2,18,0));campos.setOpaque(false);
                campos.add(campo("Veterinario que confirma",t.getProfesional()==null?"No corresponde":t.getProfesional()));
                campos.add(campo("Usuario del sistema",t.getUsuario()));responsables.add(campos,BorderLayout.CENTER);agregar(cuerpo,responsables,1);
                if(t.getDetalle()!=null&&!t.getDetalle().isBlank()){
                    var destino=EstadoProcedimiento.fromEtiqueta(t.getEstadoNuevo());
                    String titulo=destino==EstadoProcedimiento.DADO_DE_ALTA?"INDICACIONES MÉDICAS":destino==EstadoProcedimiento.CANCELADO?"MOTIVO DE CANCELACIÓN":destino==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA?"RESULTADO DE LA INTERVENCIÓN":"DETALLE";
                    JPanel nota=tarjeta(titulo);nota.add(texto(t.getDetalle()),BorderLayout.CENTER);agregar(cuerpo,nota,2);
                }
                completar(cuerpo,3);detalle.add(zona(cuerpo),BorderLayout.CENTER);
            }
            detalle.revalidate();detalle.repaint();
        });
        lista.setSelectedIndex(pasos.size()-1);return panel;
    }
    private static JPanel vertical(){JPanel p=new JPanel(new GridBagLayout());p.setOpaque(false);return p;}
    private static void agregar(JPanel p,JComponent c,int fila){
        GridBagConstraints g=new GridBagConstraints();g.gridx=0;g.gridy=fila;g.weightx=1;g.fill=GridBagConstraints.HORIZONTAL;
        g.anchor=GridBagConstraints.NORTHWEST;g.insets=new Insets(fila==0?0:12,0,0,0);p.add(c,g);
    }
    private static void completar(JPanel p,int fila){
        GridBagConstraints g=new GridBagConstraints();g.gridx=0;g.gridy=fila;g.weighty=1;g.fill=GridBagConstraints.BOTH;
        JPanel espacio=new JPanel();espacio.setOpaque(false);espacio.setPreferredSize(new Dimension(0,0));p.add(espacio,g);
    }
    private static JPanel tarjeta(String titulo){
        JPanel p=new JPanel(new BorderLayout(0,9));p.putClientProperty("FlatLaf.styleClass","tarjeta");
        p.setBorder(BorderFactory.createEmptyBorder(13,16,13,16));
        p.add(FichaDialog.tituloSeccion(titulo),BorderLayout.NORTH);return p;
    }
    private static JPanel campo(String etiqueta,String valor){
        JPanel p=new JPanel(new BorderLayout(0,5));p.setOpaque(false);
        p.add(secundario(etiqueta),BorderLayout.NORTH);p.add(texto(valor),BorderLayout.CENTER);return p;
    }
    private static JLabel secundario(String valor){
        JLabel l=new JLabel(valor);Color c=UIManager.getColor("App.muted.foreground");
        if(c==null)c=UIManager.getColor("Label.disabledForeground");if(c!=null)l.setForeground(c);return l;
    }
    // Wrapping text component sized to the viewport. No editable field styling or bold paragraphs.
    private static JTextArea texto(String valor){
        JTextArea t=new JTextArea(dato(valor)){
            @Override public Dimension getPreferredSize(){
                int ancho=getWidth();
                if(ancho<=0 && getParent()!=null)ancho=getParent().getWidth();
                if(ancho<=0)ancho=330;
                var ui=getUI();
                if(ui!=null){
                    javax.swing.text.View v=ui.getRootView(this);
                    v.setSize(Math.max(1,ancho-2),Integer.MAX_VALUE);
                    return new Dimension(0,Math.max(getFontMetrics(getFont()).getHeight(),(int)Math.ceil(v.getPreferredSpan(javax.swing.text.View.Y_AXIS))+3));
                }
                return super.getPreferredSize();
            }
            @Override public Dimension getMinimumSize(){return new Dimension(0,getFontMetrics(getFont()).getHeight());}
        };
        t.setFont(UIManager.getFont("Label.font").deriveFont(Math.max(13f,UIManager.getFont("Label.font").getSize2D())));t.setForeground(UIManager.getColor("Label.foreground"));
        t.setEditable(false);t.setFocusable(false);t.setOpaque(false);t.setBorder(null);t.setMargin(new Insets(0,0,0,0));
        t.setLineWrap(true);t.setWrapStyleWord(true);return t;
    }
    private static Color colorFecha(){
        Color c=UIManager.getColor("App.status.ok.foreground");
        return c!=null?c:UIManager.getColor("Label.foreground");
    }

    // Presentación del texto existente: no se modifica el registro ni se reconstruyen fechas.
    private static JTextPane observacionesFormateadas(String valor){
        JTextPane pane=new JTextPane(){
            @Override public Dimension getPreferredSize(){
                int ancho=getWidth();
                if(ancho<=0&&getParent()!=null)ancho=getParent().getWidth();
                if(ancho<=0)ancho=700;
                var ui=getUI();
                if(ui!=null){
                    View v=ui.getRootView(this);
                    v.setSize(Math.max(1,ancho-2),Integer.MAX_VALUE);
                    return new Dimension(0,Math.max(getFontMetrics(getFont()).getHeight(),(int)Math.ceil(v.getPreferredSpan(View.Y_AXIS))+5));
                }
                return super.getPreferredSize();
            }
            @Override public Dimension getMinimumSize(){return new Dimension(0,getFontMetrics(getFont()).getHeight());}
        };
        Font font=UIManager.getFont("Label.font");
        pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,Boolean.TRUE);
        pane.setFont(font.deriveFont(Math.max(13f,font.getSize2D())));
        pane.setForeground(UIManager.getColor("Label.foreground"));
        pane.setEditable(false);pane.setFocusable(false);pane.setOpaque(false);
        pane.setBorder(null);pane.setMargin(new Insets(0,0,0,0));
        StyledDocument doc=pane.getStyledDocument();
        SimpleAttributeSet normal=new SimpleAttributeSet();
        StyleConstants.setFontFamily(normal,font.getFamily());
        StyleConstants.setFontSize(normal,Math.max(13,font.getSize()));
        StyleConstants.setForeground(normal,pane.getForeground());
        SimpleAttributeSet fecha=new SimpleAttributeSet(normal);
        StyleConstants.setBold(fecha,true);StyleConstants.setForeground(fecha,colorFecha());
        StyleConstants.setFontSize(fecha,Math.max(14,font.getSize()));
        SimpleAttributeSet estado=new SimpleAttributeSet(normal);StyleConstants.setBold(estado,true);
        try{
            boolean primera=true;
            for(String linea:dato(valor).split("\\R",-1)){
                var movimiento=PresentacionHistoriaClinica.separarFechaMovimiento(linea);
                if(movimiento!=null){
                    insertarParrafo(doc,movimiento.fecha(),fecha,primera?0:12,3);
                    if(!movimiento.estado().isEmpty())insertarParrafo(doc,movimiento.estado(),estado,0,5);
                }else{
                    insertarParrafo(doc,linea,normal,0,linea.isBlank()?3:2);
                }
                primera=false;
            }
        }catch(BadLocationException ex){throw new IllegalStateException("No se pudo presentar el registro clínico.",ex);}
        pane.setCaretPosition(0);return pane;
    }
    private static void insertarParrafo(StyledDocument doc,String texto,AttributeSet estilo,float antes,float despues)throws BadLocationException{
        int inicio=doc.getLength();
        doc.insertString(inicio,texto+"\n",estilo);
        SimpleAttributeSet parrafo=new SimpleAttributeSet();
        StyleConstants.setSpaceAbove(parrafo,antes);StyleConstants.setSpaceBelow(parrafo,despues);
        StyleConstants.setLineSpacing(parrafo,0.12f);
        doc.setParagraphAttributes(inicio,texto.length()+1,parrafo,false);
    }
    private static JScrollPane zona(JPanel p){
        // Scrollable panel tracks width; only long clinical text may scroll vertically.
        JPanel contenido=new PanelAncho(p);
        JScrollPane s=new JScrollPane(contenido);s.setBorder(BorderFactory.createEmptyBorder());s.setOpaque(false);s.getViewport().setOpaque(false);
        s.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);s.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        s.getVerticalScrollBar().setUnitIncrement(16);
        s.getViewport().addChangeListener(new javax.swing.event.ChangeListener(){
            private int ancho=-1;
            public void stateChanged(javax.swing.event.ChangeEvent e){int nuevo=s.getViewport().getWidth();if(nuevo!=ancho){ancho=nuevo;contenido.revalidate();}}
        });return s;
    }
    private static final class PanelAncho extends JPanel implements Scrollable {
        PanelAncho(JPanel p){super(new BorderLayout());setOpaque(false);setBorder(BorderFactory.createEmptyBorder(7,6,7,6));add(p,BorderLayout.CENTER);}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 16;}
        public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(16,r.height-16);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }
    private static String estado(String v){var e=EstadoProcedimiento.fromEtiqueta(v);return e==null?dato(v):e.etiquetaBreve();}
    private static String tipo(String s){String t=dato(s);return t.substring(0,1).toUpperCase(java.util.Locale.ROOT)+t.substring(1).toLowerCase(java.util.Locale.ROOT);}
    private static String dato(String s){return s==null||s.isBlank()?"No registrado":PresentacionHistoriaClinica.normalizar(s);}
    private static String html(String s){return dato(s).replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");}
}
