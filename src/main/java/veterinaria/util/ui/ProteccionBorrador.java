package veterinaria.util.ui;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.HierarchyEvent;
import java.util.*;
import javax.swing.*;
import javax.swing.text.JTextComponent;

/** Captura el contenido del editor al abrirlo; las pantallas de listado no generan borradores. */
public final class ProteccionBorrador {
    private final Map<JComponent,List<Object>> bases=new IdentityHashMap<>();
    private final Set<JComponent> observados=Collections.newSetFromMap(new IdentityHashMap<>());
    public void observar(JComponent... paneles){
        for(JComponent panel:paneles){
            if(panel==null||!observados.add(panel))continue;
            panel.addHierarchyListener(e->{
                if((e.getChangeFlags()&HierarchyEvent.SHOWING_CHANGED)==0)return;
                if(panel.isShowing()){
                    SwingUtilities.invokeLater(()->{if(panel.isShowing())bases.putIfAbsent(panel,capturar(panel));});
                }else bases.remove(panel);
            });
            if(panel.isShowing())SwingUtilities.invokeLater(()->{if(panel.isShowing())bases.putIfAbsent(panel,capturar(panel));});
        }
    }
    public boolean hayCambios(){
        for(JComponent p:observados)if(p.isShowing()){
            List<Object> base=bases.get(p);
            if(base==null||!base.equals(capturar(p)))return true;
        }
        return false;
    }
    public void marcarGuardado(){for(JComponent p:observados)if(p.isShowing())bases.put(p,capturar(p));}
    private static List<Object> capturar(Component c){List<Object> datos=new ArrayList<>();agregar(c,datos);return datos;}
    private static void agregar(Component c,List<Object> datos){
        if(c instanceof JPasswordField p){char[] clave=p.getPassword();datos.add(Arrays.hashCode(clave));Arrays.fill(clave,'\0');return;}
        if(c instanceof JTextComponent t){datos.add(t.getText());return;}
        if(c instanceof JComboBox<?> cb){datos.add(Objects.toString(cb.getSelectedItem(),""));if(cb.isEditable())datos.add(Objects.toString(cb.getEditor().getItem(),""));return;}
        if(c instanceof JSpinner sp){datos.add(Objects.toString(sp.getValue(),""));return;}
        if(c instanceof JCheckBox cb){datos.add(cb.isSelected());return;}
        if(c instanceof JRadioButton rb){datos.add(rb.isSelected());return;}
        if(c instanceof JTable tabla){var m=tabla.getModel();datos.add(m.getRowCount());datos.add(m.getColumnCount());for(int r=0;r<m.getRowCount();r++)for(int col=0;col<m.getColumnCount();col++)datos.add(Objects.toString(m.getValueAt(r,col),""));if(tabla.isEditing()&&tabla.getEditorComponent()!=null)agregar(tabla.getEditorComponent(),datos);return;}
        if(c instanceof Container cont)for(Component hijo:cont.getComponents())agregar(hijo,datos);
    }
}
