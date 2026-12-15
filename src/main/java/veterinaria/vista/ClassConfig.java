package veterinaria.vista;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.extras.FlatSVGIcon;
import com.formdev.flatlaf.ui.FlatLineBorder;
import com.formdev.flatlaf.util.UIScale;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import javax.swing.*;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.util.ui.TableLayoutSupport;

/** Menú de configuración. Conserva los paneles y sus operaciones originales. */
public class ClassConfig extends JPanel {
    private static final Color VERDE = new Color(132,191,78);
    private final CardLayout navegacion = new CardLayout();
    private final JPanel vistas = new JPanel(navegacion);
    private final JPanel accesos = new JPanel(new GridLayout(0,3,14,14));
    private final JLabel titulo = new JLabel("Configuración");
    private final JButton volver = new JButton("Volver a Configuración");

    private final PanelRolesPermisos panelRolesPermisos = new PanelRolesPermisos();
    private final PanelMetodosPago panelMetodosPago = new PanelMetodosPago();
    private final PanelConfigVentas panelConfigVentas = new PanelConfigVentas();
    private final PanelConfigPeluqueria panelConfigPeluqueria = new PanelConfigPeluqueria();
    private final PanelTiposCitaPeluqueria panelTiposCitaPeluqueria = new PanelTiposCitaPeluqueria();
    private final PanelRubros panelRubros = new PanelRubros();
    private final PanelConfigCategoriasGastos panelGastos = new PanelConfigCategoriasGastos();
    private final PanelConfigHistoriaClinica panelHistoriaClinica = new PanelConfigHistoriaClinica();
    private final PanelConfigHospitalizacion panelHospitalizacion = new PanelConfigHospitalizacion();
    private final PanelConfigProfesionalesExternos panelProfesionalesExternos = new PanelConfigProfesionalesExternos();
    private final PanelConfigTratamientosProfesionales panelTratamientos = new PanelConfigTratamientosProfesionales();
    private final PanelConfigTiposProcedimiento panelTiposProcedimiento = new PanelConfigTiposProcedimiento();

    public ClassConfig() {
        setLayout(new BorderLayout(0,10));
        setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
        JPanel cabecera = new JPanel(new BorderLayout(8,0));
        cabecera.setOpaque(false);
        EstiloHibrido.tituloPrincipal(titulo);
        cabecera.add(titulo,BorderLayout.WEST);
        EstiloHibrido.botonesSecundarios(volver);
        EstiloHibrido.alturaAcciones(volver);
        volver.addActionListener(e -> mostrarInicio());
        cabecera.add(volver,BorderLayout.EAST);
        add(cabecera,BorderLayout.NORTH);

        JPanel inicio = new JPanel(new BorderLayout(0,12));
        inicio.setOpaque(false);
        JLabel subtitulo = new JLabel("Administración y parámetros del sistema");
        inicio.add(subtitulo,BorderLayout.NORTH);
        accesos.setOpaque(false);
        inicio.add(accesos,BorderLayout.CENTER);
        vistas.setOpaque(false);
        vistas.add(inicio,"inicio");

        registrar("roles","Roles y permisos","Accesos y seguridad","1.svg",panelRolesPermisos,() -> {});
        registrar("pagos","Métodos de pago","Descuentos y recargos","5.svg",panelMetodosPago,panelMetodosPago::refrescarTabla);
        registrar("ventas","Ventas","Precios y comprobantes","5.svg",panelConfigVentas,panelConfigVentas::cargar);
        registrar("horarios","Turnos y horarios","Días y disponibilidad","10.svg",panelConfigPeluqueria,panelConfigPeluqueria::cargar);
        registrar("citas","Tipos de cita de peluquería","Servicios y precios","10.svg",panelTiposCitaPeluqueria,panelTiposCitaPeluqueria::cargarTabla);
        registrar("rubros","Rubros y stock","Categorías y existencias","6.svg",panelRubros,panelRubros::refrescarTabla);
        registrar("gastos","Categorías de gastos","Servicios y gastos de funcionamiento","5.svg",panelGastos,panelGastos::cargar);
        registrar("historia","Historia clínica","Eventos y reportes","pacientes.svg",panelHistoriaClinica,panelHistoriaClinica::cargar);
        registrar("hospital","Hospitalización","Capacidad e internaciones","3.svg",panelHospitalizacion,panelHospitalizacion::cargar);

        JTabbedPane profesionales = new JTabbedPane();
        profesionales.putClientProperty("FlatLaf.style","tabHeight: 36; tabInsets: 0,14,0,14");
        profesionales.addTab("Profesionales externos",panelProfesionalesExternos);
        profesionales.addTab("Título profesional",panelTratamientos);
        profesionales.addChangeListener(e -> {
            if(profesionales.getSelectedIndex()==0) panelProfesionalesExternos.cargar();
            else panelTratamientos.cargar();
            TableLayoutSupport.prepare(profesionales.getSelectedComponent());
        });
        registrar("profesionales","Profesionales","Externos y títulos profesionales","1.svg",profesionales,() -> {
            if(profesionales.getSelectedIndex()==0) panelProfesionalesExternos.cargar();
            else panelTratamientos.cargar();
        });
        registrar("procedimientos","Procedimientos","Tipos y circuito clínico","3.svg",panelTiposProcedimiento,panelTiposProcedimiento::cargar);

        accesos.addComponentListener(new ComponentAdapter(){
            @Override public void componentResized(ComponentEvent e){
                int columnas = accesos.getWidth() >= UIScale.scale(1020) ? 4 : accesos.getWidth() >= UIScale.scale(650) ? 3 : 2;
                GridLayout layout=(GridLayout)accesos.getLayout();
                if(layout.getColumns()!=columnas){layout.setColumns(columnas);accesos.revalidate();}
            }
        });
        add(vistas,BorderLayout.CENTER);
        mostrarInicio();
    }

    private void registrar(String id,String nombre,String descripcion,String icono,JComponent panel,Runnable cargar){
        vistas.add(panel,id);
        accesos.add(card(nombre,descripcion,icono,() -> {
            cargar.run();
            TableLayoutSupport.prepare(panel);
            titulo.setText("Configuración");
            volver.setVisible(true);
            navegacion.show(vistas,id);
            SwingUtilities.invokeLater(() -> enfocarBuscador(panel));
        }));
    }

    private void mostrarInicio(){
        titulo.setText("Configuración");
        volver.setVisible(false);
        navegacion.show(vistas,"inicio");
        revalidate(); repaint();
    }

    private static boolean enfocarBuscador(Component c){
        if(!c.isVisible()) return false;
        if(c instanceof JTextField t && t.isEditable() && t.isEnabled()
                && (t.getClientProperty("JTextField.placeholderText")!=null
                    || (t.getName()!=null && t.getName().toLowerCase(java.util.Locale.ROOT).contains("busc")))){
            t.requestFocusInWindow(); return true;
        }
        if(c instanceof Container p) for(Component hijo:p.getComponents()) if(enfocarBuscador(hijo))return true;
        return false;
    }

    /** Mismos colores, superficie, contorno y hover que los accesos de FormBienvenida. */
    private JButton card(String nombre,String descripcion,String simbolo,Runnable accion){
        JButton b=new JButton(){
            @Override protected void paintComponent(Graphics graphics){
                Graphics2D g=(Graphics2D)graphics.create();
                try{
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                    Color superficie=UIManager.getColor("App.surface.background");
                    if(superficie==null) superficie=FlatLaf.isLafDark()?new Color(38,49,61):new Color(246,248,250);
                    g.setColor(getModel().isRollover()||isFocusOwner()?(FlatLaf.isLafDark()?new Color(0x3A4F53):new Color(0xE9F2DC)):superficie);
                    int radio=UIScale.scale(14);
                    g.fillRoundRect(0,0,getWidth(),getHeight(),radio,radio);
                }finally{g.dispose();}
                super.paintComponent(graphics);
            }
        };
        b.setLayout(new GridBagLayout());
        b.setContentAreaFilled(false); b.setOpaque(false); b.setRolloverEnabled(true);
        b.setFocusPainted(false); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setToolTipText(nombre+" — "+descripcion);
        b.getAccessibleContext().setAccessibleName(nombre);
        String recurso="veterinaria/menu/icon/"+simbolo;
        if(getClass().getClassLoader().getResource(recurso)==null)recurso="veterinaria/menu/icon/3.svg";
        FlatSVGIcon svg=new FlatSVGIcon(recurso,1.6f);
        FlatSVGIcon.ColorFilter filtro=new FlatSVGIcon.ColorFilter();
        filtro.add(Color.decode("#969696"),VERDE,VERDE);svg.setColorFilter(filtro);
        JLabel icono=new JLabel(svg,SwingConstants.CENTER);
        JLabel etiqueta=new JLabel("<html><div align='center'>"+nombre+"</div></html>",SwingConstants.CENTER);
        etiqueta.setFont(etiqueta.getFont().deriveFont(Font.BOLD,16f));
        JLabel detalle=new JLabel("<html><div align='center'>"+descripcion+"</div></html>",SwingConstants.CENTER);
        // Tres filas centradas: título, icono y descripción, sin alterar el tamaño de la card.
        GridBagConstraints c=new GridBagConstraints();
        c.gridx=0; c.weightx=1; c.weighty=1;
        c.fill=GridBagConstraints.HORIZONTAL; c.anchor=GridBagConstraints.CENTER;
        c.gridy=0; b.add(etiqueta,c);
        c.gridy=1; b.add(icono,c);
        c.gridy=2; b.add(detalle,c);
        Insets margen=new Insets(10,12,10,12);
        Runnable estilo=() -> {
            boolean hover=b.getModel().isRollover()||b.isFocusOwner();
            b.setBorder(new FlatLineBorder(margen,hover?VERDE:new Color(80,99,113),hover?2:1,14));
            etiqueta.setForeground(hover?VERDE:UIManager.getColor("Label.foreground"));
            Color muted=UIManager.getColor("App.muted.foreground");
            detalle.setForeground(muted!=null?muted:FlatLaf.isLafDark()?new Color(185,195,205):new Color(83,96,110));
            b.repaint();
        };
        b.getModel().addChangeListener(e -> estilo.run());
        b.addFocusListener(new java.awt.event.FocusAdapter(){
            @Override public void focusGained(java.awt.event.FocusEvent e){estilo.run();}
            @Override public void focusLost(java.awt.event.FocusEvent e){estilo.run();}
        });
        b.addPropertyChangeListener("UI",e -> SwingUtilities.invokeLater(estilo));
        estilo.run();
        b.addActionListener(e -> accion.run());
        return b;
    }
}
