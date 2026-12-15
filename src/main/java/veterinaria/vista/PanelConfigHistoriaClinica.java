package veterinaria.vista;

import veterinaria.util.ui.EstiloHibrido;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import javax.swing.*;
import veterinaria.servicio.ConfiguracionService;
import veterinaria.servicio.HistoriaClinicaPreferencias;

/** Preferencias de visibilidad de eventos, solo para Historia Clínica y sus reportes. */
public class PanelConfigHistoriaClinica extends JPanel {

    private final ConfiguracionService servicio = new ConfiguracionService();
    private final JCheckBox visitas = new JCheckBox("Consultas veterinarias");
    private final JCheckBox laboratorio = new JCheckBox("Laboratorio");
    private final JCheckBox hospitalizacion = new JCheckBox("Hospitalizaciones");
    private final JCheckBox procedimientos = new JCheckBox("Procedimientos");
    private final JCheckBox peluqueria = new JCheckBox("Peluquería");
    private final JCheckBox otros = new JCheckBox("Otros tipos de eventos");

    public PanelConfigHistoriaClinica() {
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel cuerpo = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 0, fillx, wrap 1, gapy 12", "[grow,fill]"));
        cuerpo.setOpaque(false);
        JLabel titulo = new JLabel("Historia clínica");
        EstiloHibrido.tituloPrincipal(titulo);
        cuerpo.add(titulo);
        cuerpo.add(new JLabel("Elegí los eventos que se mostrarán en la historia clínica y sus comprobantes PDF."));
        JPanel opciones = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 18, fillx, wrap 2, gapx 24, gapy 18", "[grow,fill][grow,fill]"));
        opciones.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel seccion = new JLabel("Eventos incluidos");
        seccion.setFont(seccion.getFont().deriveFont(java.awt.Font.BOLD, 15f));
        opciones.add(seccion, "span 2, wrap");
        for (JCheckBox check : new JCheckBox[]{
                visitas, laboratorio, hospitalizacion, procedimientos, peluqueria, otros}) {
            check.setOpaque(false);
            opciones.add(check, "growx, hmin 28");
        }
        cuerpo.add(opciones, "growx");
        JPanel nota = new JPanel(new net.miginfocom.swing.MigLayout(
                "insets 12 18 12 18, fillx, wrap 1, gapy 4", "[grow,fill]"));
        nota.putClientProperty("FlatLaf.styleClass", "tarjeta");
        JLabel aviso = new JLabel("Conservación de la información");
        aviso.setFont(aviso.getFont().deriveFont(java.awt.Font.BOLD));
        nota.add(aviso);
        nota.add(new JLabel("Los eventos que no se muestran siguen registrados. No se eliminan ni se modifican."));
        cuerpo.add(nota, "growx");
        add(cuerpo, BorderLayout.NORTH);
        JButton guardar = new JButton("Guardar configuración");
        EstiloHibrido.botonesPrimarios(guardar);
        EstiloHibrido.iconosBoton("guardar_disquete.svg", guardar);
        EstiloHibrido.alturaAcciones(guardar);
        guardar.addActionListener(e -> guardar());
        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(guardar);
        add(acciones, BorderLayout.SOUTH);
        cargar();
    }

    public final void cargar() {
        visitas.setSelected(servicio.getBoolean(HistoriaClinicaPreferencias.KEY_VISITAS, true));
        laboratorio.setSelected(servicio.getBoolean(HistoriaClinicaPreferencias.KEY_LABORATORIO, true));
        hospitalizacion.setSelected(servicio.getBoolean(HistoriaClinicaPreferencias.KEY_HOSPITALIZACION, true));
        procedimientos.setSelected(servicio.getBoolean(HistoriaClinicaPreferencias.KEY_PROCEDIMIENTOS, true));
        peluqueria.setSelected(servicio.getBoolean(HistoriaClinicaPreferencias.KEY_PELUQUERIA, false));
        otros.setSelected(servicio.getBoolean(HistoriaClinicaPreferencias.KEY_OTROS, true));
    }

    private void guardar() {
        boolean ok =
                servicio.setBoolean(HistoriaClinicaPreferencias.KEY_VISITAS, visitas.isSelected(),
                        "Incluir consultas veterinarias en la historia clínica");
        ok = servicio.setBoolean(HistoriaClinicaPreferencias.KEY_LABORATORIO, laboratorio.isSelected(),
                        "Incluir laboratorio en la historia clínica") && ok;
        ok = servicio.setBoolean(HistoriaClinicaPreferencias.KEY_HOSPITALIZACION, hospitalizacion.isSelected(),
                        "Incluir hospitalizaciones en la historia clínica") && ok;
        ok = servicio.setBoolean(HistoriaClinicaPreferencias.KEY_PROCEDIMIENTOS, procedimientos.isSelected(),
                        "Incluir procedimientos en la historia clínica") && ok;
        ok = servicio.setBoolean(HistoriaClinicaPreferencias.KEY_PELUQUERIA, peluqueria.isSelected(),
                        "Incluir peluquería en la historia clínica") && ok;
        ok = servicio.setBoolean(HistoriaClinicaPreferencias.KEY_OTROS, otros.isSelected(),
                        "Incluir otros eventos en la historia clínica") && ok;
        if (ok) {
            JOptionPane.showMessageDialog(this,
                    "Configuración guardada. La Historia Clínica aplicará los cambios al volver a consultarla.");
        } else {
            JOptionPane.showMessageDialog(this,
                    "No se pudieron guardar todas las preferencias. Revisá la conexión a MySQL.",
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
