package veterinaria.vista;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import net.miginfocom.swing.MigLayout;
import veterinaria.controlador.PeluqueriaControlador;
import veterinaria.entidad.*;
import veterinaria.persistencia.PeluqueriaHistorialDAO;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.application.form.FichaDialog;
import veterinaria.vista.table.TableGradientCell;
import veterinaria.vista.table.TableGradientCheckBoxRenderer;

/** Historial de consulta: las columnas ocultas se conservan en el modelo para los informes. */
public class FormHistorialTurnos extends JPanel {
    private static final DateTimeFormatter FECHA=DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA=DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter MOMENTO=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String HISTORICOS="Finalizados";
    private final PeluqueriaControlador operarTurno=new PeluqueriaControlador();
    private final PeluqueriaHistorialDAO turnoHistorialDAO=new PeluqueriaHistorialDAO();
    private final JTextField buscarTexto=new JTextField();
    private final JButton limpiar=new JButton("Limpiar"),verFicha=new JButton("Ver ficha");
    private final JCheckBox filtrarFecha=new JCheckBox("Por fecha");
    private final Map<Integer,Peluqueria> registros=new HashMap<>();
    private Map<Integer,PeluqueriaHistorial> eventos=Map.of();
    private PaginacionTablas paginas;
    private String filtrosAplicados="";
    private boolean cargando;

    public FormHistorialTurnos(){
        initComponents();
        construirVista();
        cargarHistorial();
    }

    private void construirVista(){
        removeAll();setLayout(new BorderLayout(0,8));setBorder(BorderFactory.createEmptyBorder(10,16,12,16));
        jLabel1.setText("Historial de turnos de peluquería");EstiloHibrido.tituloPrincipal(jLabel1);
        JPanel superior=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 6","[grow,fill]"));
        superior.setOpaque(false);superior.add(jLabel1);
        JPanel filtros=new JPanel(new MigLayout("insets 0,fillx,gapx 8","[][0:320:420,grow,fill][][145:165,fill][][]"));
        filtros.setOpaque(false);
        buscarTexto.putClientProperty("JTextField.placeholderText","Paciente, cliente, servicio o responsable");
        filtros.add(new JLabel("Buscar turno:"));filtros.add(buscarTexto,"h 34!");
        filtros.add(new JLabel("Estado:"));filtros.add(jcbEstado,"h 34!");
        filtros.add(limpiar,"h 34!");filtros.add(btnBuscar,"h 34!");
        superior.add(filtros);
        jcbEstado.setModel(new DefaultComboBoxModel<>(new Object[]{HISTORICOS,"Todos",EstadoPeluqueriaEnum.COMPLETADO,EstadoPeluqueriaEnum.CANCELADO,EstadoPeluqueriaEnum.ELIMINADO,EstadoPeluqueriaEnum.PENDIENTE,EstadoPeluqueriaEnum.CONFIRMADO}));
        JPanel fechas=new JPanel(new MigLayout("insets 0,fillx,gapx 8,hidemode 3","[][][175!][][175!][grow]"));
        fechas.setOpaque(false);fechas.add(filtrarFecha);fechas.add(lbDesde);fechas.add(jdcFechaDesde,"w 175!,h 34!");fechas.add(lbHasta);fechas.add(jdcFechaHasta,"w 175!,h 34!");
        jdcFechaDesde.setDateFormatString("dd/MM/yyyy");jdcFechaHasta.setDateFormatString("dd/MM/yyyy");
        veterinaria.util.ui.DateChooserThemeSupport.calendarioVet(jdcFechaDesde);veterinaria.util.ui.DateChooserThemeSupport.calendarioVet(jdcFechaHasta);
        Runnable visibilidad=()->{boolean visible=filtrarFecha.isSelected();for(JComponent c:new JComponent[]{lbDesde,jdcFechaDesde,lbHasta,jdcFechaHasta})c.setVisible(visible);fechas.revalidate();fechas.repaint();};
        filtrarFecha.addActionListener(e->visibilidad.run());visibilidad.run();superior.add(fechas);
        JPanel acciones=new JPanel(new MigLayout("insets 0,fillx,gapx 8","[grow][][]"));
        acciones.setOpaque(false);acciones.add(lbTurnosRegistrados,"growx");acciones.add(verFicha,"h 34!");acciones.add(btnImprimir,"h 34!");
        superior.add(acciones);add(superior,BorderLayout.NORTH);

        btnImprimir.setText("Imprimir listado");
        EstiloHibrido.botonesPrimarios(btnBuscar);EstiloHibrido.iconosBoton("buscar_primario.svg",btnBuscar);
        EstiloHibrido.botonesSutiles(limpiar);EstiloHibrido.iconosBoton("limpiar_usuario.svg",limpiar);
        EstiloHibrido.estilizarAccionOperacion(verFicha,"ver_recibo.svg");
        EstiloHibrido.estilizarAccionOperacion(btnImprimir,"imprimir_recibo.svg");
        EstiloHibrido.alturaAcciones(btnBuscar,limpiar,verFicha,btnImprimir);
        EstiloHibrido.titulos(lbTurnosRegistrados);
        // Se mantiene el modelo original de 11 columnas: el PDF compacto y el detallado
        // consumen sus índices históricos, incluso las columnas que no se muestran.
        DefaultTableModel modelo=(DefaultTableModel)tableTurnos.getModel();
        if(tableTurnos instanceof veterinaria.vista.table.AutoTable auto){
            auto.setAjustarAnchoAutomaticamente(false);auto.setAjustarAlturaAutomaticamente(false);auto.setIgnorarActualizacionesCheckbox(true);
        }
        tableTurnos.setMinimumSize(new Dimension(0,0));tableTurnos.setPreferredSize(new Dimension(0,0));
        tableTurnos.setRowHeight(34);tableTurnos.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        tableTurnos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);tableTurnos.setColumnSelectionAllowed(false);
        for(int i=tableTurnos.getColumnCount()-1;i>=0;i--){
            int idx=tableTurnos.getColumnModel().getColumn(i).getModelIndex();
            if(idx==4||idx==6||idx==9||idx==10)tableTurnos.removeColumn(tableTurnos.getColumnModel().getColumn(i));
        }
        String[] nombres={"Seleccionar","N.º","Fecha del turno","Paciente","Servicio","Precio","Estado"};
        int anchoSeleccion=Math.max(105,tableTurnos.getTableHeader().getFontMetrics(tableTurnos.getTableHeader().getFont()).stringWidth("Seleccionar")+24);
        int[] anchos={anchoSeleccion,48,155,180,220,115,115};
        int[] minimos={anchoSeleccion,42,140,105,120,96,105};
        EstiloHibrido.tablaClientes(tableTurnos,-1);
        for(int i=0;i<tableTurnos.getColumnCount();i++){
            TableColumn col=tableTurnos.getColumnModel().getColumn(i);col.setHeaderValue(nombres[i]);col.setMinWidth(minimos[i]);col.setPreferredWidth(anchos[i]);
            if(i==0)col.setMaxWidth(anchoSeleccion);else if(i==1)col.setMaxWidth(anchos[i]+8);
            col.setCellRenderer(i==0?new TableGradientCheckBoxRenderer():i==6?new EstadoRenderer():new TableGradientCell(0){
                @Override public Component getTableCellRendererComponent(JTable t,Object v,boolean s,boolean f,int r,int c){
                    super.getTableCellRendererComponent(t,v,s,f,r,c);setBorder(BorderFactory.createEmptyBorder(0,8,0,8));setToolTipText(v==null?null:v.toString());
                    int idx=t.convertColumnIndexToModel(c);setHorizontalAlignment(idx==7?RIGHT:idx==1||idx==2?CENTER:LEFT);return this;
                }
            });
        }
        scroll.setMinimumSize(new Dimension(0,0));scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);scroll.setWheelScrollingEnabled(false);
        add(EstiloHibrido.tablaRedondeada(scroll),BorderLayout.CENTER);
        paginas=new PaginacionTablas(tableTurnos,new JTextField(),15,1,2,3,4,5,6,7,8,9,10);
        paginas.preservarRenderizadoresPersonalizados();paginas.activarTamanoAdaptable();add(paginas.getControles(),BorderLayout.SOUTH);
        tableTurnos.addMouseListener(new MouseAdapter(){
            @Override public void mousePressed(MouseEvent e){
                if(!SwingUtilities.isLeftMouseButton(e)||e.getClickCount()>1)return;
                int vista=tableTurnos.rowAtPoint(e.getPoint());if(vista<0)return;
                if(tableTurnos.isEditing())tableTurnos.getCellEditor().cancelCellEditing();
                marcarFila(tableTurnos.convertRowIndexToModel(vista));
            }
            @Override public void mouseClicked(MouseEvent e){if(SwingUtilities.isLeftMouseButton(e)&&e.getClickCount()==2&&filaSeleccionada()>=0)abrirFicha();}
        });
        // La casilla es una selección, no un campo editable.
        modelo.addTableModelListener(e->{if(!cargando&&e.getColumn()==0){tableTurnos.repaint();actualizarAcciones();}});
        tableTurnos.getSelectionModel().addListSelectionListener(e->{if(!e.getValueIsAdjusting())SwingUtilities.invokeLater(this::actualizarAcciones);});
        btnBuscar.addActionListener(e->cargarHistorial());buscarTexto.addActionListener(e->cargarHistorial());
        jcbEstado.addActionListener(e->{if(!cargando)cargarHistorial();});
        limpiar.addActionListener(e->{cargando=true;try{buscarTexto.setText("");jcbEstado.setSelectedIndex(0);filtrarFecha.setSelected(false);jdcFechaDesde.setDate(null);jdcFechaHasta.setDate(null);visibilidad.run();}finally{cargando=false;}cargarHistorial();buscarTexto.requestFocusInWindow();});
        verFicha.addActionListener(e->abrirFicha());btnImprimir.addActionListener(e->imprimirListadoActual());
        actualizarAcciones();SwingUtilities.invokeLater(buscarTexto::requestFocusInWindow);
    }

    private static LocalDate fecha(com.toedter.calendar.JDateChooser c){
        return c.getDate()==null?null:c.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }
    private static String normal(String s){return java.text.Normalizer.normalize(Objects.toString(s,""),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);}
    private static String cliente(Peluqueria p){
        var m=p.getMascota();if(m==null||m.getCliente()==null)return "";
        var c=m.getCliente();if(c.getPersona()==null)return Objects.toString(c.getRazonSocial(),"");
        return (Objects.toString(c.getPersona().getApellido(),"")+" "+Objects.toString(c.getPersona().getNombre(),"")).strip();
    }
    private static String paciente(Peluqueria p){return p.getMascota()==null?"":Objects.toString(p.getMascota().getNombre(),"");}
    private static String precio(Peluqueria p){
        BigDecimal n=p.getPrecioCerrado();
        if(n==null){try{n=new BigDecimal(Objects.toString(p.getPresupuesto(),"").strip());}catch(NumberFormatException ex){return dato(p.getPresupuesto());}}
        return "$ "+new DecimalFormat("#,##0.00",DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-AR"))).format(n);
    }
    private static String dato(Object s){return s==null||s.toString().isBlank()?"—":s.toString();}
    private static String turno(Peluqueria p){return (p.getFecha()==null?"—":p.getFecha().format(FECHA))+" "+(p.getHora()==null?"":p.getHora().format(HORA));}
    private static String estado(Peluqueria p){return p.getEstado()==null?"—":p.getEstado()==EstadoPeluqueriaEnum.ELIMINADO?"Desactivado":p.getEstado().getLabel();}
    private static String tono(EstadoPeluqueriaEnum e){return e==EstadoPeluqueriaEnum.COMPLETADO?"ok":e==EstadoPeluqueriaEnum.CANCELADO||e==EstadoPeluqueriaEnum.ELIMINADO?"error":e==EstadoPeluqueriaEnum.PENDIENTE?"warning":"info";}

    private void cargarHistorial(){
        if(cargando)return;
        LocalDate desde=filtrarFecha.isSelected()?fecha(jdcFechaDesde):null,hasta=filtrarFecha.isSelected()?fecha(jdcFechaHasta):null;
        if(desde!=null&&hasta!=null&&hasta.isBefore(desde)){JOptionPane.showMessageDialog(this,"La fecha Hasta no puede ser anterior a Desde.","Verificar fechas",JOptionPane.WARNING_MESSAGE);return;}
        try{
            Object filtro=jcbEstado.getSelectedItem();String consulta=normal(buscarTexto.getText().strip());
            List<Peluqueria> base=filtro instanceof EstadoPeluqueriaEnum e?operarTurno.obtenerTurnosPorEstados(List.of(e)):
                "Todos".equals(filtro)?operarTurno.obtenerTodosLosTurnosSinFiltro():
                operarTurno.obtenerTurnosPorEstados(List.of(EstadoPeluqueriaEnum.COMPLETADO,EstadoPeluqueriaEnum.CANCELADO,EstadoPeluqueriaEnum.ELIMINADO));
            List<Peluqueria> resultados=(base==null?List.<Peluqueria>of():base).stream().filter(Objects::nonNull)
                .filter(p->desde==null||p.getFecha()!=null&&!p.getFecha().isBefore(desde))
                .filter(p->hasta==null||p.getFecha()!=null&&!p.getFecha().isAfter(hasta))
                .filter(p->consulta.isEmpty()||normal(p.getIdTurno()+" "+paciente(p)+" "+cliente(p)+" "+dato(p.getTipoDeCita())+" "+dato(p.getUsuarioAtiende())).contains(consulta))
                .sorted(Comparator.comparing(Peluqueria::getFecha,Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(Peluqueria::getHora,Comparator.nullsLast(Comparator.reverseOrder()))).toList();
            Map<Integer,PeluqueriaHistorial> nuevosEventos=turnoHistorialDAO.obtenerUltimoHistorialPorTurnos(resultados.stream().map(Peluqueria::getIdTurno).filter(Objects::nonNull).toList());
            cargando=true;
            try{
                paginas.limpiarSeleccion();registros.clear();eventos=nuevosEventos;
                DefaultTableModel modelo=(DefaultTableModel)tableTurnos.getModel();modelo.setRowCount(0);
                for(Peluqueria p:resultados){
                    registros.put(p.getIdTurno(),p);var h=eventos.get(p.getIdTurno());
                    modelo.addRow(new Object[]{false,p.getIdTurno(),turno(p),paciente(p),cliente(p),dato(p.getTipoDeCita()),dato(p.getUsuarioAtiende()),precio(p),estado(p),h==null?"":Objects.toString(h.getMotivo(),""),h==null||h.getFechaEvento()==null?"":h.getFechaEvento().format(MOMENTO)});
                }
                filtrosAplicados="Estado: "+dato(filtro)+(consulta.isEmpty()?"":"\nBúsqueda: "+buscarTexto.getText().strip())+(desde==null?"":"\nDesde: "+desde.format(FECHA))+(hasta==null?"":"\nHasta: "+hasta.format(FECHA));
                paginas.actualizar();lbTurnosRegistrados.setText(resultados.size()==1?"1 turno encontrado":resultados.size()+" turnos encontrados");
            }finally{cargando=false;}
            actualizarAcciones();
        }catch(RuntimeException ex){JOptionPane.showMessageDialog(this,"No se pudo consultar el historial: "+ex.getMessage(),"Historial de turnos",JOptionPane.WARNING_MESSAGE);}
    }

    private void marcarFila(int fila){
        var m=tableTurnos.getModel();if(fila<0||fila>=m.getRowCount())return;
        boolean marcada=Boolean.TRUE.equals(m.getValueAt(fila,0));
        cargando=true;try{for(int i=0;i<m.getRowCount();i++){boolean v=i==fila&&!marcada;if(!Objects.equals(v,m.getValueAt(i,0)))m.setValueAt(v,i,0);}}finally{cargando=false;}
        tableTurnos.repaint();actualizarAcciones();
    }
    private int filaSeleccionada(){
        for(int i=0;i<tableTurnos.getRowCount();i++)if(Boolean.TRUE.equals(tableTurnos.getValueAt(i,0)))return tableTurnos.convertRowIndexToModel(i);
        return -1;
    }
    private void actualizarAcciones(){verFicha.setEnabled(filaSeleccionada()>=0);btnImprimir.setEnabled(tableTurnos.getModel().getRowCount()>0);}
    private static JPanel tarjeta(String titulo){
        JPanel p=new JPanel(new BorderLayout(0,8));p.putClientProperty("FlatLaf.styleClass","tarjeta");p.setBorder(BorderFactory.createEmptyBorder(11,14,11,14));p.add(FichaDialog.tituloSeccion(titulo),BorderLayout.NORTH);return p;
    }
    private static JPanel campo(String etiqueta,Object valor){
        JPanel p=new JPanel(new BorderLayout(0,3));p.setOpaque(false);
        JLabel l=new JLabel(etiqueta);Color c=UIManager.getColor("App.muted.foreground");if(c!=null)l.setForeground(c);
        JTextArea t=new JTextArea(dato(valor));t.setFont(UIManager.getFont("Label.font"));t.setEditable(false);t.setFocusable(false);t.setOpaque(false);t.setBorder(null);t.setLineWrap(true);t.setWrapStyleWord(true);t.setColumns(22);
        p.add(l,BorderLayout.NORTH);p.add(t,BorderLayout.CENTER);return p;
    }
    private static JPanel campos(Object... pares){
        JPanel p=new JPanel(new GridLayout(0,2,16,8));p.setOpaque(false);
        for(int i=0;i<pares.length;i+=2)p.add(campo(pares[i].toString(),pares[i+1]));return p;
    }
    private void abrirFicha(){
        int fila=filaSeleccionada();if(fila<0)return;
        Integer id=(Integer)tableTurnos.getModel().getValueAt(fila,1);Peluqueria p=registros.get(id);if(p==null)return;var h=eventos.get(id);
        JPanel contenido=new JPanel(new BorderLayout(0,10));contenido.setBorder(BorderFactory.createEmptyBorder(14,18,14,18));
        JPanel titulo=new JPanel(new BorderLayout(8,3));titulo.setOpaque(false);
        JLabel nombre=new JLabel("Turno N.º "+id+" — "+dato(paciente(p)));EstiloHibrido.tituloPrincipal(nombre);titulo.add(nombre,BorderLayout.CENTER);
        JLabel est=new JLabel(estado(p));est.setOpaque(true);est.setBorder(BorderFactory.createEmptyBorder(5,9,5,9));Color fg=UIManager.getColor("App.status."+tono(p.getEstado())+".foreground"),bg=UIManager.getColor("App.status."+tono(p.getEstado())+".background");if(fg!=null)est.setForeground(fg);if(bg!=null)est.setBackground(bg);titulo.add(est,BorderLayout.EAST);contenido.add(titulo,BorderLayout.NORTH);
        JPanel cuerpo=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 10","[grow,fill]"));cuerpo.setOpaque(false);
        JPanel paciente=tarjeta("PACIENTE Y CLIENTE");paciente.add(campos("Paciente",paciente(p),"Cliente",cliente(p)),BorderLayout.CENTER);cuerpo.add(paciente);
        JPanel servicio=tarjeta("SERVICIO Y HORARIO");
        var fin=p.getHoraFinServicio()!=null?p.getHoraFinServicio():p.getSlot()==null?null:p.getSlot().getHoraFin();
        servicio.add(campos("Servicio",p.getTipoDeCita(),"Precio",precio(p),"Fecha del turno",p.getFecha()==null?null:p.getFecha().format(FECHA),"Horario",p.getHora()==null?null:p.getHora().format(HORA)+(fin==null?"":" - "+fin.format(HORA))),BorderLayout.CENTER);cuerpo.add(servicio);
        JPanel responsables=tarjeta("REGISTRO DE ATENCIÓN");responsables.add(campos("Responsable registrado",p.getUsuarioAtiende(),"Usuario de gestión",p.getUsuarioGestion(),"Último evento",h==null?null:h.getEvento(),"Fecha y hora del evento",h==null||h.getFechaEvento()==null?null:h.getFechaEvento().format(MOMENTO)),BorderLayout.CENTER);cuerpo.add(responsables);
        if(h!=null&&h.getMotivo()!=null&&!h.getMotivo().isBlank()){
            JPanel motivo=tarjeta(p.getEstado()==EstadoPeluqueriaEnum.CANCELADO?"MOTIVO DE CANCELACIÓN":"MOTIVO DEL ÚLTIMO EVENTO");
            JTextArea nota=new JTextArea(h.getMotivo());nota.setFont(UIManager.getFont("Label.font"));nota.setEditable(false);nota.setFocusable(false);nota.setOpaque(false);nota.setLineWrap(true);nota.setWrapStyleWord(true);nota.setBorder(null);nota.setColumns(48);nota.setRows(3);
            JScrollPane ns=new JScrollPane(nota);ns.setBorder(null);ns.setOpaque(false);ns.getViewport().setOpaque(false);ns.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);motivo.add(ns,BorderLayout.CENTER);cuerpo.add(motivo);
        }
        JScrollPane zona=new JScrollPane(cuerpo);zona.setBorder(null);zona.setOpaque(false);zona.getViewport().setOpaque(false);zona.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);zona.getVerticalScrollBar().setUnitIncrement(16);zona.setPreferredSize(new Dimension(580,Math.min(cuerpo.getPreferredSize().height+4,440)));contenido.add(zona,BorderLayout.CENTER);
        JDialog dialogo=new JDialog(SwingUtilities.getWindowAncestor(this),"Ficha del turno",Dialog.ModalityType.APPLICATION_MODAL);
        JButton cerrar=new JButton("Cerrar");EstiloHibrido.botonesPrimarios(cerrar);EstiloHibrido.alturaAcciones(cerrar);cerrar.setPreferredSize(new Dimension(130,34));cerrar.addActionListener(e->dialogo.dispose());
        JPanel pie=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));pie.setOpaque(false);pie.add(cerrar);contenido.add(pie,BorderLayout.SOUTH);
        dialogo.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);dialogo.setContentPane(contenido);dialogo.getRootPane().setDefaultButton(cerrar);dialogo.getRootPane().registerKeyboardAction(e->dialogo.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialogo.pack();Rectangle area=EstiloHibrido.areaUtilDialogo(dialogo);dialogo.setSize(Math.min(dialogo.getWidth(),area.width-24),Math.min(dialogo.getHeight(),area.height-24));EstiloHibrido.centrarDialogo(dialogo);dialogo.setVisible(true);
    }
    private void imprimirListadoActual(){
        if(tableTurnos.getModel().getRowCount()==0)return;
        try{
            var configuracion=veterinaria.reportes.pdf.ReporteSelectorUtil.configurar(this,"Configurar informe de historial de turnos","Presentación:",new JComboBox<>(new String[]{"Listado (compacto)","Detallado"}),false);
            if(configuracion==null)return;
            JTable copia=new JTable(tableTurnos.getModel());
            ReporteRequest req=new ReporteRequest().put("tabla",copia).put("filtros",filtrosAplicados);
            veterinaria.reportes.pdf.ReporteEjecutor.ejecutarConAviso(this,configuracion.indiceAlcance()==0?ReporteTipo.HISTORIAL_TURNOS_LISTADO:ReporteTipo.HISTORIAL_TURNOS,req);
        }catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"Error al imprimir",JOptionPane.ERROR_MESSAGE);}
    }
    private static final class EstadoRenderer extends TableGradientCell{
        private String texto,tipo;
        EstadoRenderer(){super(0);}
        @Override public Component getTableCellRendererComponent(JTable t,Object v,boolean s,boolean f,int r,int c){
            super.getTableCellRendererComponent(t,"",s,f,r,c);texto=Objects.toString(v,"");tipo=tono("Desactivado".equals(texto)?EstadoPeluqueriaEnum.ELIMINADO:EstadoPeluqueriaEnum.fromLabel(texto));setToolTipText(texto);return this;
        }
        @Override protected void paintComponent(Graphics g0){
            super.paintComponent(g0);if(texto==null||texto.isBlank())return;
            Graphics2D g=(Graphics2D)g0.create();try{
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setFont(getFont());FontMetrics fm=g.getFontMetrics();int w=fm.stringWidth(texto)+16,h=fm.getHeight()+6,x=(getWidth()-w)/2,y=(getHeight()-h)/2;
                Color bg=UIManager.getColor("App.status."+tipo+".background"),fg=UIManager.getColor("App.status."+tipo+".foreground");boolean oscuro=com.formdev.flatlaf.FlatLaf.isLafDark();if(bg==null)bg=new Color(oscuro?0x1C3D5C:0xDFEDFA);if(fg==null)fg=new Color(oscuro?0xA9D5F5:0x185481);
                g.setColor(bg);g.fillRoundRect(x,y,w,h,h,h);g.setColor(fg);g.drawString(texto,x+8,y+3+fm.getAscent());
            }finally{g.dispose();}
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        panelHadear = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        jckbPorFecha = new javax.swing.JCheckBox();
        jckbPorPaciente = new javax.swing.JCheckBox();
        jckbPorVeterinario = new javax.swing.JCheckBox();
        jckbPorEstado = new javax.swing.JCheckBox();
        btnBuscar = new javax.swing.JButton();
        btnImprimir = new javax.swing.JButton();
        jpPorFecha = new javax.swing.JPanel();
        jdcFechaHasta = new com.toedter.calendar.JDateChooser();
        jdcFechaDesde = new com.toedter.calendar.JDateChooser();
        lbDesde = new javax.swing.JLabel();
        lbHasta = new javax.swing.JLabel();
        lbFiltrarPorFecha = new javax.swing.JLabel();
        jsFecha = new javax.swing.JSeparator();
        jpPorPaciente = new javax.swing.JPanel();
        jsPaciente = new javax.swing.JSeparator();
        lbFiltrarPorPaciente = new javax.swing.JLabel();
        lbPaciente = new javax.swing.JLabel();
        jcbPaciente = new javax.swing.JComboBox();
        jpDatosFiltrados = new javax.swing.JPanel();
        lbTurnosRegistrados = new javax.swing.JLabel();
        jSeparator2 = new javax.swing.JSeparator();
        scroll = new javax.swing.JScrollPane();
        tableTurnos = new veterinaria.vista.table.AutoTable();
        jpPorVeterinario = new javax.swing.JPanel();
        lbFiltrarPorVeterinario = new javax.swing.JLabel();
        lbVeterinarioAsignado = new javax.swing.JLabel();
        jcbVeterinario = new javax.swing.JComboBox();
        jsVeterinario = new javax.swing.JSeparator();
        jpPorEstado = new javax.swing.JPanel();
        lbFiltrarPorEstado = new javax.swing.JLabel();
        lbEstado = new javax.swing.JLabel();
        jcbEstado = new javax.swing.JComboBox();
        jsEstado = new javax.swing.JSeparator();

        jLabel1.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel1.setText("Historial de turnos de Peluquería");

        jckbPorFecha.setText("Por fecha");

        jckbPorPaciente.setText("Por paciente");

        jckbPorVeterinario.setText("Por veterinario");

        jckbPorEstado.setText("Por estado");

        btnBuscar.setText("Buscar");

        btnImprimir.setText("Imprimir");

        javax.swing.GroupLayout panelHadearLayout = new javax.swing.GroupLayout(panelHadear);
        panelHadear.setLayout(panelHadearLayout);
        panelHadearLayout.setHorizontalGroup(
            panelHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jSeparator1)
            .addGroup(panelHadearLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel1)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(panelHadearLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(jckbPorFecha)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jckbPorPaciente)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jckbPorVeterinario)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jckbPorEstado)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(btnBuscar, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 270, Short.MAX_VALUE)
                .addComponent(btnImprimir, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
        panelHadearLayout.setVerticalGroup(
            panelHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelHadearLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(panelHadearLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jckbPorFecha)
                    .addComponent(jckbPorPaciente)
                    .addComponent(jckbPorVeterinario)
                    .addComponent(jckbPorEstado)
                    .addComponent(btnBuscar)
                    .addComponent(btnImprimir))
                .addContainerGap(11, Short.MAX_VALUE))
        );

        lbDesde.setText("Desde:");

        lbHasta.setText("Hasta:");

        lbFiltrarPorFecha.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbFiltrarPorFecha.setText("Filtrar por fecha:");

        javax.swing.GroupLayout jpPorFechaLayout = new javax.swing.GroupLayout(jpPorFecha);
        jpPorFecha.setLayout(jpPorFechaLayout);
        jpPorFechaLayout.setHorizontalGroup(
            jpPorFechaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpPorFechaLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpPorFechaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpPorFechaLayout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addGroup(jpPorFechaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jdcFechaDesde, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbDesde))
                        .addGap(18, 18, 18)
                        .addGroup(jpPorFechaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jdcFechaHasta, javax.swing.GroupLayout.PREFERRED_SIZE, 120, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbHasta)))
                    .addComponent(lbFiltrarPorFecha))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(jpPorFechaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpPorFechaLayout.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(jsFecha)
                    .addContainerGap()))
        );
        jpPorFechaLayout.setVerticalGroup(
            jpPorFechaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpPorFechaLayout.createSequentialGroup()
                .addComponent(lbFiltrarPorFecha)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpPorFechaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbDesde)
                    .addComponent(lbHasta))
                .addGap(7, 7, 7)
                .addGroup(jpPorFechaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jdcFechaDesde, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jdcFechaHasta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(17, Short.MAX_VALUE))
            .addGroup(jpPorFechaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpPorFechaLayout.createSequentialGroup()
                    .addContainerGap(75, Short.MAX_VALUE)
                    .addComponent(jsFecha, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap()))
        );

        lbFiltrarPorPaciente.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbFiltrarPorPaciente.setText("Filtrar por paciente:");

        lbPaciente.setText("Paciente: *");

        jcbPaciente.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Seleccionar una Mascota" }));

        javax.swing.GroupLayout jpPorPacienteLayout = new javax.swing.GroupLayout(jpPorPaciente);
        jpPorPaciente.setLayout(jpPorPacienteLayout);
        jpPorPacienteLayout.setHorizontalGroup(
            jpPorPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpPorPacienteLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpPorPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jsPaciente)
                    .addGroup(jpPorPacienteLayout.createSequentialGroup()
                        .addComponent(lbFiltrarPorPaciente)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
            .addGroup(jpPorPacienteLayout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addGroup(jpPorPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lbPaciente)
                    .addComponent(jcbPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jpPorPacienteLayout.setVerticalGroup(
            jpPorPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpPorPacienteLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbFiltrarPorPaciente)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(lbPaciente)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jcbPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jsPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        lbTurnosRegistrados.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbTurnosRegistrados.setText("Turnos de Peluquería registrados:");

        scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableTurnos.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "Nº Turno", "Fecha Turno", "Paciente", "Cliente", "Tipo de Cita", "Atendido por", "Precio", "Estado", "Motivo", "Fecha Evento"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableTurnos.setMinimumSize(new java.awt.Dimension(848, 220));
        tableTurnos.setPreferredSize(new java.awt.Dimension(848, 220));
        tableTurnos.getTableHeader().setReorderingAllowed(false);
        scroll.setViewportView(tableTurnos);

        javax.swing.GroupLayout jpDatosFiltradosLayout = new javax.swing.GroupLayout(jpDatosFiltrados);
        jpDatosFiltrados.setLayout(jpDatosFiltradosLayout);
        jpDatosFiltradosLayout.setHorizontalGroup(
            jpDatosFiltradosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpDatosFiltradosLayout.createSequentialGroup()
                .addGroup(jpDatosFiltradosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpDatosFiltradosLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jpDatosFiltradosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpDatosFiltradosLayout.createSequentialGroup()
                                .addComponent(lbTurnosRegistrados)
                                .addGap(0, 0, Short.MAX_VALUE))
                            .addComponent(jSeparator2, javax.swing.GroupLayout.Alignment.TRAILING)))
                    .addComponent(scroll))
                .addContainerGap())
        );
        jpDatosFiltradosLayout.setVerticalGroup(
            jpDatosFiltradosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpDatosFiltradosLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbTurnosRegistrados)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 42, Short.MAX_VALUE))
        );

        lbFiltrarPorVeterinario.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbFiltrarPorVeterinario.setText("Filtrar por veterinario:");

        lbVeterinarioAsignado.setText("Veterinario:");

        jcbVeterinario.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Seleccione veterinario" }));

        javax.swing.GroupLayout jpPorVeterinarioLayout = new javax.swing.GroupLayout(jpPorVeterinario);
        jpPorVeterinario.setLayout(jpPorVeterinarioLayout);
        jpPorVeterinarioLayout.setHorizontalGroup(
            jpPorVeterinarioLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpPorVeterinarioLayout.createSequentialGroup()
                .addGroup(jpPorVeterinarioLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpPorVeterinarioLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(lbFiltrarPorVeterinario))
                    .addGroup(jpPorVeterinarioLayout.createSequentialGroup()
                        .addGap(16, 16, 16)
                        .addGroup(jpPorVeterinarioLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbVeterinarioAsignado, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jcbVeterinario, javax.swing.GroupLayout.PREFERRED_SIZE, 180, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(jpPorVeterinarioLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpPorVeterinarioLayout.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(jsVeterinario)
                    .addContainerGap()))
        );
        jpPorVeterinarioLayout.setVerticalGroup(
            jpPorVeterinarioLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpPorVeterinarioLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbFiltrarPorVeterinario)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(lbVeterinarioAsignado)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jcbVeterinario, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(14, Short.MAX_VALUE))
            .addGroup(jpPorVeterinarioLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpPorVeterinarioLayout.createSequentialGroup()
                    .addGap(83, 83, 83)
                    .addComponent(jsVeterinario, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
        );

        lbFiltrarPorEstado.setFont(new java.awt.Font("Segoe UI", 1, 12)); // NOI18N
        lbFiltrarPorEstado.setText("Filtrar por estado:");

        lbEstado.setText("Estado: *");

        jcbEstado.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Seleccionar un Estado" }));

        javax.swing.GroupLayout jpPorEstadoLayout = new javax.swing.GroupLayout(jpPorEstado);
        jpPorEstado.setLayout(jpPorEstadoLayout);
        jpPorEstadoLayout.setHorizontalGroup(
            jpPorEstadoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpPorEstadoLayout.createSequentialGroup()
                .addGroup(jpPorEstadoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpPorEstadoLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(lbFiltrarPorEstado))
                    .addGroup(jpPorEstadoLayout.createSequentialGroup()
                        .addGap(17, 17, 17)
                        .addGroup(jpPorEstadoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbEstado)
                            .addComponent(jcbEstado, javax.swing.GroupLayout.PREFERRED_SIZE, 150, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(jpPorEstadoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(jpPorEstadoLayout.createSequentialGroup()
                    .addContainerGap()
                    .addComponent(jsEstado)
                    .addContainerGap()))
        );
        jpPorEstadoLayout.setVerticalGroup(
            jpPorEstadoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpPorEstadoLayout.createSequentialGroup()
                .addComponent(lbFiltrarPorEstado)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(lbEstado)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jcbEstado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 16, Short.MAX_VALUE))
            .addGroup(jpPorEstadoLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpPorEstadoLayout.createSequentialGroup()
                    .addContainerGap(79, Short.MAX_VALUE)
                    .addComponent(jsEstado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addContainerGap()))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jpDatosFiltrados, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jpPorEstado, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpPorVeterinario, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpPorPaciente, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(panelHadear, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpPorFecha, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(8, 8, 8))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(panelHadear, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpPorFecha, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpPorPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpPorVeterinario, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(3, 3, 3)
                .addComponent(jpPorEstado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpDatosFiltrados, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnBuscar;
    private javax.swing.JButton btnImprimir;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JComboBox jcbEstado;
    private javax.swing.JComboBox jcbPaciente;
    private javax.swing.JComboBox jcbVeterinario;
    private javax.swing.JCheckBox jckbPorEstado;
    private javax.swing.JCheckBox jckbPorFecha;
    private javax.swing.JCheckBox jckbPorPaciente;
    private javax.swing.JCheckBox jckbPorVeterinario;
    private com.toedter.calendar.JDateChooser jdcFechaDesde;
    private com.toedter.calendar.JDateChooser jdcFechaHasta;
    private javax.swing.JPanel jpDatosFiltrados;
    private javax.swing.JPanel jpPorEstado;
    private javax.swing.JPanel jpPorFecha;
    private javax.swing.JPanel jpPorPaciente;
    private javax.swing.JPanel jpPorVeterinario;
    private javax.swing.JSeparator jsEstado;
    private javax.swing.JSeparator jsFecha;
    private javax.swing.JSeparator jsPaciente;
    private javax.swing.JSeparator jsVeterinario;
    private javax.swing.JLabel lbDesde;
    private javax.swing.JLabel lbEstado;
    private javax.swing.JLabel lbFiltrarPorEstado;
    private javax.swing.JLabel lbFiltrarPorFecha;
    private javax.swing.JLabel lbFiltrarPorPaciente;
    private javax.swing.JLabel lbFiltrarPorVeterinario;
    private javax.swing.JLabel lbHasta;
    private javax.swing.JLabel lbPaciente;
    private javax.swing.JLabel lbTurnosRegistrados;
    private javax.swing.JLabel lbVeterinarioAsignado;
    private javax.swing.JPanel panelHadear;
    private javax.swing.JScrollPane scroll;
    private javax.swing.JTable tableTurnos;
    // End of variables declaration//GEN-END:variables
}
