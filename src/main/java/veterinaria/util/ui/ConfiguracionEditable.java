package veterinaria.util.ui;
import java.awt.Component;
import javax.swing.JOptionPane;
public interface ConfiguracionEditable {
    boolean confirmarSalidaBorrador();
    default void iniciarSeguimientoBorrador(){}
    static boolean confirmar(Component padre){
        Object[] opciones={"Seguir editando","Descartar cambios"};
        return JOptionPane.showOptionDialog(padre,"Hay cambios sin guardar. ¿Qué querés hacer?","Cambios sin guardar",JOptionPane.DEFAULT_OPTION,JOptionPane.WARNING_MESSAGE,null,opciones,opciones[0])==1;
    }
}
