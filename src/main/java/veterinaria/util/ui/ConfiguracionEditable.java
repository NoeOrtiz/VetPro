package veterinaria.util.ui;
import java.awt.Component;
import javax.swing.JOptionPane;
public interface ConfiguracionEditable {
    boolean confirmarSalidaBorrador();
    default void iniciarSeguimientoBorrador(){}
    static boolean confirmar(Component padre){
        javax.swing.JDialog d=new javax.swing.JDialog(javax.swing.SwingUtilities.getWindowAncestor(padre),"Cambios sin guardar",java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        javax.swing.JPanel panel=new javax.swing.JPanel(new java.awt.BorderLayout(12,16));panel.setBorder(javax.swing.BorderFactory.createEmptyBorder(16,18,16,18));
        javax.swing.JLabel alerta=new javax.swing.JLabel(javax.swing.UIManager.getIcon("OptionPane.warningIcon"));
        panel.add(alerta,java.awt.BorderLayout.WEST);panel.add(new javax.swing.JLabel("Hay cambios sin guardar. ¿Qué querés hacer?"),java.awt.BorderLayout.CENTER);
        javax.swing.JButton seguir=new javax.swing.JButton("Seguir editando"),descartar=new javax.swing.JButton("Descartar cambios");
        EstiloHibrido.botonesPrimarios(seguir);EstiloHibrido.botonesSecundarios(descartar);EstiloHibrido.alturaAcciones(seguir,descartar);
        for(var boton:new javax.swing.JButton[]{seguir,descartar}){boton.setFont(javax.swing.UIManager.getFont("Button.font"));boton.setPreferredSize(new java.awt.Dimension(165,34));}
        boolean[] confirmado={false};seguir.addActionListener(e->d.dispose());descartar.addActionListener(e->{confirmado[0]=true;d.dispose();});
        javax.swing.JPanel pie=new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT,8,0));pie.setOpaque(false);pie.add(seguir);pie.add(descartar);panel.add(pie,java.awt.BorderLayout.SOUTH);
        d.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);d.setContentPane(panel);d.getRootPane().setDefaultButton(seguir);d.getRootPane().registerKeyboardAction(e->d.dispose(),javax.swing.KeyStroke.getKeyStroke("ESCAPE"),javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.pack();d.setResizable(false);d.setLocationRelativeTo(padre);d.setVisible(true);return confirmado[0];
    }
}
