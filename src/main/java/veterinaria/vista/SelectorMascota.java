package veterinaria.vista;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import veterinaria.controlador.MascotaControlador;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.Mascota;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;

final class SelectorMascota {

    private SelectorMascota() {
    }

    /** Una sola notificación para la carga completa, sin reconstruir columnas ni renderizadores. */
    private static final class ModeloResultados extends DefaultTableModel {
        ModeloResultados() {
            super(new String[]{"Mascota", "Especie", "Dueño", "DNI del dueño", "Castrado/a", "Estado"}, 0);
        }
        @Override public boolean isCellEditable(int fila, int columna) { return false; }
        void agregarResultados(List<Object[]> filas) {
            if (filas.isEmpty()) return;
            int inicio = getRowCount();
            for (Object[] fila : filas) dataVector.add(convertToVector(fila));
            fireTableRowsInserted(inicio, getRowCount()-1);
        }
    }

    static void abrir(Component origen, String busqueda, Consumer<Mascota> alSeleccionar) {
        abrir(origen, busqueda, m -> true, alSeleccionar);
    }

    static void abrir(Component origen, String busqueda, java.util.function.Predicate<Mascota> seleccionable, Consumer<Mascota> alSeleccionar) {
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(origen),
                "Buscar mascota", Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel contenido = new JPanel(new BorderLayout(0, 10));
        contenido.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 14, 12, 14));
        dialogo.setContentPane(contenido);

        JTextField filtro = new JTextField(busqueda);
        filtro.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT,
                "Nombre de la mascota, dueño o DNI");
        contenido.add(filtro, BorderLayout.NORTH);

        ModeloResultados modelo = new ModeloResultados();
        JTable tabla = new JTable(modelo);
        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowHeight(32);
        tabla.setFillsViewportHeight(true);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.setDefaultRenderer(Object.class, new veterinaria.vista.table.TableGradientCell());
        EstiloHibrido.tablaClientes(tabla, -1);
        int[] anchos = {140, 85, 210, 110, 100, 85};
        for(int i=0;i<anchos.length;i++) { var col=tabla.getColumnModel().getColumn(i); col.setPreferredWidth(anchos[i]); col.setCellRenderer(new veterinaria.vista.table.TableGradientCell(-1)); }
        tabla.getColumnModel().getColumn(4).setMinWidth(85);
        tabla.setPreferredScrollableViewportSize(new java.awt.Dimension(850, 330));
        JScrollPane vistaResultados = new JScrollPane(tabla,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        vistaResultados.setWheelScrollingEnabled(false);
        contenido.add(EstiloHibrido.tablaRedondeada(vistaResultados), BorderLayout.CENTER);
        PaginacionTablas paginas = new PaginacionTablas(tabla, filtro, 10,
                new int[]{0, 2, 3}, new int[]{0, 2, 3});
        paginas.activarBusquedaPorPrefijo();
        paginas.preservarRenderizadoresPersonalizados();
        var a=EstiloHibrido.envolverColumnaAjustada(tabla,0,filtro);
        var b=EstiloHibrido.envolverColumnaAjustada(tabla,2,filtro);
        var d=EstiloHibrido.envolverColumnaAjustada(tabla,3,filtro);
        paginas.activarFilasMultilinea(f->Math.max(a.applyAsInt(f),Math.max(b.applyAsInt(f),d.applyAsInt(f))));
        filtro.setLayout(new BorderLayout());
        filtro.add(paginas.getBotonLimpiar(), BorderLayout.EAST);

        JButton cancelar = new JButton("Cancelar");
        JButton seleccionar = new JButton("Seleccionar");
        EstiloHibrido.botonesSecundarios(cancelar);
        EstiloHibrido.botonesPrimarios(seleccionar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", cancelar);
        seleccionar.setEnabled(false);
        JPanel botones = new JPanel(new net.miginfocom.swing.MigLayout("insets 0", "[]8[]", "[]"));
        botones.setOpaque(false);
        botones.add(cancelar, "h 34px!");
        botones.add(seleccionar, "h 34px!");
        JPanel pie = new JPanel(new BorderLayout(8, 0));
        javax.swing.JLabel estado = new javax.swing.JLabel("Cargando mascotas…");
        pie.add(estado, BorderLayout.WEST);
        pie.add(paginas.getControles(), BorderLayout.CENTER);
        pie.add(botones, BorderLayout.EAST);
        contenido.add(pie, BorderLayout.SOUTH);

        List<Mascota> resultados = new java.util.ArrayList<>();
        cancelar.addActionListener(e -> dialogo.dispose());
        seleccionar.addActionListener(e -> {
            int fila = tabla.getSelectedRow();
            if (fila < 0) return;
            Mascota elegida = resultados.get(tabla.convertRowIndexToModel(fila));
            if (!seleccionable.test(elegida)) return;
            dialogo.dispose();
            alSeleccionar.accept(elegida);
        });
        tabla.getSelectionModel().addListSelectionListener(e -> {
            int fila = tabla.getSelectedRow();
            int indice = fila < 0 ? -1 : tabla.convertRowIndexToModel(fila);
            seleccionar.setEnabled(indice >= 0 && indice < resultados.size() && seleccionable.test(resultados.get(indice)));
        });
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && tabla.rowAtPoint(e.getPoint()) >= 0) {
                    seleccionar.doClick();
                }
            }
        });
        dialogo.getRootPane().setDefaultButton(seleccionar);
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),
                javax.swing.KeyStroke.getKeyStroke("ESCAPE"), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);

        new SwingWorker<List<Mascota>, Void>() {
            @Override
            protected List<Mascota> doInBackground() {
                return new MascotaControlador().buscarTodasLasMascotas();
            }

            @Override
            protected void done() {
                if (!dialogo.isDisplayable()) return;
                try {
                    List<Mascota> mascotas = get();
                    if (mascotas != null) resultados.addAll(mascotas);
                    List<Object[]> filas = new java.util.ArrayList<>(resultados.size());
                    for (Mascota mascota : resultados) {
                        Cliente cliente = mascota.getCliente();
                        var persona = cliente == null ? null : cliente.getPersona();
                        String duenio = persona == null ? "" :
                                (Objects.toString(persona.getNombre(), "") + " " + Objects.toString(persona.getApellido(), "")).trim();
                        filas.add(new Object[]{mascota.getNombre() + " (#" + mascota.getIdMascota() + ")",
                            mascota.getEspecie(), duenio, persona == null ? "" : persona.getDni(),
                            mascota.getCastrado()==null||mascota.getCastrado().isBlank()?"Sin registrar":mascota.getCastrado(),
                            mascota.isActivo() ? "Activa" : "Inactiva"});
                    }
                    modelo.agregarResultados(filas);
                    paginas.actualizar();
                    estado.setText(resultados.isEmpty() ? "No hay mascotas registradas." : "");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    estado.setText("Se interrumpió la búsqueda.");
                } catch (java.util.concurrent.ExecutionException ex) {
                    veterinaria.util.AppLog.warn(SelectorMascota.class, "No se pudieron cargar las mascotas", ex);
                    estado.setText("No se pudieron cargar las mascotas.");
                }
            }
        }.execute();
        dialogo.pack();
        paginas.activarTamanoAdaptable();
        java.awt.Rectangle area=EstiloHibrido.areaUtilDialogo(dialogo);
        dialogo.setSize(Math.min(Math.max(dialogo.getWidth(), 890),area.width-32),Math.min(dialogo.getHeight(),area.height-40));
        EstiloHibrido.centrarDialogo(dialogo);
        SwingUtilities.invokeLater(filtro::requestFocusInWindow);
        dialogo.setVisible(true);
    }

}
