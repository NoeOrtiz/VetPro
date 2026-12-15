package veterinaria.util.ui;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.Cliente;
import veterinaria.util.PaginacionTablas;
import veterinaria.vista.table.TableGradientCell;

public final class BusquedaClienteTurno {
    private BusquedaClienteTurno(){}
    public static Cliente elegir(JComponent padre,String inicial,Supplier<List<Cliente>> cargar){
        JDialog d=new JDialog(SwingUtilities.getWindowAncestor(padre),"Buscar cliente",Dialog.ModalityType.APPLICATION_MODAL);
        JPanel contenido=new JPanel(new MigLayout("insets 14,fill,wrap","[grow,fill]","[][grow][]"));
        JTextField filtro=new JTextField();filtro.putClientProperty("JTextField.placeholderText","Nombre, apellido o DNI");contenido.add(filtro,"h 34!");
        DefaultTableModel modelo=new DefaultTableModel(new String[]{"Nombre","Apellido","DNI","Teléfono"},0){public boolean isCellEditable(int f,int c){return false;}};
        JTable tabla=new JTable(modelo);tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);tabla.setDefaultRenderer(Object.class,new TableGradientCell(-1));EstiloHibrido.tablaClientes(tabla,-1);tabla.setRowHeight(34);
        JScrollPane scroll=new JScrollPane(tabla);scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        contenido.add(EstiloHibrido.tablaRedondeada(scroll),"w 700:700:850,h 310:310:420,grow");
        PaginacionTablas paginas=new PaginacionTablas(tabla,filtro,8,0,1,2);paginas.activarBusquedaPorPrefijo();paginas.preservarRenderizadoresPersonalizados();
        filtro.setLayout(new BorderLayout());filtro.add(paginas.getBotonLimpiar(),BorderLayout.EAST);
        JLabel estado=new JLabel("Cargando clientes...");
        JButton cancelar=new JButton("Cancelar"),seleccionar=new JButton("Seleccionar");EstiloHibrido.botonesSecundarios(cancelar);EstiloHibrido.botonesPrimarios(seleccionar);EstiloHibrido.alturaAcciones(cancelar,seleccionar);
        cancelar.setPreferredSize(new Dimension(120,34));seleccionar.setPreferredSize(new Dimension(130,34));seleccionar.setEnabled(false);
        JPanel pie=new JPanel(new MigLayout("insets 0,fillx","[grow][][grow][][]"));pie.add(estado);pie.add(paginas.getControles());pie.add(new JLabel());pie.add(cancelar);pie.add(seleccionar);contenido.add(pie);
        List<Cliente> resultados=new ArrayList<>();Cliente[] elegido={null};
        tabla.getSelectionModel().addListSelectionListener(e->seleccionar.setEnabled(tabla.getSelectedRow()>=0));
        cancelar.addActionListener(e->d.dispose());seleccionar.addActionListener(e->{int fila=tabla.getSelectedRow();if(fila>=0){elegido[0]=resultados.get(tabla.convertRowIndexToModel(fila));d.dispose();}});
        tabla.addMouseListener(new java.awt.event.MouseAdapter(){public void mouseClicked(java.awt.event.MouseEvent e){if(e.getClickCount()==2&&tabla.rowAtPoint(e.getPoint())>=0)seleccionar.doClick();}});
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);d.setContentPane(contenido);d.getRootPane().setDefaultButton(seleccionar);
        d.getRootPane().registerKeyboardAction(e->d.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.pack();d.setLocationRelativeTo(padre);
        new SwingWorker<List<Cliente>,Void>(){
            protected List<Cliente> doInBackground(){return cargar.get();}
            protected void done(){if(!d.isDisplayable())return;try{
                List<Cliente> datos=get();if(datos!=null)for(Cliente c:datos){if(c==null||!c.isActivo()||c.getPersona()==null)continue;var p=c.getPersona();resultados.add(c);modelo.addRow(new Object[]{p.getNombre(),p.getApellido(),p.getDni(),p.getTelefono()});}
                estado.setText(resultados.isEmpty()?"No hay clientes disponibles.":"");paginas.actualizar();filtro.setText(Objects.toString(inicial,""));filtro.requestFocusInWindow();
            }catch(InterruptedException e){Thread.currentThread().interrupt();}catch(java.util.concurrent.ExecutionException e){estado.setText("No se pudieron cargar los clientes.");}}
        }.execute();d.setVisible(true);return elegido[0];
    }
}
