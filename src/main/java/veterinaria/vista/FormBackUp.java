package veterinaria.vista;

import java.awt.*;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import net.miginfocom.swing.MigLayout;
import veterinaria.servicio.AuditoriaService;
import veterinaria.util.BackupAlertaUtil;
import veterinaria.util.BackupUtil;
import veterinaria.util.RestauracionBackupService;
import veterinaria.util.SesionUsuario;
import veterinaria.util.ui.ConfiguracionEditable;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.application.form.FichaDialog;

public class FormBackUp extends JPanel implements ConfiguracionEditable {
    private final JButton btnGenerar=new JButton("Generar copia de seguridad");
    private final JButton btnRestaurar=new JButton("Restaurar respaldo…");
    private final JButton btnAbrirCarpeta=new JButton("Abrir carpeta");
    private final JLabel estado=new JLabel("Listo");
    private final JLabel rutaRespaldo=new JLabel();
    private Path carpetaActual=BackupUtil.resolverCarpeta().toAbsolutePath().normalize();
    private final JTextArea resultado=new JTextArea(3,50);
    private final JProgressBar progreso=new JProgressBar();
    private boolean ocupado;

    public FormBackUp(){
        setLayout(new BorderLayout(0,10));setBorder(BorderFactory.createEmptyBorder(10,16,12,16));
        JLabel titulo=new JLabel("Respaldo de la base de datos");EstiloHibrido.tituloPrincipal(titulo);add(titulo,BorderLayout.NORTH);
        JPanel cuerpo=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 12","[grow,fill]"));cuerpo.setOpaque(false);
        JPanel datos=tarjeta("Configuración del respaldo");
        datos.add(new JLabel("Base de datos:"));String base;
        try{base=BackupUtil.getBaseActual();}catch(Exception e){base="No disponible";}
        datos.add(valor(base),"wrap");
        datos.add(new JLabel("Carpeta de respaldo:"));
        JPanel ruta=new JPanel(new MigLayout("insets 0,fillx,gapx 10","[grow,fill][]"));ruta.setOpaque(false);
        rutaRespaldo.putClientProperty("html.disable",true);
        actualizarRuta();
        ruta.add(rutaRespaldo,"wmin 0,growx");
        EstiloHibrido.estilizarAccionOperacion(btnAbrirCarpeta,"ver_recibo.svg");
        EstiloHibrido.alturaAcciones(btnAbrirCarpeta);
        ruta.add(btnAbrirCarpeta,"h 34!");
        datos.add(ruta,"growx,wrap");
        btnAbrirCarpeta.addActionListener(e->abrirCarpeta());
        datos.add(new JLabel("Recordatorio:"));datos.add(valor("Cada 30 días"),"wrap");
        JPanel acciones=new JPanel(new MigLayout("insets 0,fillx,gapx 10","[250!][250!][grow]"));acciones.setOpaque(false);
        acciones.add(btnGenerar,"growx,h 34!");acciones.add(btnRestaurar,"growx,h 34!");
        EstiloHibrido.botonesPrimarios(btnGenerar);
        EstiloHibrido.iconosBoton("exportar.svg",btnGenerar);
        ((com.formdev.flatlaf.extras.FlatSVGIcon)btnGenerar.getIcon()).setColorFilter(
                new com.formdev.flatlaf.extras.FlatSVGIcon.ColorFilter(c -> new Color(0x111111)));
        EstiloHibrido.botonesPeligro(btnRestaurar);
        btnRestaurar.putClientProperty("FlatLaf.style",
                "font: bold; borderColor: $App.status.error.foreground; borderWidth: 1");
        EstiloHibrido.iconosBoton("restaurar_respaldo.svg",btnRestaurar);
        ((com.formdev.flatlaf.extras.FlatSVGIcon)btnRestaurar.getIcon()).setColorFilter(
                new com.formdev.flatlaf.extras.FlatSVGIcon.ColorFilter(c -> {
                    Color color=UIManager.getColor("App.status.error.foreground");
                    return color!=null ? color : new Color(0xF3A9A9);
                }));
        EstiloHibrido.alturaAcciones(btnGenerar,btnRestaurar);
        cuerpo.add(acciones);cuerpo.add(datos);
        JPanel detalle=tarjeta("Resultado de la operación");
        detalle.add(estado,"span 2,wrap");
        resultado.setEditable(false);resultado.setFocusable(false);resultado.setLineWrap(true);resultado.setWrapStyleWord(true);resultado.setOpaque(false);resultado.setFont(UIManager.getFont("Label.font"));resultado.setBorder(null);
        resultado.setText("Generá una copia en formato SQL o recuperá un respaldo en una base de prueba independiente.");
        detalle.add(resultado,"span 2,growx,wrap");
        progreso.setIndeterminate(true);progreso.setVisible(false);detalle.add(progreso,"span 2,growx,hidemode 3");cuerpo.add(detalle);
        add(cuerpo,BorderLayout.CENTER);
        btnGenerar.addActionListener(e->ejecutarBackup());btnRestaurar.addActionListener(e->iniciarRestauracion());
        actualizarBotones();
    }
    private JPanel tarjeta(String titulo){
        JPanel p=new JPanel(new MigLayout("insets 13 16,fillx,wrap 2,gapx 18,gapy 6","[135!][grow,fill]"));
        p.putClientProperty("FlatLaf.styleClass","tarjeta");p.add(FichaDialog.tituloSeccion(titulo),"span 2,wrap");return p;
    }
    private JLabel valor(String s){JLabel l=new JLabel(s);l.putClientProperty("html.disable",true);l.setToolTipText(s);return l;}
    private boolean autenticado(){var s=SesionUsuario.getInstancia();return s.getUsuario()!=null&&s.getUsuario().isActivo()&&s.puede("FormBackUp");}
    private void actualizarBotones(){
        btnGenerar.setEnabled(!ocupado&&autenticado());
        btnAbrirCarpeta.setEnabled(!ocupado&&autenticado());
        btnRestaurar.setEnabled(!ocupado&&RestauracionBackupService.autorizado());
        btnRestaurar.setToolTipText("Recuperar una copia en una base nueva. Solo Administrador.");
    }
    @Override public boolean confirmarSalidaBorrador(){
        if(!ocupado)return true;
        JOptionPane.showMessageDialog(this,"Hay una operación de respaldo en curso.","Operación en curso",JOptionPane.INFORMATION_MESSAGE);return false;
    }
    private void actualizarRuta(){
        rutaRespaldo.setText(carpetaActual.toString());
        rutaRespaldo.setToolTipText(carpetaActual.toString());
    }
    private java.io.File carpetaParaSelector() throws java.io.IOException {
        java.nio.file.Files.createDirectories(carpetaActual);
        return carpetaActual.toFile();
    }
    private void abrirCarpeta(){
        if(ocupado||!autenticado())return;
        try{
            java.io.File carpeta=carpetaParaSelector();
            if(!Desktop.isDesktopSupported()||!Desktop.getDesktop().isSupported(Desktop.Action.OPEN))
                throw new java.io.IOException("No se puede abrir el explorador. Ruta: "+carpeta);
            Desktop.getDesktop().open(carpeta);
        }catch(Exception ex){mostrarError(ex);}
    }
    private JFileChooser selectorRespaldo(){
        try{
            java.io.File carpeta=carpetaParaSelector();
            JFileChooser selector=new JFileChooser(carpeta);
            selector.setCurrentDirectory(carpeta);
            return selector;
        }catch(Exception ex){mostrarError(ex);return null;}
    }
    private void ejecutarBackup(){
        if(ocupado||!autenticado())return;
        JFileChooser selector=selectorRespaldo();
        if(selector==null)return;
        selector.setDialogTitle("Elegir carpeta para el respaldo");selector.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);selector.setSelectedFile(carpetaActual.toFile());
        if(selector.showDialog(this,"Usar esta carpeta")!=JFileChooser.APPROVE_OPTION||selector.getSelectedFile()==null)return;
        Path destino=selector.getSelectedFile().toPath();
        ejecutar("Generando copia de seguridad","BACKUP_CREATE",()->BackupUtil.generarBackup(destino),ruta->{
            BackupAlertaUtil.registrarNuevoBackup();
            carpetaActual=destino.toAbsolutePath().normalize();actualizarRuta();
            veterinaria.vista.application.Application.refrescarNotificaciones();
            estado.setText("Copia generada correctamente");resultado.setText("Archivo generado:\n"+ruta);
        });
    }
    private void iniciarRestauracion(){
        if(ocupado||!RestauracionBackupService.autorizado())return;
        JFileChooser selector=selectorRespaldo();
        if(selector==null)return;
        selector.setDialogTitle("Seleccionar respaldo a restaurar");selector.setFileFilter(new FileNameExtensionFilter("Respaldos SQL (*.sql)","sql"));selector.setAcceptAllFileFilterUsed(false);
        if(selector.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION||selector.getSelectedFile()==null)return;
        Path archivo=selector.getSelectedFile().toPath();
        try{BackupUtil.validarArchivoRespaldo(archivo);}catch(Exception ex){mostrarError(ex);return;}
        Object[] opciones={"Restaurar en base de prueba","Cancelar"};
        if(JOptionPane.showOptionDialog(this,"Archivo: "+archivo.getFileName()+"\n\nSe creará una base de prueba nueva.\nLa base actual no se reemplazará.\n\n¿Confirmás la restauración?","Confirmar restauración",JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,opciones,opciones[1])!=0)return;
        ejecutar("Restaurando respaldo","BACKUP_RESTORE",()->RestauracionBackupService.restaurarEnPrueba(archivo),r->{
            estado.setText("Restauración completada");resultado.setText("Base de prueba: "+r.base()+"\nTablas recuperadas: "+r.tablas()+"\nLa conexión de VetPRO no se modificó.");
        });
    }
    private <T> void ejecutar(String texto,String accion,Callable<T> operacion,Consumer<T> exito){
        ocupado=true;actualizarBotones();estado.setText(texto+"...");resultado.setText("Operación en curso.");progreso.setVisible(true);
        var actor=SesionUsuario.getInstancia().getUsuario();
        new SwingWorker<T,Void>(){
            @Override protected T doInBackground()throws Exception{return operacion.call();}
            @Override protected void done(){
                try{T r=get();exito.accept(r);auditar(actor,accion,AuditoriaService.RESULT_OK,resultado.getText(),null);}
                catch(InterruptedException ex){Thread.currentThread().interrupt();mostrarError(ex);auditar(actor,accion,AuditoriaService.RESULT_ERROR,texto,"Operación interrumpida");}
                catch(ExecutionException ex){Throwable causa=ex.getCause()==null?ex:ex.getCause();mostrarError(causa);auditar(actor,accion,AuditoriaService.RESULT_ERROR,texto,causa.getMessage());}
                finally{ocupado=false;progreso.setVisible(false);actualizarBotones();}
            }
        }.execute();
    }
    private void auditar(veterinaria.entidad.Usuario actor,String accion,String res,String descripcion,String error){
        new AuditoriaService().registrarConUsuario(actor,accion,"Backup",null,"FormBackUp",descripcion,res,null,null,error);
    }
    private void mostrarError(Throwable ex){estado.setText("No se completó la operación");resultado.setText(java.util.Objects.toString(ex.getMessage(),"Error inesperado"));JOptionPane.showMessageDialog(this,resultado.getText(),"Respaldo de la base de datos",JOptionPane.WARNING_MESSAGE);}

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 400, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 300, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents


    // Variables declaration - do not modify//GEN-BEGIN:variables
    // End of variables declaration//GEN-END:variables
}
