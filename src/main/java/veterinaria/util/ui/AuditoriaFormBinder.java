package veterinaria.util.ui;

import com.toedter.calendar.JDateChooser;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import java.awt.Component;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

import veterinaria.controlador.UsuarioControlador;
import veterinaria.entidad.Auditoria;
import veterinaria.entidad.Usuario;
import veterinaria.entidad.util.UsuarioItem;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteService;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.servicio.AuditoriaService;
import veterinaria.vista.application.Application;
import veterinaria.vista.componentes.AuditoriaDetalleDialog;

public class AuditoriaFormBinder {

    private final AuditoriaService auditoriaService = new AuditoriaService();
    private final UsuarioControlador usuarioControlador = new UsuarioControlador();

    private final Component parent;
    private final JTable tableAuditoria;
    private final JComboBox<UsuarioItem> jcbUsuario;
    private final JComboBox<String> jcbAccion;
    private final JComboBox<String> jcbEntidad;
    private final JComboBox<String> resultado = new JComboBox<>(new String[]{"Todos","Correcto","Error"});
    private final javax.swing.JLabel cantidad = new javax.swing.JLabel("Consultando eventos…");
    private final boolean permisoImprimir;
    private final boolean permisoVer;
    private final boolean permisoImprimirLista;
    private record Consulta(List<Auditoria> eventos, veterinaria.persistencia.AuditoriaDAO.OpcionesFiltro opciones) {}
    private final JDateChooser jDateDesde;
    private final JDateChooser jDateHasta;
    private final JButton btnBuscar;
    private final JButton btnLimpiar;
    private final JButton btnVer;
    private final JButton btnImprimir;
    private final JButton btnImprimirLista;

    private final List<Auditoria> cache = new ArrayList<>();
    private final javax.swing.JTextField buscador;
    private veterinaria.util.PaginacionTablas paginacion;
    private boolean sincronizandoSeleccion;
    private javax.swing.SwingWorker<Consulta, Void> consultaActiva;

    public AuditoriaFormBinder(Component parent,
            JTable tableAuditoria,
            JComboBox<UsuarioItem> jcbUsuario,
            JComboBox<String> jcbAccion,
            JComboBox<String> jcbEntidad,
            JDateChooser jDateDesde,
            JDateChooser jDateHasta,
            JButton btnBuscar,
            JButton btnLimpiar,
            JButton btnVer,
            JButton btnImprimir,
            JButton btnImprimirLista,
            javax.swing.JTextField buscador) {
        this.parent = parent;
        this.tableAuditoria = tableAuditoria;
        this.jcbUsuario = jcbUsuario;
        this.jcbAccion = jcbAccion;
        this.jcbEntidad = jcbEntidad;
        this.jDateDesde = jDateDesde;
        this.jDateHasta = jDateHasta;
        this.btnBuscar = btnBuscar;
        this.btnLimpiar = btnLimpiar;
        this.btnVer = btnVer;
        this.btnImprimir = btnImprimir;
        this.btnImprimirLista = btnImprimirLista;
        this.buscador = buscador;
        this.permisoImprimir = btnImprimir.isEnabled();
        this.permisoVer = btnVer.isEnabled();
        this.permisoImprimirLista = btnImprimirLista.isEnabled();
    }

    public void init() {
        configurarTabla();
        paginacion = veterinaria.util.GestorTablas.paginar(tableAuditoria, buscador,
                new veterinaria.util.GestorTablas.Configuracion(
                        new int[]{1, 2, 3, 4, 5, 6, 7}, new int[]{1, 2, 3, 4, 5, 6, 7}, 10));
        paginacion.activarBusquedaPorPrefijo();
        paginacion.activarTamanoAdaptable();
        paginacion.activarFilasMultilinea(EstiloHibrido.envolverColumnaAjustada(tableAuditoria, 6, buscador));
        tableAuditoria.getColumnModel().getColumn(0).setCellRenderer(
                new veterinaria.vista.table.TableGradientCheckBoxRenderer());
        veterinaria.util.GestorTablas.instalarSeleccion(tableAuditoria, this::actualizarBotones);
        // Una nueva selección reemplaza la anterior, incluso al marcar el checkbox.
        tableAuditoria.getModel().addTableModelListener(e -> {
            if (sincronizandoSeleccion || e.getType() != javax.swing.event.TableModelEvent.UPDATE
                    || e.getColumn() != 0 || e.getFirstRow() < 0) return;
            int fila = e.getFirstRow();
            javax.swing.table.TableModel modelo = tableAuditoria.getModel();
            if (!Boolean.TRUE.equals(modelo.getValueAt(fila, 0))) return;
            sincronizandoSeleccion = true;
            try {
                for (int i = 0; i < modelo.getRowCount(); i++) {
                    if (i != fila && Boolean.TRUE.equals(modelo.getValueAt(i, 0))) {
                        modelo.setValueAt(Boolean.FALSE, i, 0);
                    }
                }
            } finally {
                sincronizandoSeleccion = false;
            }
            tableAuditoria.repaint();
            actualizarBotones();
        });
        cargarCombos();
        configurarEventos();

        Date hoy = new Date();
        jDateHasta.setDate(hoy);

        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTime(hoy);
        cal.add(java.util.Calendar.DAY_OF_MONTH, -7);
        jDateDesde.setDate(cal.getTime());

        btnVer.setEnabled(false);
        btnImprimir.setEnabled(false);

        buscar();
    }

    public javax.swing.JPanel getControlesPaginacion() {
        javax.swing.JPanel pie = new javax.swing.JPanel(new java.awt.BorderLayout(8,0));
        pie.setOpaque(false);
        pie.add(cantidad, java.awt.BorderLayout.WEST);
        paginacion.getControles().setOpaque(false);
        pie.add(paginacion.getControles(), java.awt.BorderLayout.CENTER);
        return pie;
    }
    public javax.swing.JComponent getSelectorUsuario() {
        return SelectorFiltroAuditoria.campo(jcbUsuario, "Usuario", UsuarioItem::getNombre);
    }
    public javax.swing.JComponent getSelectorAccion() {
        return SelectorFiltroAuditoria.campo(jcbAccion, "Acción", AuditoriaTextos::accion);
    }
    public javax.swing.JComponent getSelectorEntidad() {
        return SelectorFiltroAuditoria.campo(jcbEntidad, "Entidad", AuditoriaTextos::entidad);
    }
    public JComboBox<String> getFiltroResultado() { return resultado; }
    public javax.swing.JButton getBotonLimpiarBusqueda() { return paginacion.getBotonLimpiar(); }

    private void configurarTabla() {
        tableAuditoria.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableAuditoria.setModel(new DefaultTableModel(
                new Object[][]{},
                new String[]{"Seleccionar", "Fecha/Hora", "Usuario", "Acción", "Entidad", "Módulo", "Descripción", "Resultado"}
        ) {
            @Override
            public Class<?> getColumnClass(int col) { return col == 0 ? Boolean.class : String.class; }
            @Override
            public boolean isCellEditable(int row, int col) { return col == 0; }
        });
        // Distribuir el ancho disponible, sin dejar una franja vacía a la derecha.
        tableAuditoria.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_ALL_COLUMNS);
        int[] anchos = {85, 150, 105, 125, 105, 115, 340, 90};
        int[] minimos = {80, 135, 75, 80, 80, 75, 180, 70};
        for (int i = 0; i < anchos.length; i++) {
            javax.swing.table.TableColumn columna = tableAuditoria.getColumnModel().getColumn(i);
            columna.setMinWidth(minimos[i]);
            columna.setPreferredWidth(anchos[i]);
        }
        tableAuditoria.setFillsViewportHeight(true);
        tableAuditoria.getTableHeader().setResizingAllowed(true);
        tableAuditoria.setRowHeight(Math.max(27, tableAuditoria.getRowHeight()));
        tableAuditoria.getColumnModel().getColumn(0).setMaxWidth(90);
    }

    private void cargarCombos() {
        jcbUsuario.removeAllItems();
        jcbUsuario.addItem(new UsuarioItem(null, "Todos"));

        try {
            List<Usuario> usuarios = usuarioControlador.obtenerTodosLosUsuarios();
            if (usuarios != null) {
                for (Usuario u : usuarios) {
                    String nombre = u.getNombreUsuario();
                    jcbUsuario.addItem(new UsuarioItem(u.getIdUsuario(), nombre));
                }
            }
        } catch (Exception e) {
        }

        actualizarOpciones(new veterinaria.persistencia.AuditoriaDAO.OpcionesFiltro(List.of(),List.of()));
    }

    private void actualizarOpciones(veterinaria.persistencia.AuditoriaDAO.OpcionesFiltro opciones) {
        java.util.Set<String> acciones = new java.util.HashSet<>(AuditoriaTextos.accionesConocidas());
        acciones.addAll(opciones.acciones());
        java.util.Set<String> entidades = new java.util.HashSet<>(List.of("Auditoria","Cliente","Configuracion",
                "Consulta","Cuenta corriente","Formulario","Mascota","Producto","Proveedor","Reporte","Rubro","Sesión de caja",
                "Usuario","Visita","Caja","Hospitalizacion","Turno","Laboratorio","OrdenCompra","Respaldo"));
        entidades.addAll(opciones.entidades());
        cargarOpciones(jcbAccion,acciones,AuditoriaTextos::accion);
        cargarOpciones(jcbEntidad,entidades,AuditoriaTextos::entidad);
    }

    private void cargarOpciones(JComboBox<String> combo, java.util.Set<String> codigos,
            java.util.function.Function<String,String> etiqueta) {
        Object anterior = combo.getSelectedItem();
        java.text.Collator orden = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("es-AR"));
        java.util.List<String> lista = codigos.stream().filter(c -> c!=null && !c.isBlank() && !"Todas".equals(c))
                .sorted(java.util.Comparator.comparing(etiqueta,orden).thenComparing(java.util.Comparator.naturalOrder())).toList();
        combo.removeAllItems();
        combo.addItem("Todas");
        java.util.Map<String,String> unicos = new java.util.LinkedHashMap<>();
        for (String codigo : lista) unicos.putIfAbsent(etiqueta.apply(codigo),codigo);
        unicos.values().forEach(combo::addItem);
        if (anterior instanceof String previo && !"Todas".equals(previo)) {
            String equivalente=unicos.get(etiqueta.apply(previo));
            if(equivalente!=null) combo.setSelectedItem(equivalente);
        }
    }

    private List<String> equivalentes(String codigo, List<String> existentes, java.util.function.Function<String,String> etiqueta) {
        if (codigo==null) return List.of();
        String visible=etiqueta.apply(codigo);
        java.util.Set<String> codigos=new java.util.LinkedHashSet<>();
        codigos.add(codigo);
        for(String otro:existentes) if(otro!=null && visible.equals(etiqueta.apply(otro))) codigos.add(otro);
        return new ArrayList<>(codigos);
    }

    private void configurarEventos() {
        btnBuscar.addActionListener(e -> buscar());

        if (btnLimpiar != null) {
            btnLimpiar.addActionListener(e -> limpiarFiltros());
        }

        btnVer.addActionListener(e -> verDetalle());

        btnImprimir.addActionListener(e -> imprimirSeleccionado());

        btnImprimirLista.addActionListener(e -> imprimirLista());


    }

    private void buscar() {
        Date desde = jDateDesde.getDate();
        Date hasta = jDateHasta.getDate();

        UsuarioItem uItem = (UsuarioItem) jcbUsuario.getSelectedItem();
        Integer usuarioId = (uItem != null ? uItem.getIdUsuario() : null);

        String accion = (String) jcbAccion.getSelectedItem();
        if ("Todas".equalsIgnoreCase(accion)) {
            accion = null;
        }

        String entidad = (String) jcbEntidad.getSelectedItem();
        if ("Todas".equalsIgnoreCase(entidad)) {
            entidad = null;
        }

        if (desde != null && hasta != null && desde.after(hasta)
                && !desde.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().equals(hasta.toInstant().atZone(ZoneId.systemDefault()).toLocalDate())) {
            JOptionPane.showMessageDialog(parent, "La fecha Desde no puede ser posterior a Hasta.", "Auditoría", JOptionPane.WARNING_MESSAGE);
            return;
        }
        final String resultadoFiltro = resultado.getSelectedIndex()==1 ? "OK" : resultado.getSelectedIndex()==2 ? "ERROR" : null;
        // Evita consultas a MySQL en el hilo de eventos de Swing.
        if (consultaActiva != null && !consultaActiva.isDone()) consultaActiva.cancel(true);
        final Date fechaDesde = desde, fechaHasta = hasta;
        final Integer idUsuario = usuarioId;
        final String accionFiltro = accion, entidadFiltro = entidad;
        btnBuscar.setEnabled(false);
        btnLimpiar.setEnabled(false);
        cantidad.setText("Consultando eventos…");
        btnVer.setEnabled(false);
        btnImprimir.setEnabled(false);
        btnImprimirLista.setEnabled(false);
        consultaActiva = new javax.swing.SwingWorker<Consulta, Void>() {
            @Override protected Consulta doInBackground() {
                var opciones = auditoriaService.opcionesFiltro();
                return new Consulta(auditoriaService.buscarCodigos(fechaDesde, fechaHasta, idUsuario,
                        equivalentes(accionFiltro,opciones.acciones(),AuditoriaTextos::accion),
                        equivalentes(entidadFiltro,opciones.entidades(),AuditoriaTextos::entidad), resultadoFiltro), opciones);
            }
            @Override protected void done() {
                if (consultaActiva != this) return;
                btnBuscar.setEnabled(true);
                btnLimpiar.setEnabled(true);
                if (isCancelled()) return;
                try {
                    Consulta consulta = get();
                    actualizarOpciones(consulta.opciones());
                    cargarResultados(consulta.eventos());
                } catch (Exception ex) {
                    cantidad.setText("No se pudo actualizar la consulta");
                    JOptionPane.showMessageDialog(parent, "Error al consultar auditoría: " + ex.getMessage(),
                            "Auditoría", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        consultaActiva.execute();
    }

    private void cargarResultados(List<Auditoria> lista) {
        cache.clear();
        if (lista != null) {
            cache.addAll(lista);
        }

        DefaultTableModel model = (DefaultTableModel) tableAuditoria.getModel();
        model.setRowCount(0);

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

        for (Auditoria a : cache) {
            String fecha = "";
            if (a.getFechaHora() != null) {

                fecha = a.getFechaHora().format(fmt);
            }
            String user = AuditoriaTextos.usuario(a);

            model.addRow(new Object[]{
                Boolean.FALSE,
                fecha,
                user,
                AuditoriaTextos.accion(a.getAccion()),
                AuditoriaTextos.entidad(a.getEntidad()),
                AuditoriaTextos.modulo(a.getModulo()),
                AuditoriaTextos.descripcion(a.getDescripcion()),
                AuditoriaTextos.resultado(a.getResultado())
            });
        }

        paginacion.actualizar();
        cantidad.setText(cache.size() + (cache.size()==1 ? " evento encontrado" : " eventos encontrados"));
        actualizarBotones();
    }

    private void limpiarFiltros() {
        Date hoy = new Date();
        jDateHasta.setDate(hoy);

        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTime(hoy);
        cal.add(java.util.Calendar.DAY_OF_MONTH, -7);
        jDateDesde.setDate(cal.getTime());

        if (jcbUsuario.getItemCount() > 0) {
            jcbUsuario.setSelectedIndex(0);
        }
        if (jcbAccion.getItemCount() > 0) {
            jcbAccion.setSelectedIndex(0);
        }
        if (jcbEntidad.getItemCount() > 0) {
            jcbEntidad.setSelectedIndex(0);
        }

        resultado.setSelectedIndex(0);
        buscador.setText("");
        veterinaria.util.GestorSeleccionTabla.limpiar(tableAuditoria);
        btnVer.setEnabled(false);
        btnImprimir.setEnabled(false);

        buscar();
    }

    private void marcarUnico(int fila) {
        for (int i = 0; i < tableAuditoria.getModel().getRowCount(); i++) {
            if (i != fila && Boolean.TRUE.equals(tableAuditoria.getModel().getValueAt(i, 0)))
                tableAuditoria.getModel().setValueAt(false, i, 0);
        }
    }

    private void actualizarBotones() {
        boolean seleccionado = getSeleccionado() != null;
        boolean disponible = consultaActiva == null || consultaActiva.isDone();
        btnVer.setEnabled(disponible && permisoVer && seleccionado);
        btnImprimir.setEnabled(disponible && permisoImprimir && seleccionado);
        btnImprimirLista.setEnabled(disponible && permisoImprimirLista && !cache.isEmpty());
    }

    private Auditoria getSeleccionado() {
        for (int i = 0; i < tableAuditoria.getModel().getRowCount() && i < cache.size(); i++) {
            if (Boolean.TRUE.equals(tableAuditoria.getModel().getValueAt(i, 0))
                    && tableAuditoria.convertRowIndexToView(i) >= 0) return cache.get(i);
        }
        return null;
    }

    private void verDetalle() {
        Auditoria a = getSeleccionado();
        if (a == null) {
            return;
        }
        new AuditoriaDetalleDialog(getFrame(), a).setVisible(true);
    }

    private void imprimirSeleccionado() {
        Auditoria a = getSeleccionado();
        if (a == null) {
            JOptionPane.showMessageDialog(parent, "Seleccione un evento para imprimir.", "Auditoría", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // 1. Armamos los parámetros para el reporte
        ReporteRequest req = new ReporteRequest()
                .put("auditoria", a)
                .put("emisor", Application.getNombreApellidoUsuarioLogeado());

        // 2. 🚀 MANDAMOS AL EJECUTOR: Corre en segundo plano y muestra la barra animada
        veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(parent,
                "Configurar informe de evento de auditoría", ReporteTipo.AUDITORIA_EVENTO, req);

        // 3. Registramos la acción (esto corre rápido en el hilo principal sin congelar nada)
        try {
            new AuditoriaService().registrar("PRINT", "Auditoria", a.getIdAuditoria(), "FormAuditoria", "Impresión de evento de auditoría", AuditoriaService.RESULT_OK, null, null, null);
        } catch (Exception ex) {
            ex.printStackTrace(); // Si falla el log de auditoría, se imprime en consola para no molestar al usuario
        }
    }

    private void imprimirLista() {
        if (cache.isEmpty()) {
            JOptionPane.showMessageDialog(parent, "No hay eventos para imprimir.", "Auditoría", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        String filtros = construirResumenFiltros();

        // 1. Armamos los parámetros tal cual los tenías
        ReporteRequest req = new ReporteRequest()
                .put("tabla", tableAuditoria)
                .put("emisor", Application.getNombreApellidoUsuarioLogeado())
                .put("filtros", filtros);

        // 2. 🚀 MANDAMOS AL EJECUTOR: Sin "new", con Singleton de fondo y barra de progreso
        veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(parent,
                "Configurar informe de auditoría", ReporteTipo.AUDITORIA_LISTADO, req);

        // 3. Registramos la acción en el log local
        try {
            new AuditoriaService().registrar("PRINT", "Auditoria", null, "FormAuditoria", "Impresión de listado de auditoría", AuditoriaService.RESULT_OK, null, null, null);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private JFrame getFrame() {
        java.awt.Window w = SwingUtilities.getWindowAncestor(parent);
        return (w instanceof JFrame) ? (JFrame) w : null;
    }

    private String construirResumenFiltros() {
        List<String> parts = new ArrayList<>();

        if (jDateDesde.getDate() != null) {
            parts.add("Desde=" + new java.text.SimpleDateFormat("yyyy-MM-dd").format(jDateDesde.getDate()));
        }
        if (jDateHasta.getDate() != null) {
            parts.add("Hasta=" + new java.text.SimpleDateFormat("yyyy-MM-dd").format(jDateHasta.getDate()));
        }

        UsuarioItem uItem = (UsuarioItem) jcbUsuario.getSelectedItem();
        if (uItem != null && uItem.getIdUsuario() != null) {
            parts.add("Usuario=" + uItem.getNombre());
        }

        String acc = (String) jcbAccion.getSelectedItem();
        if (acc != null && !"Todas".equalsIgnoreCase(acc)) {
            parts.add("Acción=" + AuditoriaTextos.accion(acc));
        }

        String ent = (String) jcbEntidad.getSelectedItem();
        if (ent != null && !"Todas".equalsIgnoreCase(ent)) {
            parts.add("Entidad=" + AuditoriaTextos.entidad(ent));
        }

        if (resultado.getSelectedIndex() > 0) parts.add("Resultado=" + resultado.getSelectedItem());
        return String.join(" | ", parts);
    }
}
