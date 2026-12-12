package veterinaria.vista;

import veterinaria.util.ui.EstiloHibrido;
import javax.swing.*;
import java.awt.*;
import veterinaria.util.BackupAlertaUtil;
import veterinaria.util.BackupUtil;

public class FormBackUp extends JPanel {

    private final JButton btnGenerar = new JButton("Generar Copia de Seguridad Ahora");
    private final JTextArea txtResultado = new JTextArea(8, 40);

    public FormBackUp() {
        setLayout(new BorderLayout(15, 15));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel titulo = new JLabel("Respaldo de la base de datos");
        EstiloHibrido.tituloPrincipal(titulo);

        EstiloHibrido.botonesPrimarios(btnGenerar);
        EstiloHibrido.iconosBoton("guardar_usuario.svg", btnGenerar);
        EstiloHibrido.alturaAcciones(btnGenerar);
        JPanel acciones = EstiloHibrido.filaAcciones();
        acciones.add(btnGenerar);

        JPanel encabezado = new JPanel(new BorderLayout(10, 0));
        encabezado.add(titulo, BorderLayout.WEST);
        encabezado.add(acciones, BorderLayout.CENTER);
        add(encabezado, BorderLayout.NORTH);

        txtResultado.setEditable(false);
        txtResultado.setLineWrap(true);
        txtResultado.setWrapStyleWord(true);
        txtResultado.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        txtResultado.setText("Generá un archivo .sql de respaldo de la base de datos.");

        JPanel resultado = new JPanel(new BorderLayout(0, 8));
        EstiloHibrido.superficies(resultado);
        resultado.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        JLabel estado = new JLabel("Resultado del respaldo");
        EstiloHibrido.titulos(estado);
        resultado.add(estado, BorderLayout.NORTH);
        JScrollPane detalle = new JScrollPane(txtResultado);
        detalle.setBorder(BorderFactory.createEmptyBorder());
        resultado.add(detalle, BorderLayout.CENTER);
        add(resultado, BorderLayout.CENTER);

        // Evento del botón
        btnGenerar.addActionListener(e -> ejecutarBackup());
    }

    private void ejecutarBackup() {

        try {

            String ruta = BackupUtil.generarBackup();

            BackupAlertaUtil.registrarNuevoBackup();

            txtResultado.setText(
                    "✓ Copia de seguridad realizada correctamente.\n\n"
                    + "Archivo generado:\n"
                    + ruta
            );

            JOptionPane.showMessageDialog(
                    this,
                    "La copia de seguridad se generó correctamente.",
                    "Backup realizado",
                    JOptionPane.INFORMATION_MESSAGE
            );

        } catch (Exception ex) {

            txtResultado.setText(
                    "✗ Error al generar la copia de seguridad.\n\n"
                    + ex.getMessage()
            );

            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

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
