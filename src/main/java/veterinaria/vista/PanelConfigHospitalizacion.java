package veterinaria.vista;

import javax.swing.*;
import java.awt.BorderLayout;
import net.miginfocom.swing.MigLayout;
import veterinaria.util.SesionUsuario;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.persistencia.JPAUtil;
import veterinaria.servicio.AuditoriaService;
import veterinaria.servicio.ConfiguracionService;

/** Capacidad real de atención clínica, independiente de las cirugías ambulatorias. */
public class PanelConfigHospitalizacion extends JPanel {
    private final JSpinner capacidad = new JSpinner(new SpinnerNumberModel(1,1,50,1));
    private final JCheckBox internacion = new JCheckBox("Habilitar internaciones prolongadas");
    private final JButton guardar = new JButton("Guardar");
    private final ConfiguracionService config = new ConfiguracionService();
    public PanelConfigHospitalizacion() {
        setLayout(new MigLayout("insets 20,fillx,wrap 1,gapy 12","[grow,fill]"));
        JLabel titulo=new JLabel("Capacidad de hospitalización"); EstiloHibrido.tituloPrincipal(titulo); add(titulo);
        add(new JLabel("Pacientes simultáneos en observación clínica:")); add(capacidad,"w 130!");
        add(new JLabel("Las cirugías ambulatorias no utilizan estas plazas."));
        add(internacion);
        EstiloHibrido.botonesPrimarios(guardar);EstiloHibrido.iconosBoton("guardar_disquete.svg",guardar);EstiloHibrido.alturaAcciones(guardar);
        add(guardar,"alignx right,w 150!,h 34!"); guardar.addActionListener(e->guardar());
    }
    public final void cargar() {
        ConfiguracionService.invalidateCache();
        capacidad.setValue(Math.max(1,Math.min(50,config.getInt("HOSPITALIZACION_CAPACIDAD_OBSERVACION",1))));
        internacion.setSelected(config.getBoolean("HOSPITALIZACION_PERMITIR_INTERNACION",false));
        boolean admin=SesionUsuario.getInstancia().isAdministrador();
        capacidad.setEnabled(admin);internacion.setEnabled(admin);guardar.setEnabled(admin);
    }
    private void guardar() {
        if(!SesionUsuario.getInstancia().isAdministrador()) return;
        try { capacidad.commitEdit(); } catch(java.text.ParseException ex) { JOptionPane.showMessageDialog(this,"Ingrese una capacidad válida.");return; }
        int plazas=(Integer)capacidad.getValue();
        var em=JPAUtil.getEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("INSERT INTO configuracion (clave,valor,descripcion) VALUES ('HOSPITALIZACION_MUTEX','1','Control transaccional de ingresos') ON DUPLICATE KEY UPDATE valor=valor").executeUpdate();
            actualizar(em,"HOSPITALIZACION_CAPACIDAD_OBSERVACION",String.valueOf(plazas),"Capacidad simultánea de observación");
            actualizar(em,"HOSPITALIZACION_PERMITIR_INTERNACION",internacion.isSelected()?"1":"0","Habilitar internación prolongada");
            em.getTransaction().commit(); ConfiguracionService.invalidateCache();
            JOptionPane.showMessageDialog(this,"Configuración guardada.");
        } catch(Exception ex) { JOptionPane.showMessageDialog(this,"No se pudo guardar: "+ex.getMessage(),"Advertencia",JOptionPane.WARNING_MESSAGE); }
        finally { if(em.getTransaction().isActive()) em.getTransaction().rollback();em.close(); }
    }
    private void actualizar(javax.persistence.EntityManager em,String clave,String valor,String descripcion) {
        var lista=em.createQuery("SELECT c FROM Configuracion c WHERE c.clave=:clave",veterinaria.entidad.Configuracion.class).setParameter("clave",clave).getResultList();
        var c=lista.isEmpty()?new veterinaria.entidad.Configuracion(null,clave,valor,descripcion):lista.get(0);
        String antes=lista.isEmpty()?null:c.getValor(); c.setValor(valor);c.setDescripcion(descripcion);
        if(lista.isEmpty())em.persist(c); em.flush();
        AuditoriaService.registrarEnTransaccion(em,"UPDATE","Configuracion",c.getIdConfiguracion(),"Hospitalizacion","Cambio de "+clave,antes,valor);
    }
}
