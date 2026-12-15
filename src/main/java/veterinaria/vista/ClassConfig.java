package veterinaria.vista;

import veterinaria.util.ui.EstiloHibrido;
import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

import veterinaria.util.ui.TableLayoutSupport;

public class ClassConfig extends JPanel {

    private final JTabbedPane tabs = new JTabbedPane();

    private final PanelRolesPermisos panelRolesPermisos = new PanelRolesPermisos();
    private final PanelMetodosPago panelMetodosPago = new PanelMetodosPago();
    private final PanelConfigVentas panelConfigVentas = new PanelConfigVentas();
    private final PanelConfigPeluqueria panelConfigPeluqueria = new PanelConfigPeluqueria();
    private final PanelTiposCitaPeluqueria panelTiposCitaPeluqueria = new PanelTiposCitaPeluqueria();
    private final PanelRubros panelRubros = new PanelRubros();
    private final PanelConfigHistoriaClinica panelHistoriaClinica = new PanelConfigHistoriaClinica();

    private final PanelConfigHospitalizacion panelHospitalizacion = new PanelConfigHospitalizacion();

    private final PanelConfigProfesionalesExternos panelProfesionalesExternos = new PanelConfigProfesionalesExternos();

    private final PanelConfigTratamientosProfesionales panelTratamientos = new PanelConfigTratamientosProfesionales();

    private final PanelConfigTiposProcedimiento panelTiposProcedimiento=new PanelConfigTiposProcedimiento();

    public ClassConfig() {
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));

        JLabel titulo = new JLabel("Configuración");
        EstiloHibrido.tituloPrincipal(titulo);
        add(titulo, BorderLayout.NORTH);
        tabs.putClientProperty("FlatLaf.style", "tabHeight: 36; tabInsets: 0,14,0,14");
        tabs.setTabPlacement(JTabbedPane.TOP);
        tabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);

        tabs.addTab("Roles y Permisos", panelRolesPermisos);
        tabs.addTab("Métodos de Pago", panelMetodosPago);
        tabs.addTab("Ventas", panelConfigVentas);
        tabs.addTab("Turnos y Horarios", panelConfigPeluqueria);
        tabs.addTab("Tipos de cita de peluquería", panelTiposCitaPeluqueria);
        tabs.addTab("Rubros / Stock", panelRubros);
        tabs.addTab("Historia Clínica", panelHistoriaClinica);
        tabs.addTab("Hospitalización", panelHospitalizacion);
        tabs.addTab("Profesionales externos", panelProfesionalesExternos);
        tabs.addTab("Tratamientos profesionales", panelTratamientos);
        tabs.addTab("Procedimientos", panelTiposProcedimiento);

        tabs.addChangeListener(e -> {
            cargarSolapaSeleccionada();
            TableLayoutSupport.prepare(tabs.getSelectedComponent());
        });
        add(tabs, BorderLayout.CENTER);

        tabs.setSelectedIndex(0);
        TableLayoutSupport.prepare(tabs.getSelectedComponent());
    }

    private void cargarSolapaSeleccionada() {
        switch (tabs.getSelectedIndex()) {
            case 1:
                panelMetodosPago.refrescarTabla();
                break;
            case 2:
                panelConfigVentas.cargar();
                break;
            case 3:
                panelConfigPeluqueria.cargar();
                break;
            case 4:
                panelTiposCitaPeluqueria.cargarTabla();
                break;
            case 5:
                panelRubros.refrescarTabla();
                break;
            case 6:
                panelHistoriaClinica.cargar();
                break;
            case 7:
                panelHospitalizacion.cargar();
                break;
            case 8:
                panelProfesionalesExternos.cargar();
                break;
            case 9:
                panelTratamientos.cargar();
                break;
            case 10:
                panelTiposProcedimiento.cargar();
                break;
            default:
                break;
        }
    }
}
