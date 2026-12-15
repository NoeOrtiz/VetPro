
package veterinaria.vista;

import veterinaria.util.ui.TableLayoutSupport;
import veterinaria.util.ui.EstiloHibrido;
import java.awt.Component;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import javax.swing.*;
import net.miginfocom.swing.MigLayout;
import veterinaria.util.PaginacionTablas;
import veterinaria.vista.table.TableGradientCell;
import veterinaria.vista.table.TableGradientCheckBoxRenderer;
import java.awt.event.ItemEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import javax.swing.JOptionPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.RowFilter;
import javax.swing.SpinnerDateModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import veterinaria.controlador.MascotaControlador;
import veterinaria.controlador.ProcedimientoControlador;
import veterinaria.controlador.HospitalizacionControlador;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.Hospitalizacion;
import veterinaria.entidad.Mascota;
import veterinaria.entidad.Procedimiento;
import veterinaria.entidad.Rol;
import veterinaria.util.ManejoTablas;
import veterinaria.util.SesionUsuario;
import veterinaria.util.UtilidadesTabla;
import veterinaria.util.Validaciones;
import veterinaria.vista.application.Application;
import veterinaria.util.AppLog;
import veterinaria.util.PermisoUI;
import veterinaria.util.ui.HistoriaEventoAbrible;
import veterinaria.util.enums.EstadoProcedimiento;
import veterinaria.persistencia.UsuarioDAO;
import veterinaria.entidad.Usuario;
import javax.swing.DefaultComboBoxModel;

public class FormProcedimientos extends javax.swing.JPanel implements HistoriaEventoAbrible, veterinaria.util.ui.ConfiguracionEditable {
    private final veterinaria.util.ui.ProteccionBorrador proteccionBorrador=new veterinaria.util.ui.ProteccionBorrador();
    @Override public void iniciarSeguimientoBorrador(){proteccionBorrador.observar(jpRegistrarProcedimientos);}
    @Override public boolean confirmarSalidaBorrador(){return !proteccionBorrador.hayCambios()||veterinaria.util.ui.ConfiguracionEditable.confirmar(this);}


    private List<Map.Entry<Integer, String>> listaVisitaMascota = new ArrayList<>();
    private List<Map.Entry<Integer, Cliente>> listaClienteMascota = new ArrayList<>();
    private final Validaciones validar = new Validaciones();
    private final MascotaControlador mascotaControlador = new MascotaControlador();
    private Mascota mascotaSeleccionada;
    private Procedimiento procedimiento = new Procedimiento();
    private final ProcedimientoControlador procedimientoControlador = new ProcedimientoControlador();
    private final HospitalizacionControlador hospitalizacionControlador = new HospitalizacionControlador();
    private Hospitalizacion hospitalizacionActivaSeleccionada;
    private ManejoTablas operarTablas = new ManejoTablas();
    private SesionUsuario sesion = Application.getSesionUsuario();
    private Rol rol = sesion.getRol();

    // DAO para combos de usuarios (veterinarios)
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

    private static final String PROCEDIMIENTO_CASTRACION = "Castración";
    private static final String PROCEDIMIENTO_VACUNACION = "Vacunación";
    private static final String LABEL_CIRUJANO = "Cirujano:";
    private static final String LABEL_VETERINARIO = "Veterinario:";
    private static final String ITEM_SELECCIONAR_CIRUJANO = "Seleccionar Cirujano";
    private static final String ITEM_SELECCIONAR_VETERINARIO = "Seleccionar Veterinario";

    /**
     * Indica si el formulario está en modo edición (vs. alta).
     * En edición se restringen campos editables.
     */
    private boolean modoEdicion = false;
    private PaginacionTablas paginas;
    private final JTextField pacienteVisible = new JTextField();
    private final JLabel resumenPaciente = new JLabel();
    private final JButton buscarMascota = new JButton("Buscar mascota"), quitarMascota = new JButton("Quitar selección"),
            limpiarBusqueda = new JButton("Limpiar"), verFicha = new JButton("Ver ficha");
    private final JComboBox<String> filtroEstado = new JComboBox<>();
    private final JButton imprimirCirugias = new JButton("Imprimir cirugías de hoy");
    private JPanel campoMotivo, campoAnestesia, campoCancelacion;
    private final JTextField estadoProgramacion=new JTextField("Pendiente");
    private final JButton btnDerivar=new JButton("Derivar a observación");
    private final java.util.Map<Integer,Procedimiento> registrosProcedimientos=new java.util.HashMap<>();
    private java.util.List<veterinaria.servicio.CatalogoProcedimientosService.Tipo> catalogo=java.util.List.of();
    private final JLabel duracionVisible=new JLabel(" ");
    private final JButton btnAvanzarProcedimiento=new JButton("Registrar ingreso"), btnAltaProcedimiento=new JButton("Dar alta médica"),
        btnCancelarProcedimiento=new JButton("Cancelar procedimiento"), btnImprimirFicha=new JButton("Imprimir ficha");
    private final java.util.Map<String,veterinaria.entidad.ProfesionalExterno> anestesiologosExternos=new java.util.LinkedHashMap<>();
    private final JTextField horarioVisible=new JTextField();
    private final JButton elegirHorario=new JButton("Elegir horario");
    private veterinaria.entidad.AgendaSlot horarioSeleccionado;
    private boolean cargandoHorario;
    private final veterinaria.servicio.AgendaSlotService agendaProcedimientos=new veterinaria.servicio.AgendaSlotService();
    private final veterinaria.servicio.ConfiguracionService configAgenda=new veterinaria.servicio.ConfiguracionService();

    public FormProcedimientos() {
        initComponents();
        configurarPresentacion();
        PermisoUI.aplicar(this);
        initListeners();
        jpRegistrarProcedimientos.setVisible(false);
        jpBotones.setVisible(false);
        cargarCombosBoxs();
        cargarCatalogo();
        cargarComboUsuarioAtiendeSegunProcedimiento();
        cargarEstadosProcedimiento();
        configurarSpinnerHora(null);
        cargarProcedimientosEnTabla();

        lbObservacion.setText("Motivo de cancelación: *");
        // Observaciones solo visible cuando el estado sea CANCELADO
        jcbObservaciones.setEnabled(false);
        jcbObservaciones.setVisible(false);
        lbObservacion.setVisible(false);

        // Ajusta el ancho de las columnas basado en el texto de los encabezados
        aplicarFiltroEstado();
        actualizarAcciones();

        /*List<Integer> indicesColumnasConTooltip = Arrays.asList(3, 4, 5, 6, 7, 8, 9); // Agrega más índices si es necesario
        operarTablas.mouseTooltipText(tableProcedimientos, indicesColumnasConTooltip);*/
    }

    /**
     * Abre un procedimiento puntual desde Historia Clínica (modo lectura).
     */
    @Override
    public void abrirDetallePorId(Integer refId) {
        if(refId!=null) mostrarFicha(refId);
    }

    private Integer buscarFilaPorId(Integer idProcedimiento) {
        try {
            for (int viewRow = 0; viewRow < tableProcedimientos.getRowCount(); viewRow++) {
                int modelRow = tableProcedimientos.convertRowIndexToModel(viewRow);
                Object val = tableProcedimientos.getModel().getValueAt(modelRow, 1);
                if (val != null && idProcedimiento.toString().equals(val.toString())) {
                    return viewRow;
                }
            }
        } catch (Exception ignore) {
        }
        return null;
    }

    private void bloquearLecturaFormulario() {
        try {
            txtDueño.setEnabled(false);
            jcbPaciente.setEnabled(false);
            jdcFechaDeIngreso.setEnabled(false);
            spinnerHora.setEnabled(false);
            jcbUsuarioAtiende.setEnabled(false);
            jcbProcedimiento.setEnabled(false);
            jcbObservaciones.setEditable(false);
            jcbObservaciones.setEnabled(false);
        } catch (Exception ignore) {
        }
    }

    private void cargarEstadosProcedimiento() {
        try {
            jcbEstado.removeAllItems();
            for (EstadoProcedimiento e : EstadoProcedimiento.values()) {
                jcbEstado.addItem(e.toString());
            }
            jcbEstado.setSelectedItem(EstadoProcedimiento.SELECCIONAR_ESTADO.toString());
        } catch (Exception ignore) {
        }
    }

    private EstadoProcedimiento getEstadoSeleccionado() {
        Object sel = jcbEstado.getSelectedItem();
        if (sel == null) {
            return null;
        }
        return EstadoProcedimiento.fromEtiqueta(sel.toString());
    }

    private void setEstadoSeleccionadoFromString(String estadoBD) {
        try {
            EstadoProcedimiento e = EstadoProcedimiento.fromEtiqueta(estadoBD);
            if (e == null) {
                jcbEstado.setSelectedItem(EstadoProcedimiento.SELECCIONAR_ESTADO.toString());
                return;
            }
            jcbEstado.setSelectedItem(e.toString());
        } catch (Exception ignore) {
        }
    }

    /**
     * Aplica la regla de edición: al EDITAR solo se permite editar
     * Veterinario, Anestesiólogo y Estado.
     */
    private void aplicarModoFormulario() {
        try {
            if (!modoEdicion) {
                // Alta: todo habilitado
                txtDueño.setEnabled(false); // dueño siempre readonly
                jcbPaciente.setEnabled(true);
                jdcFechaDeIngreso.setEnabled(true);
                spinnerHora.setEnabled(true);
                jcbProcedimiento.setEnabled(true);
                jcbUsuarioAtiende.setEnabled(true);
                jcbEstado.setEnabled(false);
                buscarMascota.setEnabled(true);quitarMascota.setEnabled(mascotaSeleccionada!=null);
                actualizarVisibilidadCamposPorProcedimiento((String) jcbProcedimiento.getSelectedItem());
                return;
            }

            // Edición: restringir
            txtDueño.setEnabled(false);
            jcbPaciente.setEnabled(false);
            boolean pendiente = EstadoProcedimiento.PENDIENTE == EstadoProcedimiento.fromEtiqueta(procedimiento.getEstado());
            jdcFechaDeIngreso.setEnabled(pendiente);
            spinnerHora.setEnabled(pendiente);
            jcbProcedimiento.setEnabled(false);
            buscarMascota.setEnabled(false);quitarMascota.setEnabled(false);

            jcbUsuarioAtiende.setEnabled(pendiente);
            jcbEstado.setEnabled(false);
            actualizarVisibilidadCamposPorProcedimiento((String) jcbProcedimiento.getSelectedItem());
        } catch (Exception ignore) {
        }
    }

    private void cargarCombosBoxs() {
        // Limpia listas para evitar duplicados si se vuelve a invocar
        listaVisitaMascota.clear();
        listaClienteMascota.clear();

        List<Mascota> mascotas = mascotaControlador.buscarTodasLasMascotas();

        // Combo principal (formulario)
        jcbPaciente.removeAllItems();
        jcbPaciente.addItem("Seleccionar Mascota");

        // Combo filtro (header)
        jcbPacienteFiltro.removeAllItems();
        jcbPacienteFiltro.addItem("Seleccionar Paciente");

        for (Mascota mascota : mascotas) {
            Integer idMascota = mascota.getIdMascota();
            String nombreMascota = mascota.getNombre();
            Cliente cargaCliente = mascota.getCliente();
            listaVisitaMascota.add(new AbstractMap.SimpleEntry<>(idMascota, nombreMascota));
            listaClienteMascota.add(new AbstractMap.SimpleEntry<>(idMascota, cargaCliente));
        }

        for (Map.Entry<Integer, String> entry : listaVisitaMascota) {
            jcbPaciente.addItem(entry.getValue());
            jcbPacienteFiltro.addItem(entry.getValue());
        }
    }

    /**
     * Carga dinámicamente el combo/lbl de usuario que atiende según el procedimiento.
     *
     * - Castración: selecciona un profesional veterinario activo como cirujano.
     * - Vacunación: muestra Veterinario y carga los veterinarios del sistema.
     * - Sin selección: deja el combo vacío con etiqueta genérica.
     */
    private void cargarComboUsuarioAtiendeSegunProcedimiento() {
        actualizarUsuarioAtiendePorProcedimiento((String) jcbProcedimiento.getSelectedItem(), null);
        actualizarVisibilidadCamposPorProcedimiento((String) jcbProcedimiento.getSelectedItem());
    }

    private void cargarCatalogo(){
        catalogo=veterinaria.servicio.CatalogoProcedimientosService.listar();
        DefaultComboBoxModel<String> modelo=new DefaultComboBoxModel<>();
        modelo.addElement("Seleccionar procedimiento");
        for(var t:catalogo)if(t.activo())modelo.addElement(t.nombre());
        jcbProcedimiento.setModel(modelo);
    }
    private veterinaria.servicio.CatalogoProcedimientosService.Tipo tipo(String nombre){
        return catalogo.stream().filter(t->t.nombre().equalsIgnoreCase(java.util.Objects.toString(nombre,""))).findFirst().orElse(null);
    }
    private boolean esProcedimientoCastracion(String nombre) {
        if(modoEdicion&&procedimiento!=null&&procedimiento.getIdProcedimiento()!=null&&java.util.Objects.equals(procedimiento.getProcedimiento(),nombre))return procedimiento.esQuirurgico();
        var t=tipo(nombre);return t!=null?t.quirurgico():"Castración".equalsIgnoreCase(nombre);
    }
    private boolean necesitaAnestesia(String nombre){
        if(modoEdicion&&procedimiento!=null&&procedimiento.getIdProcedimiento()!=null&&java.util.Objects.equals(procedimiento.getProcedimiento(),nombre))return procedimiento.necesitaAnestesia();
        var t=tipo(nombre);return t!=null?t.anestesia():"Castración".equalsIgnoreCase(nombre);
    }
    private int duracionEstimada(){
        if(modoEdicion&&procedimiento!=null&&procedimiento.getDuracionEstimadaMin()!=null)return procedimiento.getDuracionEstimadaMin();
        var t=tipo((String)jcbProcedimiento.getSelectedItem());return t==null?0:t.minutos();
    }
    private void actualizarVisibilidadCamposPorProcedimiento(String nombre) {
        boolean cirugia=esProcedimientoCastracion(nombre),anestesia=necesitaAnestesia(nombre);
        lbMotivo.setVisible(cirugia);jcbMotivo.setVisible(cirugia);
        lbAnestesiologo.setVisible(anestesia);jcbAnestesiologo.setVisible(anestesia);
        jcbMotivo.setEnabled(cirugia);jcbAnestesiologo.setEnabled(anestesia);
        if(campoMotivo!=null)campoMotivo.setVisible(cirugia);
        if(campoAnestesia!=null)campoAnestesia.setVisible(anestesia);
        if(!cirugia && jcbMotivo.getItemCount()>0)jcbMotivo.setSelectedIndex(0);
        if(!anestesia && jcbAnestesiologo.getItemCount()>0)jcbAnestesiologo.setSelectedIndex(0);
        duracionVisible.setText(duracionEstimada()>0?"Duración estimada: "+duracionEstimada()+" min.":" ");
        revalidate();repaint();
    }

    private void actualizarUsuarioAtiendePorProcedimiento(String procedimientoSeleccionado, String valorSeleccionado) {
        boolean cirugia=esProcedimientoCastracion(procedimientoSeleccionado);
        boolean elegido=procedimientoSeleccionado!=null && !procedimientoSeleccionado.toLowerCase(java.util.Locale.ROOT).startsWith("seleccionar");
        lbUsuarioAtiende.setText(cirugia?"Cirujano: *":"Profesional responsable: *");
        lbUsuarioAtiende.setVisible(true);
        lbUsuarioAtiende.setEnabled(true);
        DefaultComboBoxModel<String> model=new DefaultComboBoxModel<>();
        model.addElement(cirugia?"Seleccionar cirujano":"Seleccionar veterinario");
        if(elegido) {
            for(Usuario u:usuarioDAO.obtenerUsuariosVeterinarios()) {
                String nombre=nombreVisibleUsuario(u);
                if(valorSeleccionado!=null && veterinaria.persistencia.ProcedimientoDAO.coincideProfesional(u,valorSeleccionado)) nombre=valorSeleccionado;
                if(nombre!=null && !nombre.isBlank() && !existeEnModelo(model,nombre))model.addElement(nombre);
            }
        }
        // Conservar el profesional histórico al consultar o cerrar un episodio existente.
        if(valorSeleccionado!=null && !valorSeleccionado.isBlank() && !existeEnModelo(model,valorSeleccionado))model.addElement(valorSeleccionado);
        jcbUsuarioAtiende.setModel(model);
        jcbUsuarioAtiende.setSelectedItem(valorSeleccionado!=null && existeEnModelo(model,valorSeleccionado)?valorSeleccionado:model.getElementAt(0));
        cargarAnestesiologos(null);
    }

    private void cargarAnestesiologos(String historico) {
        anestesiologosExternos.clear();
        DefaultComboBoxModel<String> model=new DefaultComboBoxModel<>();
        model.addElement("Seleccionar anestesiólogo");
        String seleccionado=null;
        var actual=modoEdicion && procedimiento!=null && historico!=null?procedimiento.getAnestesiologoExterno():null;
        for(var externo:new veterinaria.controlador.ProfesionalExternoControlador().listarAnestesiologos()) {
            String texto=veterinaria.servicio.TratamientoProfesionalService.nombreExterno(externo)+" — Matr. "+externo.getMatricula()+" (#"+externo.getIdProfesionalExterno()+")";
            anestesiologosExternos.put(texto,externo);model.addElement(texto);
            if(actual!=null && java.util.Objects.equals(actual.getIdProfesionalExterno(),externo.getIdProfesionalExterno())) seleccionado=texto;
        }
        // No asociar automáticamente un nombre legado con una persona nueva.
        if(seleccionado==null && historico!=null && !historico.isBlank()) {
            seleccionado=historico+" (registro histórico)";
            if(actual!=null)anestesiologosExternos.put(seleccionado,actual);
            model.addElement(seleccionado);
        }
        jcbAnestesiologo.setModel(model);
        jcbAnestesiologo.setSelectedItem(seleccionado==null?model.getElementAt(0):seleccionado);
        jcbAnestesiologo.setToolTipText(anestesiologosExternos.isEmpty()?"Configuración → Profesionales externos: registrar un anestesiólogo activo.":null);
    }

    private boolean existeEnModelo(DefaultComboBoxModel<String> model, String valor) {
        if (model == null || valor == null) {
            return false;
        }
        String buscado = valor.trim();
        for (int i = 0; i < model.getSize(); i++) {
            Object item = model.getElementAt(i);
            if (item != null && buscado.equalsIgnoreCase(item.toString().trim())) {
                return true;
            }
        }
        return false;
    }

    private String nombreVisibleUsuario(Usuario u) {
        if (u == null) {
            return null;
        }
        String nombre = "";
        try {
            if (u.getPersona() != null) {
                String a = u.getPersona().getApellido();
                String n = u.getPersona().getNombre();
                nombre = ((n != null ? n : "") + " " + (a != null ? a : "")).trim();
            }
        } catch (Exception ignore) {
        }
        if (nombre == null || nombre.trim().isEmpty()) {
            nombre = (u.getNombreUsuario() != null) ? u.getNombreUsuario() : (u.getIdUsuario() != null ? ("Veterinario #" + u.getIdUsuario()) : "Veterinario");
        }
        return veterinaria.servicio.TratamientoProfesionalService.nombreInterno(u,nombre);
    }

    private void enPacienteSeleccionado() {
        String pacienteSelec = (String) jcbPaciente.getSelectedItem();

        if (pacienteSelec == null || "Seleccionar Mascota".equals(pacienteSelec)) {
            mascotaSeleccionada = null;
            hospitalizacionActivaSeleccionada = null;
            txtDueño.setText("");
            lbRegistarIngresos.setText("Registrar Procedimientos:");
            jcbPaciente.setToolTipText(null);
            return;
        }

        for (Map.Entry<Integer, String> entry : listaVisitaMascota) {
            if (entry.getValue().equals(pacienteSelec)) {
                mascotaSeleccionada = mascotaControlador.buscarMascotaPorId(entry.getKey());
                String cliente = mascotaSeleccionada.getCliente().getPersona().getNombre() + " "
                        + mascotaSeleccionada.getCliente().getPersona().getApellido();
                txtDueño.setText(cliente);

                // Detectar hospitalización activa (si existe) para la mascota seleccionada
                hospitalizacionActivaSeleccionada = hospitalizacionControlador.buscarHospitalizacionActivaPorMascota(mascotaSeleccionada.getIdMascota());

                // Indicador simple (clínica chica): actualizar textos/tooltip sin tocar layout
                if (hospitalizacionActivaSeleccionada != null) {
                    lbRegistarIngresos.setText("Registrar Procedimientos: (Hospitalizado)");
                    jcbPaciente.setToolTipText("Hospitalizado: se vinculará automáticamente a la internación activa.");
                } else {
                    lbRegistarIngresos.setText("Registrar Procedimientos: (Ambulatorio)");
                    jcbPaciente.setToolTipText("Ambulatorio: se guardará sin hospitalización.");
                }
                break;
            }
        }
    }

    private void limpiarCamposFormulario() {
        jcbPaciente.setSelectedIndex(0);
        mascotaSeleccionada=null;
        hospitalizacionActivaSeleccionada = null;
        actualizarPacienteVisible();
        cargarCatalogo();
        jcbProcedimiento.setSelectedIndex(0);
        jcbMotivo.setSelectedIndex(0);
        actualizarUsuarioAtiendePorProcedimiento((String) jcbProcedimiento.getSelectedItem(), null);
        jcbAnestesiologo.setSelectedIndex(0);
        jcbEstado.setSelectedItem(EstadoProcedimiento.PENDIENTE.getEtiqueta());
        jcbObservaciones.setSelectedIndex(0);
        configurarSpinnerHora(null);
        limpiarHorario();actualizarBotonHorario();
        syncObservacionesPorEstado();

    }

    private void initListeners() {       
        if (listenersInicializados) {
            return;
        }
        listenersInicializados = true;

        // Filtro de búsqueda por columnas (Paciente, Cliente, Motivo, Cirujano, etc.)
        List<Integer> columnasObjetivo = Arrays.asList(1, 2, 3, 6, 7);
        // Búsqueda y resaltado mediante PaginacionTablas.

        // Listener para habilitar/deshabilitar jcbObservaciones según el estado
        jcbEstado.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                syncObservacionesPorEstado();
            }
        });

        // Selección de mascota para registrar procedimiento
        // SelectorMascota identifica al paciente por ID.

        // Ajuste dinámico del profesional que atiende y de los campos visibles según el procedimiento
        jcbProcedimiento.addActionListener(e -> {
            String procedimientoSeleccionado = (String) jcbProcedimiento.getSelectedItem();
            if(!modoEdicion) jcbEstado.setSelectedItem(EstadoProcedimiento.PENDIENTE.getEtiqueta());
            actualizarUsuarioAtiendePorProcedimiento(procedimientoSeleccionado, null);
            actualizarVisibilidadCamposPorProcedimiento(procedimientoSeleccionado);
        });

        // Filtro rápido de tabla por paciente (combo superior)
        // El buscador general incluye paciente y cliente.

        // Mantener un único checkbox seleccionado en la tabla
        actualizarTabla();

        // Click en fila => marca checkbox automáticamente
        instalarSeleccionPorClickEnFila();
    }


/**
 * Sincroniza la habilitación de "Observaciones" según el estado actual.
 * - Solo se habilita/visualiza si el estado es "Cancelado".
 * - Si no corresponde, limpia selección y evita valores residuales.
 */
private void syncObservacionesPorEstado() {
    try {
        EstadoProcedimiento estado = getEstadoSeleccionado();
        boolean esCancelado = (estado == EstadoProcedimiento.CANCELADO);

        // Requerimiento: mostrar SOLO si el estado es Cancelado
        jcbObservaciones.setVisible(esCancelado);
        lbObservacion.setVisible(esCancelado);

        // Habilitar SOLO si corresponde
        jcbObservaciones.setEnabled(esCancelado);
        jcbObservaciones.setEditable(esCancelado);
        if(campoCancelacion!=null) campoCancelacion.setVisible(esCancelado);

        if (!esCancelado) {
            if (jcbObservaciones.getItemCount() > 0) {
                jcbObservaciones.setSelectedIndex(0);
            }
        }
    } catch (Exception ignore) {
    }
}

    private void filtrarTabla(String query) {
        TableRowSorter<TableModel> sorter = new TableRowSorter<>(tableProcedimientos.getModel());
        tableProcedimientos.setRowSorter(sorter);

        if (query.trim().length() == 0) {
            sorter.setRowFilter(null);
            tableProcedimientos.setDefaultRenderer(Object.class, new DefaultTableCellRenderer());  // Restablecer renderizador
        } else {

            RowFilter<Object, Object> filtro = RowFilter.regexFilter("(?i)" + query, 2, 3, 7, 8);
            sorter.setRowFilter(filtro);

            tableProcedimientos.setDefaultRenderer(Object.class, new ResaltarCoincidenciasRenderer(query, new int[]{2, 3, 7, 8}));

            if (sorter.getViewRowCount() == 0) {
                JOptionPane.showMessageDialog(this, "No hay resultados para la búsqueda", "Búsqueda", JOptionPane.INFORMATION_MESSAGE);
            }
        }
    }

    private class ResaltarCoincidenciasRenderer extends DefaultTableCellRenderer {

        private final String query;
        private final int[] columnasObjetivo;

        public ResaltarCoincidenciasRenderer(String query, int[] columnasObjetivo) {
            this.query = query;
            this.columnasObjetivo = columnasObjetivo;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

            // Verifica si la columna actual es una de las que queremos resaltar
            boolean columnaCoincide = false;
            for (int col : columnasObjetivo) {
                if (col == column) {
                    columnaCoincide = true;
                    break;
                }
            }
            if (columnaCoincide && value != null && query != null && !query.isEmpty()) {
                String cellValue = value.toString();
                String lowerCellValue = cellValue.toLowerCase();
                String lowerQuery = query.toLowerCase();

                if (lowerCellValue.startsWith(lowerQuery)) {

                    String highlightedText = "<html><span style='color:#FFA500; font-weight:bold;'>" + cellValue.substring(0, query.length()) + "</span>" + cellValue.substring(query.length()) + "</html>";

                    setText(highlightedText);
                } else {

                    setText(cellValue);
                }
            } else {

                setText(value != null ? value.toString() : "");
            }

            return c;
        }
    }
    private boolean isUpdating = false;
    private boolean tableCheckboxListenerAdded = false;
    private boolean listenersInicializados = false;
    private boolean tableRowClickListenerAdded = false;


    private void actualizarTabla() {
        if (tableCheckboxListenerAdded) {
            return;
        }
        tableCheckboxListenerAdded = true;

        tableProcedimientos.getModel().addTableModelListener(e -> {
            if (e.getColumn() == 0 && !isUpdating) {
                isUpdating = true;
                var modelo=tableProcedimientos.getModel();
                if(e.getFirstRow()>=0 && e.getFirstRow()<modelo.getRowCount() && Boolean.TRUE.equals(modelo.getValueAt(e.getFirstRow(),0))) {
                    for(int i=0;i<modelo.getRowCount();i++) if(i!=e.getFirstRow() && Boolean.TRUE.equals(modelo.getValueAt(i,0))) modelo.setValueAt(false,i,0);
                }
                isUpdating = false;
                tableProcedimientos.repaint();
                SwingUtilities.invokeLater(this::actualizarAcciones);
            }
        });
    }

    /**
     * Devuelve la fila (VIEW) marcada por checkbox (columna 0). Si no hay, devuelve -1.
     */
    private int obtenerFilaMarcadaView() {
        for (int viewRow = 0; viewRow < tableProcedimientos.getRowCount(); viewRow++) {
            Object v = tableProcedimientos.getValueAt(viewRow, 0);
            if (Boolean.TRUE.equals(v)) {
                return viewRow;
            }
        }
        return -1;
    }

    /**
     * Marca el checkbox (col 0) de la fila indicada (VIEW) y desmarca el resto.
     */
    private void marcarFilaUnica(int viewRow) {
        if (viewRow < 0 || viewRow >= tableProcedimientos.getRowCount()) {
            return;
        }
        if (isUpdating) {
            return;
        }
        isUpdating = true;
        try {
            var modelo=tableProcedimientos.getModel();
            int seleccion=tableProcedimientos.convertRowIndexToModel(viewRow);
            for(int i=0;i<modelo.getRowCount();i++) {
                boolean marcado=i==seleccion;
                if(!java.util.Objects.equals(modelo.getValueAt(i,0),marcado)) modelo.setValueAt(marcado,i,0);
            }
            tableProcedimientos.setRowSelectionInterval(viewRow,viewRow);
            tableProcedimientos.repaint();
        } finally {
            isUpdating = false;
        }
    }

    /**
     * Al hacer click en cualquier parte de una fila, marca automáticamente el checkbox (col 0).
     */
    private void instalarSeleccionPorClickEnFila() {
        if (tableRowClickListenerAdded) {
            return;
        }
        tableRowClickListenerAdded = true;

        tableProcedimientos.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if(!SwingUtilities.isLeftMouseButton(e))return;
                int viewRow = tableProcedimientos.rowAtPoint(e.getPoint());
                if (viewRow < 0) {
                    return;
                }
                marcarFilaUnica(viewRow);
                actualizarAcciones();
                tableProcedimientos.repaint();
            }
        });
    }

    private void cargarProcedimientosEnTabla() {
        DefaultTableModel model = (DefaultTableModel) tableProcedimientos.getModel();
        model.setRowCount(0);
        List<Procedimiento> procedimientos = procedimientoControlador.obtenerTodosLosProcedimientos();
        registrosProcedimientos.clear();
        for(Procedimiento registro:procedimientos)registrosProcedimientos.put(registro.getIdProcedimiento(),registro);

        for (Procedimiento procedimiento : procedimientos) {
            String fechaIngreso = (procedimiento.getFechaIngreso() != null) ? procedimiento.getFechaIngreso().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "—";
            String hora = (procedimiento.getHora() != null) ? procedimiento.getHora().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) : "—";
            String fechaHora = fechaIngreso + " " + hora;
            //String fechaAlta = (hospitalizacion.getFechaAlta() != null) ? hospitalizacion.getFechaAlta().toString() : "Aún hospitalizado";
            //String fechaRango = fechaIngreso + " - " + fechaAlta;
            String nombreMascota = (procedimiento.getMascota() != null) ? procedimiento.getMascota().getNombre() : "Sin mascota";

            String cliente = "Sin cliente";
            if (procedimiento.getCliente() != null && procedimiento.getCliente().getPersona() != null) {
                cliente = procedimiento.getCliente().getPersona().getNombre() + " " + procedimiento.getCliente().getPersona().getApellido();
            }

            Object[] fila = {
                false,
                procedimiento.getIdProcedimiento(),
                nombreMascota,
                cliente,
                fechaHora,
                //hospitalizacion.getFechaIngreso(),
                procedimiento.getProcedimiento(),
                procedimiento.getMotivo(),
                procedimiento.getUsuarioAtiende(),
                procedimiento.getAnestesiologo(),
                procedimiento.getEstado(),
                procedimiento.getObservaciones()
            //fechaRango,
            };
            model.addRow(fila);
        }
        actualizarTabla();
        if(paginas!=null) paginas.actualizar();
        actualizarAcciones();
    }

    private void configurarSpinnerHora(LocalTime value) {
        SpinnerDateModel model = new SpinnerDateModel();
        spinnerHora.setModel(model);

        JSpinner.DateEditor timeEditor = new JSpinner.DateEditor(spinnerHora, "HH:mm");
        spinnerHora.setEditor(timeEditor);

        if (value != null) {
            LocalDate hoy = LocalDate.now();
            Date fechaConHora = Date.from(value.atDate(hoy).atZone(ZoneId.systemDefault()).toInstant());
            spinnerHora.setValue(fechaConHora);
        } else {
            spinnerHora.setValue(new Date());
        }
    }

    private boolean editarProcedimientoSeleccionado() {
        boolean bRetorno = false;
        int filaSeleccionada = obtenerFilaMarcadaView();
        if (filaSeleccionada == -1) {
            filaSeleccionada = tableProcedimientos.getSelectedRow();
        }

        if (filaSeleccionada >= 0) {
            Integer idProcedimiento = (Integer) tableProcedimientos.getValueAt(filaSeleccionada, 1);
            procedimiento = procedimientoControlador.buscarProcedimientoPorId(idProcedimiento);

            if (procedimiento != null) {
                // Asegura coherencia visual: marcar la fila editada
                marcarFilaUnica(filaSeleccionada);

                cargandoHorario=true;
                mascotaSeleccionada = procedimiento.getMascota();
                actualizarPacienteVisible();

                // Cargar fecha desde BD (si existe)
                if (procedimiento.getFechaIngreso() != null) {
                    Date fechaIngreso = Date.from(procedimiento.getFechaIngreso().atStartOfDay(ZoneId.systemDefault()).toInstant());
                    jdcFechaDeIngreso.setDate(fechaIngreso);
                } else {
                    jdcFechaDeIngreso.setDate(null);
                }

                //Date fechaAlta = Date.from(hospitalizacion.getFechaAlta().atStartOfDay(ZoneId.systemDefault()).toInstant());
                //jdcFechaDeIngreso.setDate(fechaAlta);
                // Hora de visita
                configurarSpinnerHora(procedimiento.getHora());
                if(!existeEnModelo((DefaultComboBoxModel<String>)jcbProcedimiento.getModel(),procedimiento.getProcedimiento()))jcbProcedimiento.addItem(procedimiento.getProcedimiento());
                jcbProcedimiento.setSelectedItem(procedimiento.getProcedimiento());
                actualizarUsuarioAtiendePorProcedimiento(procedimiento.getProcedimiento(), procedimiento.getUsuarioAtiende());
                jcbMotivo.setSelectedItem(procedimiento.getMotivo());
                cargarAnestesiologos(procedimiento.getAnestesiologo());
                setEstadoSeleccionadoFromString(procedimiento.getEstado());
                jcbObservaciones.setSelectedItem(procedimiento.getObservaciones());

                // Asegurar coherencia de UI (habilitar/limpiar observaciones según estado)
                syncObservacionesPorEstado();

                // Aplicar restricciones según modo
                aplicarModoFormulario();

                // Recalcula hospitalización activa para mantener el comportamiento (hospitalizado/ambulatorio)
                if (mascotaSeleccionada != null) {
                    hospitalizacionActivaSeleccionada = hospitalizacionControlador.buscarHospitalizacionActivaPorMascota(mascotaSeleccionada.getIdMascota());
                    if (hospitalizacionActivaSeleccionada != null) {
                        lbRegistarIngresos.setText("Registrar Procedimientos: (Hospitalizado)");
                        jcbPaciente.setToolTipText("Hospitalizado: se vinculará automáticamente a la internación activa.");
                    } else {
                        lbRegistarIngresos.setText("Registrar Procedimientos: (Ambulatorio)");
                        jcbPaciente.setToolTipText("Ambulatorio: se guardará sin hospitalización.");
                    }
                }

                horarioSeleccionado=procedimiento.getSlot();mostrarHorario(procedimiento.getFechaIngreso(),procedimiento.getHora(),horarioSeleccionado);
                cargandoHorario=false;actualizarBotonHorario();
                lbRegistarIngresos.setText("Editar procedimiento");
                bRetorno = true;
            } else {
                JOptionPane.showMessageDialog(null, "No se encontró la Procedimiento seleccionada.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            }
        } else {
            JOptionPane.showMessageDialog(null, "¡Debe seleccionar una Procedimiento a editar!", "Advertencia", JOptionPane.WARNING_MESSAGE);
        }
        return bRetorno;
    }
    private void enFiltroPacienteSeleccionado() {
        try {
            if (jcbPacienteFiltro == null) {
                return;
            }

            Object sel = jcbPacienteFiltro.getSelectedItem();
            if (sel == null) {
                txtBusqueda.setText("");
                return;
            }

            String valor = sel.toString().trim();

            // Opción "Seleccionar..."
            if (valor.isEmpty() || valor.toLowerCase().contains("seleccionar")) {
                txtBusqueda.setText("");
                return;
            }

            // Reusa el mecanismo de filtro que ya tengas ligado a txtBusqueda
            txtBusqueda.setText(valor);

            // Si tu filtro NO se dispara por el txtBusqueda automáticamente,
            // descomentá esto y reemplazá por tu método real:
            // filtrarTablaPorTexto(valor);
        } catch (Exception ex) {
            AppLog.warning(FormProcedimientos.class, "Error en enFiltroPacienteSeleccionado(): " + ex.getMessage(), ex);
        }
    }

    private boolean eliminarProcedimientoSeleccionado() {
        int filaSeleccionada = obtenerFilaMarcadaView();
        if (filaSeleccionada == -1) {
            filaSeleccionada = tableProcedimientos.getSelectedRow();
        }

        if (filaSeleccionada != -1) {
            Integer idProcedimiento = (Integer) tableProcedimientos.getValueAt(filaSeleccionada, 1);
            procedimiento = procedimientoControlador.buscarProcedimientoPorId(idProcedimiento);

            if (procedimiento != null) {
                // Confirmar eliminación
                int respuesta = JOptionPane.showConfirmDialog(
                        this,
                        "¿Estás seguro de que deseas eliminar este registro?",
                        "Confirmar eliminación",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );

                if (respuesta == JOptionPane.YES_OPTION) {
                    // Intentar eliminar el procedimiento
                    if (procedimientoControlador.eliminarProcedimiento(procedimiento)) {
                        JOptionPane.showMessageDialog(this, "Procedimiento eliminado con éxito.", "Información", JOptionPane.INFORMATION_MESSAGE);
                        return true;
                    } else {
                        JOptionPane.showMessageDialog(this, "No se pudo eliminar el Procedimiento. Solo se pueden eliminar Procedimiento en estado 'Dado de Alta'.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                    }
                } else {
                    // Deseleccionar la fila si se elige NO
                    tableProcedimientos.setValueAt(false, filaSeleccionada, 0);
                    tableProcedimientos.clearSelection();
                }
            } else {
                JOptionPane.showMessageDialog(this, "El Procedimiento seleccionado no se encontró.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            }
        } else {
            JOptionPane.showMessageDialog(this, "Por favor, seleccione un Procedimiento para eliminar.", "Advertencia", JOptionPane.WARNING_MESSAGE);
        }
        return false;
    }

    private void actualizarPacienteVisible() {
        Mascota m=mascotaSeleccionada;
        pacienteVisible.setText(m==null?"":m.getNombre());
        Cliente cliente=m==null?null:m.getCliente();
        txtDueño.setText(cliente==null?"":cliente.getPersona()==null?java.util.Objects.toString(cliente.getRazonSocial(),""):
                cliente.getPersona().getNombre()+" "+cliente.getPersona().getApellido());
        resumenPaciente.setText(m==null?"": "Especie: "+m.getEspecie()+"   |   Raza: "+m.getRaza()+"   |   Sexo: "+m.getSexo()+"   |   Castrado/a: "+java.util.Objects.toString(m.getCastrado(),"Sin registrar"));
        resumenPaciente.setVisible(m!=null);quitarMascota.setEnabled(!modoEdicion && m!=null);
    }
    private void aplicarFiltroEstado() {
        if(paginas==null)return;
        String filtro=java.util.Objects.toString(filtroEstado.getSelectedItem(),"Activos");
        paginas.limpiarSeleccion();
        paginas.establecerFiltroAdicional(i->{
            EstadoProcedimiento estado=EstadoProcedimiento.fromEtiqueta(java.util.Objects.toString(tableProcedimientos.getModel().getValueAt(i,9),""));
            return "Todos".equals(filtro) || ("Activos".equals(filtro)?estado!=EstadoProcedimiento.DADO_DE_ALTA && estado!=EstadoProcedimiento.CANCELADO:estado!=null && filtro.equals(estado.getEtiqueta()));
        });actualizarAcciones();
    }
    private void actualizarAcciones() {
        int fila=obtenerFilaMarcadaView();
        boolean seleccion=fila>=0;
        EstadoProcedimiento estado=seleccion?EstadoProcedimiento.fromEtiqueta(java.util.Objects.toString(tableProcedimientos.getModel().getValueAt(tableProcedimientos.convertRowIndexToModel(fila),9),"")):null;
        verFicha.setEnabled(seleccion && sesion!=null && sesion.puede("FormProcedimientos"));
        boolean activo=seleccion && estado!=null && estado!=EstadoProcedimiento.DADO_DE_ALTA && estado!=EstadoProcedimiento.CANCELADO;
        boolean editar=activo && sesion!=null && sesion.puede("FormProcedimientos.EDITAR");
        boolean clinico=editar && sesion.puedeOperacionClinica("FormProcedimientos.EDITAR");
        btnEditar.setEnabled(editar && estado==EstadoProcedimiento.PENDIENTE);
        Procedimiento registro=seleccion?registrosProcedimientos.get((Integer)tableProcedimientos.getValueAt(fila,1)):null;
        boolean castracion=registro!=null && registro.esQuirurgico();
        btnDerivar.setEnabled(clinico && registro!=null && registro.getHospitalizacion()==null && sesion.puede("FormHospitalizaciones.GUARDAR")
                && (estado==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA || (!castracion && estado==EstadoProcedimiento.EN_PREPARACION)));
        btnDerivar.setToolTipText(registro!=null && registro.getHospitalizacion()!=null
                ?"El procedimiento ya tiene una hospitalización vinculada.":"Registrar observación clínica adicional en Hospitalización.");
        EstadoProcedimiento siguiente=estado==EstadoProcedimiento.PENDIENTE?EstadoProcedimiento.EN_PREPARACION:
            estado==EstadoProcedimiento.EN_PREPARACION&&castracion?EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO:
            estado==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO&&castracion?EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA:null;
        btnAvanzarProcedimiento.setText(estado==EstadoProcedimiento.EN_PREPARACION&&castracion?"Iniciar cirugía":estado==EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO?"Finalizar cirugía":"Registrar ingreso");
        btnAvanzarProcedimiento.setEnabled(clinico&&siguiente!=null);
        boolean observacionActiva=registro!=null && registro.getHospitalizacion()!=null
                && veterinaria.util.enums.EstadoHospitalizacion.INTERNADO==veterinaria.util.enums.EstadoHospitalizacion.fromEtiqueta(registro.getHospitalizacion().getEstado());
        btnAltaProcedimiento.setEnabled(clinico&&!observacionActiva&&(estado==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA||(!castracion&&estado==EstadoProcedimiento.EN_PREPARACION)));
        btnAltaProcedimiento.setToolTipText(observacionActiva?"Registrar el alta desde Hospitalización.":null);
        btnCancelarProcedimiento.setEnabled(clinico&&activo&&(estado==EstadoProcedimiento.PENDIENTE||estado==EstadoProcedimiento.EN_PREPARACION));
        btnImprimirFicha.setEnabled(seleccion&&sesion!=null&&sesion.puede("FormProcedimientos.IMPRIMIR"));
    }
    private void derivarSeleccionado(){
        int fila=obtenerFilaMarcadaView();if(fila<0||!btnDerivar.isEnabled())return;
        Integer id=(Integer)tableProcedimientos.getValueAt(fila,1);
        var p=procedimientoControlador.buscarProcedimientoPorId(id);
        if(p==null)return;
        var estado=EstadoProcedimiento.fromEtiqueta(p.getEstado());
        if(p.getHospitalizacion()!=null || estado==null ||
                (estado!=EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA && (p.esQuirurgico()||estado!=EstadoProcedimiento.EN_PREPARACION))){
            JOptionPane.showMessageDialog(this,"El procedimiento ya fue derivado o cambió de estado. Se actualizará el listado.","Derivación no disponible",JOptionPane.WARNING_MESSAGE);
            cargarProcedimientosEnTabla();paginas.limpiarSeleccion();actualizarAcciones();return;
        }
        final int max=240;
        JPanel contenido=new JPanel(new BorderLayout(0,10));
        contenido.setBorder(BorderFactory.createEmptyBorder(12,16,12,16));
        JPanel cabecera=new JPanel(new java.awt.GridLayout(0,1,0,3));cabecera.setOpaque(false);
        JLabel titulo=new JLabel("Derivar a observación — "+p.getMascota().getNombre());
        EstiloHibrido.tituloPrincipal(titulo);cabecera.add(titulo);
        JLabel referencia=new JLabel("Procedimiento N.º "+id+"  ·  "+p.getProcedimiento());
        referencia.setForeground(UIManager.getColor("Label.disabledForeground"));cabecera.add(referencia);
        contenido.add(cabecera,BorderLayout.NORTH);

        JPanel cuerpo=new JPanel(new java.awt.GridBagLayout());cuerpo.setOpaque(false);
        JPanel datos=new JPanel(new java.awt.GridBagLayout());
        datos.putClientProperty("FlatLaf.styleClass","tarjeta");
        datos.setBorder(BorderFactory.createEmptyBorder(8,10,8,10));
        agregarDatoAccion(datos,0,"Profesional",p.getUsuarioAtiende());
        if(p.getAnestesiologo()!=null)agregarDatoAccion(datos,1,"Anestesiólogo",p.getAnestesiologo());
        agregarFilaAccion(cuerpo,0,datos,0);
        JPanel estados=new JPanel(new java.awt.GridLayout(1,2,8,0));estados.setOpaque(false);
        estados.add(tarjetaEstadoAccion("Procedimiento",estado));
        JPanel destino=new JPanel(new BorderLayout(0,3));destino.putClientProperty("FlatLaf.styleClass","tarjeta");
        destino.setBorder(BorderFactory.createEmptyBorder(7,10,7,10));
        JLabel lblDestino=new JLabel("Hospitalización");lblDestino.setForeground(UIManager.getColor("Label.disabledForeground"));
        JLabel valorDestino=new JLabel("En observación");valorDestino.setFont(valorDestino.getFont().deriveFont(Font.BOLD));
        java.awt.Color color=UIManager.getColor("App.status.info.foreground");
        if(color==null)color=com.formdev.flatlaf.FlatLaf.isLafDark()?new java.awt.Color(0x9AC6F5):new java.awt.Color(0x185481);
        valorDestino.setForeground(color);destino.add(lblDestino,BorderLayout.NORTH);destino.add(valorDestino,BorderLayout.CENTER);
        estados.add(destino);agregarFilaAccion(cuerpo,1,estados,7);

        JComboBox<ProfesionalAccion> profesional=new JComboBox<>();
        boolean vet=sesion.esProfesionalVeterinario();
        if(vet)profesional.addItem(new ProfesionalAccion(sesion.getUsuario().getIdUsuario(),nombreVisibleUsuario(sesion.getUsuario())));
        else {
            profesional.addItem(new ProfesionalAccion(null,"Seleccione veterinario"));
            for(Usuario u:usuarioDAO.obtenerUsuariosVeterinarios())profesional.addItem(new ProfesionalAccion(u.getIdUsuario(),nombreVisibleUsuario(u)));
        }
        profesional.setEnabled(!vet);profesional.setPreferredSize(new Dimension(280,34));
        agregarFilaAccion(cuerpo,2,new JLabel("Veterinario responsable de la observación: *"),9);
        agregarFilaAccion(cuerpo,3,profesional,3);
        JTextArea motivo=new JTextArea(3,26);motivo.setLineWrap(true);motivo.setWrapStyleWord(true);
        motivo.setMargin(new java.awt.Insets(6,8,6,8));
        JLabel contador=new JLabel("0 / "+max);contador.setForeground(UIManager.getColor("Label.disabledForeground"));
        JPanel etiqueta=new JPanel(new BorderLayout());etiqueta.setOpaque(false);
        etiqueta.add(new JLabel("Motivo clínico de la derivación: *"),BorderLayout.WEST);etiqueta.add(contador,BorderLayout.EAST);
        agregarFilaAccion(cuerpo,4,etiqueta,9);
        JScrollPane entrada=new JScrollPane(motivo);entrada.setPreferredSize(new Dimension(320,80));
        entrada.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        agregarFilaAccion(cuerpo,5,entrada,3);
        JLabel ayuda=new JLabel("<html>Se registrará una hospitalización vinculada para cuidados adicionales.<br>El procedimiento conservará su estado actual.</html>");
        ayuda.setFont(ayuda.getFont().deriveFont(11f));ayuda.setForeground(UIManager.getColor("Label.disabledForeground"));
        agregarFilaAccion(cuerpo,6,ayuda,9);

        JPanel superior=new JPanel(new BorderLayout());superior.setOpaque(false);superior.add(cuerpo,BorderLayout.NORTH);
        JScrollPane zona=new JScrollPane(superior);zona.setBorder(BorderFactory.createEmptyBorder());
        zona.setOpaque(false);zona.getViewport().setOpaque(false);
        zona.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        zona.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        zona.setPreferredSize(new Dimension(460,cuerpo.getPreferredSize().height+2));
        contenido.add(zona,BorderLayout.CENTER);
        JButton volver=new JButton("Volver"),confirmar=new JButton("Derivar a observación");
        EstiloHibrido.estilizarAccionOperacion(volver,"cancelar_usuario.svg");
        EstiloHibrido.botonesPrimarios(confirmar);EstiloHibrido.iconosBoton("registrar_ingreso.svg",confirmar);
        EstiloHibrido.alturaAcciones(volver,confirmar);
        volver.setPreferredSize(new Dimension(105,34));confirmar.setPreferredSize(new Dimension(Math.max(180,confirmar.getPreferredSize().width),34));
        JPanel botones=new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT,8,0));botones.setOpaque(false);
        botones.add(volver);botones.add(confirmar);contenido.add(botones,BorderLayout.SOUTH);
        JDialog dialogo=new JDialog(SwingUtilities.getWindowAncestor(this),"Derivar a Hospitalización",java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);dialogo.setContentPane(contenido);
        dialogo.getRootPane().registerKeyboardAction(e->dialogo.dispose(),KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        Runnable validar=()->{
            var elegido=(ProfesionalAccion)profesional.getSelectedItem();
            int n=motivo.getText().strip().length();contador.setText(n+" / "+max);
            confirmar.setEnabled(elegido!=null&&elegido.id()!=null&&n>0&&n<=max);
        };
        profesional.addActionListener(e->validar.run());
        motivo.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
            public void insertUpdate(javax.swing.event.DocumentEvent e){validar.run();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){validar.run();}
            public void changedUpdate(javax.swing.event.DocumentEvent e){validar.run();}
        });
        volver.addActionListener(e->dialogo.dispose());
        confirmar.addActionListener(e->{
            var elegido=(ProfesionalAccion)profesional.getSelectedItem();
            Integer hospitalizacion;
            try {
                hospitalizacion=new veterinaria.servicio.HospitalizacionService().derivarDesdeProcedimiento(id,elegido==null?null:elegido.id(),motivo.getText());
            }catch(Exception ex){JOptionPane.showMessageDialog(dialogo,ex.getMessage(),"No se pudo derivar",JOptionPane.WARNING_MESSAGE);return;}
            dialogo.dispose();cargarProcedimientosEnTabla();paginas.limpiarSeleccion();actualizarAcciones();tableProcedimientos.repaint();
            JOptionPane.showMessageDialog(this,"<html><b>Derivación registrada correctamente.</b><br><br>Paciente: "+htmlSeguro(p.getMascota().getNombre())+
                "<br>Hospitalización N.º "+hospitalizacion+"<br>Estado de hospitalización: En observación<br><br>El seguimiento adicional se realiza desde Hospitalización.</html>",
                "Paciente derivado",JOptionPane.INFORMATION_MESSAGE);
        });
        validar.run();dialogo.pack();java.awt.Rectangle area=EstiloHibrido.areaUtilDialogo(dialogo);
        dialogo.setSize(Math.min(dialogo.getWidth(),Math.max(1,area.width-24)),Math.min(dialogo.getHeight(),Math.max(1,area.height-24)));
        dialogo.setResizable(false);EstiloHibrido.centrarDialogo(dialogo);
        SwingUtilities.invokeLater(()->{if(vet)motivo.requestFocusInWindow();else profesional.requestFocusInWindow();});
        dialogo.setVisible(true);
    }
    private void avanzarSeleccionado(){
        int f=obtenerFilaMarcadaView();if(f<0||!btnAvanzarProcedimiento.isEnabled())return;
        var estado=EstadoProcedimiento.fromEtiqueta(java.util.Objects.toString(tableProcedimientos.getModel().getValueAt(tableProcedimientos.convertRowIndexToModel(f),9),""));
        abrirAccion(estado==EstadoProcedimiento.PENDIENTE?EstadoProcedimiento.EN_PREPARACION:
            estado==EstadoProcedimiento.EN_PREPARACION?EstadoProcedimiento.EN_PROCEDIMIENTO_QUIRURGICO:EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA);
    }
    private record ProfesionalAccion(Integer id,String nombre){public String toString(){return nombre;}}
    private void abrirAccion(EstadoProcedimiento destino){
        if(sesion==null||!sesion.puedeOperacionClinica("FormProcedimientos.EDITAR"))return;
        int fila=obtenerFilaMarcadaView();if(fila<0)return;
        Integer id=(Integer)tableProcedimientos.getValueAt(fila,1);
        var esperado=EstadoProcedimiento.fromEtiqueta(java.util.Objects.toString(tableProcedimientos.getModel().getValueAt(tableProcedimientos.convertRowIndexToModel(fila),9),""));
        var p=procedimientoControlador.buscarProcedimientoPorId(id);
        if(p==null || esperado!=EstadoProcedimiento.fromEtiqueta(p.getEstado()) || esperado==null || !esperado.permiteTransicion(destino,p.esQuirurgico())){
            JOptionPane.showMessageDialog(this,"El procedimiento cambió. Se actualizará el listado.","Acción no disponible",JOptionPane.WARNING_MESSAGE);cargarProcedimientosEnTabla();return;
        }
        String accion=switch(destino){
            case EN_PREPARACION -> "Registrar ingreso";
            case EN_PROCEDIMIENTO_QUIRURGICO -> "Iniciar cirugía";
            case EN_RECUPERACION_POSTQUIRURGICA -> "Finalizar cirugía";
            case DADO_DE_ALTA -> "Dar alta médica";
            case CANCELADO -> "Cancelar procedimiento";
            default -> throw new IllegalArgumentException("Acción no disponible.");
        };
        boolean cancelar=destino==EstadoProcedimiento.CANCELADO;
        boolean conNota=cancelar||destino==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA||destino==EstadoProcedimiento.DADO_DE_ALTA;
        String etiquetaNota=cancelar?"Motivo de cancelación: *":destino==EstadoProcedimiento.DADO_DE_ALTA?"Indicaciones médicas y cuidados: *":"Resultado de la intervención: *";
        boolean finalizaCastracion=veterinaria.persistencia.ProcedimientoDAO.esFinalizacionCastracion(p.getProcedimiento(),esperado,destino);
        int max=cancelar?250:finalizaCastracion?1900:2000;
        // Un encabezado, un resumen compacto y un pie fijo: sin filas de altura expansible.
        JPanel contenido=new JPanel(new BorderLayout(0,10));
        contenido.setBorder(BorderFactory.createEmptyBorder(12,16,12,16));
        JPanel cabecera=new JPanel(new java.awt.GridLayout(0,1,0,3));cabecera.setOpaque(false);
        JLabel titulo=new JLabel(accion+" — "+p.getMascota().getNombre());EstiloHibrido.tituloPrincipal(titulo);cabecera.add(titulo);
        JLabel referencia=new JLabel("Procedimiento N.º "+id+"  ·  "+p.getProcedimiento());
        referencia.setForeground(UIManager.getColor("Label.disabledForeground"));cabecera.add(referencia);
        contenido.add(cabecera,BorderLayout.NORTH);

        JPanel cuerpo=new JPanel(new java.awt.GridBagLayout());cuerpo.setOpaque(false);
        JPanel datos=new JPanel(new java.awt.GridBagLayout());
        datos.putClientProperty("FlatLaf.styleClass","tarjeta");
        datos.setBorder(BorderFactory.createEmptyBorder(8,10,8,10));
        agregarDatoAccion(datos,0,"Profesional",p.getUsuarioAtiende());
        if(p.getAnestesiologo()!=null)agregarDatoAccion(datos,1,"Anestesiólogo",p.getAnestesiologo());
        datos.setToolTipText("Equipo asignado al procedimiento. El veterinario que confirma se registra por separado.");
        agregarFilaAccion(cuerpo,0,datos,0);
        JPanel estados=new JPanel(new java.awt.GridLayout(1,2,8,0));estados.setOpaque(false);
        estados.add(tarjetaEstadoAccion("Estado actual",esperado));
        estados.add(tarjetaEstadoAccion("Nuevo estado",destino));
        agregarFilaAccion(cuerpo,1,estados,7);
        JComboBox<ProfesionalAccion> profesional=new JComboBox<>();
        boolean vet=sesion.esProfesionalVeterinario();
        if(vet)profesional.addItem(new ProfesionalAccion(sesion.getUsuario().getIdUsuario(),nombreVisibleUsuario(sesion.getUsuario())));
        else {
            profesional.addItem(new ProfesionalAccion(null,cancelar?"Sin profesional clínico (cancelación administrativa)":"Seleccione veterinario"));
            for(Usuario u:usuarioDAO.obtenerUsuariosVeterinarios())profesional.addItem(new ProfesionalAccion(u.getIdUsuario(),nombreVisibleUsuario(u)));
        }
        profesional.setEnabled(!vet);
        profesional.setPreferredSize(new Dimension(280,34));
        JLabel lblProfesional=new JLabel(cancelar?"Profesional que autoriza (opcional):":"Veterinario que confirma esta etapa: *");
        agregarFilaAccion(cuerpo,2,lblProfesional,9);
        agregarFilaAccion(cuerpo,3,profesional,3);
        JTextArea nota=new JTextArea(3,26);nota.setLineWrap(true);nota.setWrapStyleWord(true);
        nota.setMargin(new java.awt.Insets(6,8,6,8));
        JLabel contador=new JLabel("0 / "+max);contador.setForeground(UIManager.getColor("Label.disabledForeground"));
        if(conNota){
            JPanel etiqueta=new JPanel(new BorderLayout());etiqueta.setOpaque(false);
            etiqueta.add(new JLabel(etiquetaNota),BorderLayout.WEST);etiqueta.add(contador,BorderLayout.EAST);
            agregarFilaAccion(cuerpo,4,etiqueta,9);
            JScrollPane entrada=new JScrollPane(nota);entrada.setPreferredSize(new Dimension(320,80));
            entrada.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            entrada.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
            agregarFilaAccion(cuerpo,5,entrada,3);
        }
        JComboBox<String> resultadoCastracion=new JComboBox<>(new String[]{"Seleccione resultado","Sí, castración realizada","No, castración no realizada"});
        if(finalizaCastracion){
            resultadoCastracion.setPreferredSize(new Dimension(280,34));
            agregarFilaAccion(cuerpo,6,new JLabel("¿Se realizó efectivamente la castración? *"),7);
            agregarFilaAccion(cuerpo,7,resultadoCastracion,3);
            JLabel info=new JLabel("Si seleccionás Sí, se actualizará la ficha de la mascota.");
            info.setFont(info.getFont().deriveFont(11f));agregarFilaAccion(cuerpo,8,info,3);
        }
        JPanel pie=new JPanel(new BorderLayout(0,8));pie.setOpaque(false);
        JLabel ayuda=new JLabel("Se registran fecha, hora y usuario. El turno se conserva.");
        ayuda.setFont(ayuda.getFont().deriveFont(11f));ayuda.setForeground(UIManager.getColor("Label.disabledForeground"));
        pie.add(ayuda,BorderLayout.NORTH);
        JButton volver=new JButton("Volver"), confirmar=new JButton(accion);
        EstiloHibrido.estilizarAccionOperacion(volver,"cancelar_usuario.svg");
        if(cancelar)EstiloHibrido.botonesPeligro(confirmar);else EstiloHibrido.botonesPrimarios(confirmar);
        EstiloHibrido.iconosBoton(cancelar?"desactivar_usuario.svg":"revisar_aprobacion.svg",confirmar);
        EstiloHibrido.alturaAcciones(volver,confirmar);
        JPanel botones=new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT,8,0));botones.setOpaque(false);
        volver.setPreferredSize(new Dimension(105,34));
        confirmar.setPreferredSize(new Dimension(Math.max(156,confirmar.getPreferredSize().width),34));
        botones.add(volver);botones.add(confirmar);pie.add(botones,BorderLayout.SOUTH);
        contenido.add(pie,BorderLayout.SOUTH);
        JPanel cuerpoSuperior=new JPanel(new BorderLayout());cuerpoSuperior.setOpaque(false);cuerpoSuperior.add(cuerpo,BorderLayout.NORTH);
        JScrollPane zona=new JScrollPane(cuerpoSuperior);zona.setBorder(BorderFactory.createEmptyBorder());zona.setOpaque(false);zona.getViewport().setOpaque(false);
        zona.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        zona.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        zona.setPreferredSize(new Dimension(460,cuerpo.getPreferredSize().height+2));
        contenido.add(zona,BorderLayout.CENTER);
        JDialog dialogo=new JDialog(SwingUtilities.getWindowAncestor(this),accion,java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);dialogo.setContentPane(contenido);
        dialogo.getRootPane().registerKeyboardAction(e->dialogo.dispose(),KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        Runnable validar=()->{var elegido=(ProfesionalAccion)profesional.getSelectedItem();String texto=nota.getText().strip();
            contador.setText(texto.length()+" / "+max);
            confirmar.setEnabled((cancelar||(elegido!=null&&elegido.id()!=null))&&(!conNota||(!texto.isEmpty()&&texto.length()<=max))&&(!finalizaCastracion||resultadoCastracion.getSelectedIndex()>0));};
        profesional.addActionListener(e->validar.run());
        resultadoCastracion.addActionListener(e->validar.run());
        nota.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
            public void insertUpdate(javax.swing.event.DocumentEvent e){validar.run();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){validar.run();}
            public void changedUpdate(javax.swing.event.DocumentEvent e){validar.run();}
        });
        volver.addActionListener(e->dialogo.dispose());
        confirmar.addActionListener(e->{
            var elegido=(ProfesionalAccion)profesional.getSelectedItem();
            try{
                Boolean realizada=finalizaCastracion?(resultadoCastracion.getSelectedIndex()==0?null:resultadoCastracion.getSelectedIndex()==1):null;
                procedimientoControlador.cambiarEstado(id,esperado,destino,elegido==null?null:elegido.id(),conNota?nota.getText():null,realizada);
            }catch(Exception ex){JOptionPane.showMessageDialog(dialogo,ex.getMessage(),"No se pudo completar la acción",JOptionPane.WARNING_MESSAGE);return;}
            dialogo.dispose();cargarProcedimientosEnTabla();paginas.limpiarSeleccion();actualizarAcciones();tableProcedimientos.repaint();
            JOptionPane.showMessageDialog(this,"<html><b>Operación registrada correctamente.</b><br>Paciente: "+htmlSeguro(p.getMascota().getNombre())+"<br>Estado: "+htmlSeguro(destino.etiquetaBreve())+(finalizaCastracion&&resultadoCastracion.getSelectedIndex()==1?"<br>Ficha de mascota: Castrado/a — Sí.":"")+"</html>","Procedimiento actualizado",JOptionPane.INFORMATION_MESSAGE);
        });
        validar.run();dialogo.pack();
        java.awt.Rectangle area=EstiloHibrido.areaUtilDialogo(dialogo);
        dialogo.setSize(Math.min(dialogo.getWidth(),Math.max(1,area.width-24)),Math.min(dialogo.getHeight(),Math.max(1,area.height-24)));
        dialogo.setResizable(false);EstiloHibrido.centrarDialogo(dialogo);
        SwingUtilities.invokeLater(()->{if(!vet&&!cancelar)profesional.requestFocusInWindow();else if(conNota)nota.requestFocusInWindow();else confirmar.requestFocusInWindow();});
        dialogo.setVisible(true);
    }
    private void agregarFilaAccion(JPanel panel,int fila,JComponent componente,int margen){
        java.awt.GridBagConstraints g=new java.awt.GridBagConstraints();
        g.gridx=0;g.gridy=fila;g.weightx=1;g.fill=java.awt.GridBagConstraints.HORIZONTAL;
        g.anchor=java.awt.GridBagConstraints.NORTHWEST;g.insets=new java.awt.Insets(margen,0,0,0);
        panel.add(componente,g);
    }
    private void agregarDatoAccion(JPanel panel,int fila,String etiqueta,String valor){
        java.awt.GridBagConstraints g=new java.awt.GridBagConstraints();
        g.gridx=0;g.gridy=fila;g.anchor=java.awt.GridBagConstraints.NORTHWEST;g.insets=new java.awt.Insets(2,0,2,8);
        JLabel label=new JLabel(etiqueta+":");label.setFont(label.getFont().deriveFont(Font.BOLD));panel.add(label,g);
        JTextArea texto=new JTextArea(java.util.Objects.toString(valor,"—"));texto.setEditable(false);texto.setFocusable(false);
        texto.setOpaque(false);texto.setBorder(null);texto.setMargin(new java.awt.Insets(0,0,0,0));texto.setFont(label.getFont().deriveFont(Font.PLAIN));
        texto.setLineWrap(true);texto.setWrapStyleWord(true);texto.setColumns(26);
        // Calcular altura sobre el ancho real de la columna, evitando el tamaño expansivo de JLabel HTML.
        texto.setSize(260,Short.MAX_VALUE);texto.setPreferredSize(new Dimension(260,Math.max(texto.getFontMetrics(texto.getFont()).getHeight(),texto.getPreferredSize().height)));
        g.gridx=1;g.weightx=1;g.fill=java.awt.GridBagConstraints.HORIZONTAL;g.insets=new java.awt.Insets(2,0,2,0);panel.add(texto,g);
    }
    private JPanel tarjetaEstadoAccion(String etiqueta,EstadoProcedimiento estado){
        JPanel tarjeta=new JPanel(new BorderLayout(0,3));tarjeta.putClientProperty("FlatLaf.styleClass","tarjeta");
        tarjeta.setBorder(BorderFactory.createEmptyBorder(7,10,7,10));
        JLabel titulo=new JLabel(etiqueta);titulo.setForeground(UIManager.getColor("Label.disabledForeground"));
        JLabel valor=new JLabel(estado.etiquetaBreve());valor.setFont(valor.getFont().deriveFont(Font.BOLD));
        String tipo=switch(estado){
            case PENDIENTE,EN_PREPARACION -> "warning";
            case CANCELADO -> "error";
            case DADO_DE_ALTA -> "ok";
            default -> "info";
        };
        java.awt.Color color=UIManager.getColor("App.status."+tipo+".foreground");
        if(color==null&&"info".equals(tipo))color=com.formdev.flatlaf.FlatLaf.isLafDark()?new java.awt.Color(0x9AC6F5):new java.awt.Color(0x185481);
        if(color!=null)valor.setForeground(color);
        tarjeta.add(titulo,BorderLayout.NORTH);tarjeta.add(valor,BorderLayout.CENTER);return tarjeta;
    }
    private void imprimirCirugiasHoy(){
        if(sesion==null||!sesion.puede("FormProcedimientos.IMPRIMIR"))return;
        try {
            LocalDate hoy=LocalDate.now();
            DefaultTableModel modelo=new DefaultTableModel(new String[]{"Hora","Paciente","Cirugía","Profesional","Estado"},0);
            procedimientoControlador.obtenerTodosLosProcedimientos().stream()
                .filter(p->hoy.equals(p.getFechaIngreso()) && p.esQuirurgico())
                .sorted(java.util.Comparator.comparing(Procedimiento::getHora,java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .forEach(p->modelo.addRow(new Object[]{
                    p.getHora()==null?"—":p.getHora().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
                    p.getMascota()==null?"Sin mascota":p.getMascota().getNombre(),
                    p.getProcedimiento(),p.getUsuarioAtiende(),p.getEstado()
                }));
            if(modelo.getRowCount()==0){
                JOptionPane.showMessageDialog(this,"No hay cirugías programadas para hoy.");return;
            }
            var req=new veterinaria.reportes.core.ReporteRequest()
                .put("tabla",new JTable(modelo))
                .put("filtros","Fecha: "+hoy.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                .put("usuario",Application.getNombreApellidoUsuarioLogeado());
            veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(this,"Listado de cirugías de hoy",
                veterinaria.reportes.core.ReporteTipo.CIRUGIAS_DIA,req);
        } catch(RuntimeException ex){
            JOptionPane.showMessageDialog(this,"No se pudo consultar las cirugías: "+ex.getMessage(),"Cirugías",JOptionPane.ERROR_MESSAGE);
        }
    }

    private void imprimirSeleccionado(){
        int fila=obtenerFilaMarcadaView();
        if(fila<0||sesion==null||!sesion.puede("FormProcedimientos.IMPRIMIR"))return;
        var p=procedimientoControlador.buscarProcedimientoPorId((Integer)tableProcedimientos.getValueAt(fila,1));
        if(p==null)return;
        var req=new veterinaria.reportes.core.ReporteRequest().put("procedimiento",p).put("usuario",Application.getNombreApellidoUsuarioLogeado());
        veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(this,"Configurar ficha de procedimiento",veterinaria.reportes.core.ReporteTipo.PROCEDIMIENTO_REGISTRO,req);
    }
    private JPanel tarjeta(String titulo,String cols) {
        JPanel p=new JPanel(new MigLayout("insets 8 12 8 12,fillx,gapy 3,hidemode 3",cols));
        p.putClientProperty("FlatLaf.styleClass","tarjeta");
        JLabel l=new JLabel(titulo);l.setFont(l.getFont().deriveFont(Font.BOLD));p.add(l,"span,wrap");return p;
    }
    private JPanel campo(String titulo,JComponent comp) {return campo(new JLabel(titulo),comp);}
    private JPanel campo(JLabel titulo,JComponent comp) {
        JPanel p=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 3,hidemode 3","[grow,fill]"));
        p.setOpaque(false);p.add(titulo);p.add(comp,"h 34!");return p;
    }
    private void mostrarFicha(Integer id) {
        try {
            Procedimiento p=procedimientoControlador.buscarProcedimientoPorId(id);
            if(p==null){JOptionPane.showMessageDialog(this,"No se encontró el procedimiento.");return;}
            var pasos=procedimientoControlador.listarTransiciones(id);
            new veterinaria.vista.componentes.RegistroProcedimientoDialog(
                SwingUtilities.getWindowAncestor(this),p,pasos).setVisible(true);
        } catch(RuntimeException ex) {
            JOptionPane.showMessageDialog(this,ex.getMessage(),"No se pudo consultar la ficha",JOptionPane.WARNING_MESSAGE);
        }
    }
    private boolean agendaEditable() {
        return !modoEdicion || EstadoProcedimiento.PENDIENTE==EstadoProcedimiento.fromEtiqueta(procedimiento.getEstado());
    }
    private void actualizarBotonHorario() {
        elegirHorario.setEnabled(agendaEditable() && jcbUsuarioAtiende!=null && jcbUsuarioAtiende.getSelectedIndex()>0
            && getEstadoSeleccionado()!=EstadoProcedimiento.CANCELADO);
    }
    private void limpiarHorario() {
        horarioSeleccionado=null;horarioVisible.setText("");jdcFechaDeIngreso.setDate(null);
    }
    private void mostrarHorario(java.time.LocalDate fecha,java.time.LocalTime hora,veterinaria.entidad.AgendaSlot slot) {
        var df=java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        var hf=java.time.format.DateTimeFormatter.ofPattern("HH:mm");
        horarioVisible.setText(fecha==null||hora==null?"":fecha.format(df)+"  |  "+hora.format(hf)+(slot==null?"":" - "+slot.getHoraFin().format(hf)));
    }
    private boolean diaHabilitadoProcedimientos(LocalDate dia) {
        String dias=configAgenda.getString("PROCEDIMIENTOS_DIAS_HABILITADOS",
            configAgenda.getString(veterinaria.servicio.ConfiguracionService.KEY_DIAS_HABILITADOS_HOSPITALIZACION,
            veterinaria.servicio.ConfiguracionService.DEFAULT_DIAS_HABILITADOS_HOSPITALIZACION));
        return java.util.Arrays.stream(dias.split(",")).anyMatch(d->d.strip().equals(String.valueOf(dia.getDayOfWeek().getValue())));
    }
    private void abrirAgendaProcedimiento() {
        String nombre=java.util.Objects.toString(jcbUsuarioAtiende.getSelectedItem(),"");
        var candidatos=usuarioDAO.obtenerUsuariosVeterinarios().stream().filter(u->veterinaria.persistencia.ProcedimientoDAO.coincideProfesional(u,nombre)).toList();
        if(candidatos.size()!=1){JOptionPane.showMessageDialog(this,"No se pudo identificar un veterinario activo para ese profesional.","Agenda de procedimientos",JOptionPane.WARNING_MESSAGE);return;}
        Usuario vet=candidatos.get(0);
        Long actual=modoEdicion && procedimiento.getSlot()!=null?procedimiento.getSlot().getIdSlot():null;
        var elegido=veterinaria.vista.componentes.AgendaExtraccionDialog.elegirServicio(this,
            "Elegir horario de procedimiento","Agenda de procedimientos",nombreVisibleUsuario(vet),
            this::diaHabilitadoProcedimientos,
            dia->agendaProcedimientos.listarParaEdicion(dia,vet,actual).stream()
                .filter(s->java.time.Duration.between(s.getHoraInicio(),s.getHoraFin()).toMinutes()>=duracionEstimada())
                .filter(s->java.util.Objects.equals(actual,s.getIdSlot()) || !s.getFecha().atTime(s.getHoraInicio()).isBefore(java.time.LocalDateTime.now())).toList(),
            s->actual!=null&&actual.equals(s.getIdSlot()),horarioSeleccionado);
        if(elegido==null)return;
        horarioSeleccionado=elegido;
        jdcFechaDeIngreso.setDate(Date.from(elegido.getFecha().atStartOfDay(ZoneId.systemDefault()).toInstant()));
        configurarSpinnerHora(elegido.getHoraInicio());mostrarHorario(elegido.getFecha(),elegido.getHoraInicio(),elegido);
    }

    private void configurarPresentacion() {
        lbInternaciones.setText("Gestión de procedimientos");EstiloHibrido.tituloPrincipal(lbInternaciones,lbRegistarIngresos);
        btnNuevo.setText("Nuevo procedimiento");btnLimpiar.setText("Limpiar campos");
        txtBusqueda.putClientProperty("JTextField.placeholderText","Paciente, cliente, procedimiento o profesional");
        EstiloHibrido.botonesPrimarios(btnNuevo,btnGuardar,buscarMascota);
        EstiloHibrido.botonesSecundarios(btnEditar,btnCancelar,verFicha);
        EstiloHibrido.botonesSutiles(btnLimpiar,limpiarBusqueda,quitarMascota);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg",btnLimpiar,limpiarBusqueda,quitarMascota);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg",btnNuevo);
        EstiloHibrido.iconosBoton("editar_usuario.svg",btnEditar);
        EstiloHibrido.estilizarAccionOperacion(verFicha,"ver_recibo.svg");
        EstiloHibrido.estilizarAccionOperacion(btnEditar,"editar_usuario.svg");
        EstiloHibrido.estilizarAccionOperacion(btnAvanzarProcedimiento,"registrar_ingreso.svg");
        EstiloHibrido.estilizarAccionOperacion(btnAltaProcedimiento,"revisar_aprobacion.svg");
        EstiloHibrido.botonesPeligro(btnCancelarProcedimiento);EstiloHibrido.iconosBoton("desactivar_usuario.svg",btnCancelarProcedimiento);
        EstiloHibrido.estilizarAccionOperacion(btnImprimirFicha,"imprimir_recibo.svg");
        EstiloHibrido.alturaAcciones(btnAvanzarProcedimiento,btnAltaProcedimiento,btnCancelarProcedimiento,btnImprimirFicha);
        EstiloHibrido.iconosBoton("guardar_disquete.svg",btnGuardar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg",btnCancelar);
        EstiloHibrido.iconosBoton("buscar_primario.svg",buscarMascota);
        EstiloHibrido.alturaAcciones(btnNuevo,btnGuardar,btnEditar,btnCancelar,verFicha,btnLimpiar,buscarMascota,quitarMascota,limpiarBusqueda);
        jpHeader.removeAll();jpHeader.setLayout(new MigLayout("insets 0,fillx,wrap 1,gapy 7","[grow,fill]"));JPanel tituloListado = new JPanel(new MigLayout("insets 0,fillx","[grow,fill][]"));
        tituloListado.setOpaque(false);
        tituloListado.add(lbInternaciones);
        EstiloHibrido.estilizarAccionOperacion(imprimirCirugias,"imprimir_recibo.svg");
        EstiloHibrido.alturaAcciones(imprimirCirugias);
        imprimirCirugias.setEnabled(sesion!=null&&sesion.puede("FormProcedimientos.IMPRIMIR"));
        imprimirCirugias.addActionListener(e->imprimirCirugiasHoy());
        tituloListado.add(imprimirCirugias,"h 34!");
        jpHeader.add(tituloListado);
        filtroEstado.addItem("Activos");filtroEstado.addItem("Todos");
        for(EstadoProcedimiento e:EstadoProcedimiento.values())if(e!=EstadoProcedimiento.SELECCIONAR_ESTADO)filtroEstado.addItem(e.getEtiqueta());
        JPanel filtros=new JPanel(new BorderLayout(12,0));
        filtros.setOpaque(false);
        JPanel busqueda=new JPanel(new MigLayout("insets 0,fillx,gapx 7","[][0:300:340,fill][][grow]"));
        busqueda.setOpaque(false);
        txtBusqueda.setColumns(19);txtBusqueda.setMinimumSize(new Dimension(0,34));
        busqueda.add(new JLabel("Buscar paciente:"));busqueda.add(txtBusqueda,"h 34!,w 0:300:340");busqueda.add(limpiarBusqueda,"h 34!");
        JPanel derecha=new JPanel(new MigLayout("insets 0,gapx 12","[][250!,fill][165!,fill]"));
        derecha.setOpaque(false);
        filtroEstado.setPrototypeDisplayValue("En recuperación posquirúrgica");
        derecha.add(new JLabel("Estado:"));derecha.add(filtroEstado,"w 250!,h 34!");derecha.add(btnNuevo,"w 165!,h 34!");
        filtros.add(busqueda,BorderLayout.CENTER);filtros.add(derecha,BorderLayout.EAST);jpHeader.add(filtros);
        JPanel acciones=new JPanel(new MigLayout("insets 0,fillx,gapx 5","[grow][][][][][][][]"));
        acciones.setOpaque(false);
        acciones.add(new JPanel(),"growx");
        for(JButton boton:new JButton[]{verFicha,btnEditar,btnAvanzarProcedimiento,btnDerivar,btnAltaProcedimiento,btnCancelarProcedimiento,btnImprimirFicha})acciones.add(boton,"h 34!");
        jpHeader.add(acciones);
        btnAvanzarProcedimiento.addActionListener(e->avanzarSeleccionado());
        btnAltaProcedimiento.addActionListener(e->{if(btnAltaProcedimiento.isEnabled())abrirAccion(EstadoProcedimiento.DADO_DE_ALTA);});
        btnCancelarProcedimiento.addActionListener(e->{if(btnCancelarProcedimiento.isEnabled())abrirAccion(EstadoProcedimiento.CANCELADO);});
        btnImprimirFicha.addActionListener(e->imprimirSeleccionado());
        EstiloHibrido.estilizarAccionOperacion(btnDerivar,"registrar_ingreso.svg");EstiloHibrido.alturaAcciones(btnDerivar);
        btnDerivar.addActionListener(e->derivarSeleccionado());
        filtroEstado.addActionListener(e->aplicarFiltroEstado());
        limpiarBusqueda.addActionListener(e->{txtBusqueda.setText("");paginas.limpiarSeleccion();actualizarAcciones();});
        verFicha.addActionListener(e->{int i=obtenerFilaMarcadaView();if(i>=0)mostrarFicha((Integer)tableProcedimientos.getValueAt(i,1));});
        tableProcedimientos.setModel(new DefaultTableModel(new String[]{"Seleccionar","N.º","Paciente","Cliente","Fecha","Procedimiento","Motivo","Profesional","Anestesiólogo","Estado","Observaciones"},0){
            @Override public Class<?> getColumnClass(int i){return i==0?Boolean.class:i==1?Integer.class:Object.class;}
            @Override public boolean isCellEditable(int r,int i){return false;}
        });
        for(int i:new int[]{10,8,3})tableProcedimientos.removeColumn(tableProcedimientos.getColumnModel().getColumn(i));
        if(tableProcedimientos instanceof veterinaria.vista.table.AutoTable t){t.setAjustarAnchoAutomaticamente(false);t.setAjustarAlturaAutomaticamente(false);t.setIgnorarActualizacionesCheckbox(true);}
        tableProcedimientos.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);EstiloHibrido.tablaClientes(tableProcedimientos,-1);
        tableProcedimientos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);tableProcedimientos.setRowSelectionAllowed(true);tableProcedimientos.setColumnSelectionAllowed(false);
        int[] anchos={88,48,135,150,125,150,155,145};
        for(int i=0;i<tableProcedimientos.getColumnCount();i++){var col=tableProcedimientos.getColumnModel().getColumn(i);col.setMinWidth(i==0?80:i==1?42:85);col.setPreferredWidth(anchos[i]);col.setCellRenderer(i==0?new TableGradientCheckBoxRenderer():new TableGradientCell(0));}
        tableProcedimientos.getColumnModel().getColumn(7).setCellRenderer(new TableGradientCell(0){
            private String estado,tipo;
            @Override public Component getTableCellRendererComponent(JTable t,Object v,boolean s,boolean f,int r,int col){
                super.getTableCellRendererComponent(t,"",s,f,r,col);
                EstadoProcedimiento e=EstadoProcedimiento.fromEtiqueta(java.util.Objects.toString(v,""));
                estado=e==null?java.util.Objects.toString(v,""):switch(e){case EN_PREPARACION->"En preparación";case EN_PROCEDIMIENTO_QUIRURGICO->"En cirugía";case EN_RECUPERACION_POSTQUIRURGICA->"En recuperación";case DADO_DE_ALTA->"Dado de alta";default->e.getEtiqueta();};
                tipo=e==EstadoProcedimiento.DADO_DE_ALTA?"ok":e==EstadoProcedimiento.CANCELADO?"error":e==EstadoProcedimiento.PENDIENTE||e==EstadoProcedimiento.EN_PREPARACION?"warning":"info";setToolTipText(java.util.Objects.toString(v,""));return this;
            }
            @Override protected void paintComponent(java.awt.Graphics g0){super.paintComponent(g0);if(estado==null||estado.isBlank())return;java.awt.Graphics2D g=(java.awt.Graphics2D)g0.create();try{
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                var bg=UIManager.getColor("App.status."+tipo+".background");var fg=UIManager.getColor("App.status."+tipo+".foreground");boolean oscuro=com.formdev.flatlaf.FlatLaf.isLafDark();
                if(bg==null)bg=new java.awt.Color(oscuro?0x1C3D5C:0xDFEDFA);if(fg==null)fg=new java.awt.Color(oscuro?0xA9D5F5:0x185481);
                g.setFont(getFont());var fm=g.getFontMetrics();int w=fm.stringWidth(estado)+16,h=fm.getHeight()+6,x=(getWidth()-w)/2,y=(getHeight()-h)/2;g.setColor(bg);g.fillRoundRect(x,y,w,h,h,h);g.setColor(fg);g.drawString(estado,x+8,y+3+fm.getAscent());
            }finally{g.dispose();}}
        });
        paginas=new PaginacionTablas(tableProcedimientos,txtBusqueda,30,1,2,3,4,5,6,7,8,9);paginas.preservarRenderizadoresPersonalizados();paginas.activarBusquedaPorPrefijo();
        tableProcedimientos.getSelectionModel().addListSelectionListener(e->{if(!e.getValueIsAdjusting()) SwingUtilities.invokeLater(this::actualizarAcciones);});
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);scroll.setWheelScrollingEnabled(false);
        jpListaProcedimientos.removeAll();jpListaProcedimientos.setLayout(new BorderLayout(0,6));jpListaProcedimientos.add(EstiloHibrido.tablaRedondeada(scroll),BorderLayout.CENTER);jpListaProcedimientos.add(paginas.getControles(),BorderLayout.SOUTH);
        var a=EstiloHibrido.envolverColumnaAjustada(tableProcedimientos,2,txtBusqueda);var b=EstiloHibrido.envolverColumnaAjustada(tableProcedimientos,5,txtBusqueda);var cc=EstiloHibrido.envolverColumnaAjustada(tableProcedimientos,6,txtBusqueda);paginas.activarFilasMultilinea(i->Math.max(a.applyAsInt(i),Math.max(b.applyAsInt(i),cc.applyAsInt(i))));
        for(JTextField t:new JTextField[]{pacienteVisible,txtDueño}){t.setEditable(false);t.setFocusable(false);t.putClientProperty("FlatLaf.style","background: $TextField.background");}
        pacienteVisible.putClientProperty("JTextField.placeholderText","Seleccionar mascota");txtDueño.putClientProperty("JTextField.placeholderText","Cliente de la mascota");
        buscarMascota.addActionListener(e->SelectorMascota.abrir(this,"",m->m!=null && m.isActivo() && m.getCliente()!=null && m.getCliente().isActivo(),m->{mascotaSeleccionada=m;hospitalizacionActivaSeleccionada=hospitalizacionControlador.buscarHospitalizacionActivaPorMascota(m.getIdMascota());actualizarPacienteVisible();jcbProcedimiento.requestFocusInWindow();}));
        quitarMascota.addActionListener(e->{mascotaSeleccionada=null;hospitalizacionActivaSeleccionada=null;actualizarPacienteVisible();});
        jpRegistrarProcedimientos.removeAll();jpRegistrarProcedimientos.setLayout(new MigLayout("insets 0,fillx,wrap 1,gapy 4,hidemode 3","[grow,fill]"));
        jpRegistrarProcedimientos.add(lbRegistarIngresos);
        JPanel paciente=tarjeta("Paciente","[0:300:320,fill][0:300:320,fill][grow,fill]");
        paciente.add(campo("Paciente: *",pacienteVisible));paciente.add(campo("Cliente: *",txtDueño));
        JPanel botones=new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT,4,0));botones.setOpaque(false);botones.add(buscarMascota);botones.add(quitarMascota);paciente.add(botones,"aligny bottom,wrap");paciente.add(resumenPaciente,"span 3,growx");jpRegistrarProcedimientos.add(paciente);
        JPanel datos=tarjeta("Intervención","[grow,fill][grow,fill][grow,fill]");
        estadoProgramacion.setEditable(false);estadoProgramacion.setFocusable(false);
        datos.add(campo("Procedimiento: *",jcbProcedimiento));datos.add(campo("Estado:",estadoProgramacion));
        lbMotivo.setText("Motivo: *");campoMotivo=campo(lbMotivo,jcbMotivo);datos.add(campoMotivo,"wrap");jpRegistrarProcedimientos.add(datos);
        JPanel equipo=tarjeta("Equipo profesional","[grow,fill][grow,fill]");
        lbUsuarioAtiende.setVisible(true);lbAnestesiologo.setText("Anestesiólogo: *");
        equipo.add(campo(lbUsuarioAtiende,jcbUsuarioAtiende),"aligny top,growx");campoAnestesia=campo(lbAnestesiologo,jcbAnestesiologo);equipo.add(campoAnestesia,"aligny top,growx,wrap");jpRegistrarProcedimientos.add(equipo);
        JPanel agenda=tarjeta("Fecha y horario","[0:300:320,fill][150!,fill][grow]");
        horarioVisible.setEditable(false);horarioVisible.setFocusable(false);
        horarioVisible.putClientProperty("JTextField.placeholderText","Sin horario seleccionado");
        horarioVisible.putClientProperty("FlatLaf.style","background: $TextField.background");
        EstiloHibrido.botonesPrimarios(elegirHorario);EstiloHibrido.iconosBoton("agendar_internacion.svg",elegirHorario);EstiloHibrido.alturaAcciones(elegirHorario);
        agenda.add(campo("Turno: *",horarioVisible));agenda.add(elegirHorario,"aligny bottom,h 34!");agenda.add(duracionVisible,"aligny bottom");jpRegistrarProcedimientos.add(agenda);
        elegirHorario.addActionListener(e->abrirAgendaProcedimiento());
        jcbUsuarioAtiende.addActionListener(e->{if(!cargandoHorario && (!modoEdicion || EstadoProcedimiento.PENDIENTE==EstadoProcedimiento.fromEtiqueta(procedimiento.getEstado()))){limpiarHorario();}actualizarBotonHorario();});
        jcbEstado.addActionListener(e->actualizarBotonHorario());
        actualizarBotonHorario();
        JPanel cancelar=tarjeta("Cancelación","[grow,fill]");cancelar.add(campo(lbObservacion,jcbObservaciones),"growx");campoCancelacion=cancelar;jpRegistrarProcedimientos.add(cancelar);
        jpBotones.removeAll();jpBotones.setLayout(new MigLayout("insets 0,fillx,gapx 8","[grow][][][]"));jpBotones.add(new JPanel(),"growx");jpBotones.add(btnLimpiar,"h 34!");jpBotones.add(btnCancelar,"w 150!,h 34!");jpBotones.add(btnGuardar,"w 150!,h 34!");
        removeAll();setLayout(new BorderLayout());setBorder(BorderFactory.createEmptyBorder(8,12,8,12));
        JPanel cuerpo=new JPanel(new MigLayout("insets 0,fill,wrap 1,hidemode 3,gapy 6","[grow,fill]","[][][][grow,fill]"));cuerpo.setOpaque(false);
        cuerpo.add(jpHeader,"growx");cuerpo.add(jpRegistrarProcedimientos,"growx");cuerpo.add(jpBotones,"growx");cuerpo.add(jpListaProcedimientos,"grow");add(cuerpo,BorderLayout.CENTER);
        setMinimumSize(new Dimension(0,0));actualizarPacienteVisible();syncObservacionesPorEstado();
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jpHeader = new javax.swing.JPanel();
        lbInternaciones = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        lbBusqueda = new javax.swing.JLabel();
        lbBuscar = new javax.swing.JLabel();
        txtBusqueda = new javax.swing.JTextField();
        btnNuevo = new javax.swing.JButton();
        btnEditar = new javax.swing.JButton();
        jcbPacienteFiltro = new javax.swing.JComboBox<>();
        lbPacienteFiltro = new javax.swing.JLabel();
        jpRegistrarProcedimientos = new javax.swing.JPanel();
        lbRegistarIngresos = new javax.swing.JLabel();
        jSeparator4 = new javax.swing.JSeparator();
        jcbPaciente = new javax.swing.JComboBox<>();
        lbPaciente = new javax.swing.JLabel();
        lbFechaIngreso = new javax.swing.JLabel();
        jdcFechaDeIngreso = new com.toedter.calendar.JDateChooser();
        lbProcedimiento = new javax.swing.JLabel();
        lbMotivo = new javax.swing.JLabel();
        lbUsuarioAtiende = new javax.swing.JLabel();
        lbAnestesiologo = new javax.swing.JLabel();
        lbDueño = new javax.swing.JLabel();
        txtDueño = new javax.swing.JTextField();
        lbHora = new javax.swing.JLabel();
        spinnerHora = new javax.swing.JSpinner();
        jcbMotivo = new javax.swing.JComboBox<>();
        jSeparator2 = new javax.swing.JSeparator();
        jLabel3 = new javax.swing.JLabel();
        jcbEstado = new javax.swing.JComboBox<>();
        lbObservacion = new javax.swing.JLabel();
        jcbObservaciones = new javax.swing.JComboBox<>();
        jcbAnestesiologo = new javax.swing.JComboBox<>();
        jcbUsuarioAtiende = new javax.swing.JComboBox<>();
        jcbProcedimiento = new javax.swing.JComboBox<>();
        jpListaProcedimientos = new javax.swing.JPanel();
        lbListaDePacientes = new javax.swing.JLabel();
        scroll = new javax.swing.JScrollPane();
        tableProcedimientos = new veterinaria.vista.table.AutoTable();
        jSeparator6 = new javax.swing.JSeparator();
        jSeparator7 = new javax.swing.JSeparator();
        jpBotones = new javax.swing.JPanel();
        btnGuardar = new javax.swing.JButton();
        btnCancelar = new javax.swing.JButton();
        btnLimpiar = new javax.swing.JButton();

        lbInternaciones.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbInternaciones.setText("Procedimientos (Ambulatorios y Hospitalizados)");

        lbBusqueda.setText("BUSCAR PACIENTE");

        lbBuscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/veterinaria/icon/png/search.png"))); // NOI18N

        btnNuevo.setText("Nuevo");
        btnNuevo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnNuevoActionPerformed(evt);
            }
        });

        btnEditar.setText("Editar");
        btnEditar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnEditarActionPerformed(evt);
            }
        });

        jcbPacienteFiltro.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Paciente" }));

        lbPacienteFiltro.setText("Paciente:");

        javax.swing.GroupLayout jpHeaderLayout = new javax.swing.GroupLayout(jpHeader);
        jpHeader.setLayout(jpHeaderLayout);
        jpHeaderLayout.setHorizontalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGap(19, 19, 19)
                .addComponent(lbInternaciones)
                .addGap(0, 0, Short.MAX_VALUE))
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jSeparator1))
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGap(21, 21, 21)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addGap(4, 4, 4)
                                .addComponent(lbBuscar)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, 240, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(lbBusqueda))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(lbPacienteFiltro)
                            .addComponent(jcbPacienteFiltro, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnNuevo, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnEditar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
        );
        jpHeaderLayout.setVerticalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addComponent(lbInternaciones)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addComponent(lbBusqueda)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbBuscar)))
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addComponent(lbPacienteFiltro)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jcbPacienteFiltro, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(btnNuevo)
                            .addComponent(btnEditar))))
                .addContainerGap(21, Short.MAX_VALUE))
        );

        lbRegistarIngresos.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbRegistarIngresos.setText("Registrar Procedimientos:");

        lbPaciente.setText("Paciente:");

        lbFechaIngreso.setText("Fecha:");

        lbProcedimiento.setText("Procedimiento:");

        lbMotivo.setText("Motivo:");

        lbUsuarioAtiende.setText("Atiende:");

        lbAnestesiologo.setText("Anestesiólogo:");

        lbDueño.setText("Dueño:");

        txtDueño.setEditable(false);

        lbHora.setText("Hora: *");

        spinnerHora.setModel(new javax.swing.SpinnerDateModel(new java.util.Date(), null, null, java.util.Calendar.HOUR));

        jcbMotivo.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Motivo", "Control de población", "Prevención ", "Comportamiento", "Recomendación veterinaria", "Razones de salud" }));

        jLabel3.setText("Estado:");

        jcbEstado.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Estado", "En Preparación", "En Procedimiento Quirúrgico", "En Recuperación Postquirúrgica", "Dado de Alta", "Procedimiento Cancelado" }));

        lbObservacion.setText("Observación:");

        jcbObservaciones.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Observación", "Condiciones de Salud Inesperadas", "Falta de Autorización", "Problemas con la Anestesia", "Problemas Loggísticos", "Cancelación por parte del Propietario", "No Cumplimiento de las Instrucciones Prequirúrgicas" }));

        jcbAnestesiologo.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar anestesiólogo" }));

        jcbUsuarioAtiende.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar veterinario" }));

        jcbProcedimiento.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Procedimiento", "Castración", "Vacunación", "Fluidoterapia" }));

        javax.swing.GroupLayout jpRegistrarProcedimientosLayout = new javax.swing.GroupLayout(jpRegistrarProcedimientos);
        jpRegistrarProcedimientos.setLayout(jpRegistrarProcedimientosLayout);
        jpRegistrarProcedimientosLayout.setHorizontalGroup(
            jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpRegistrarProcedimientosLayout.createSequentialGroup()
                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jpRegistrarProcedimientosLayout.createSequentialGroup()
                        .addGap(15, 15, 15)
                        .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                                .addComponent(jLabel3)
                                .addGap(198, 198, 198)
                                .addComponent(lbObservacion))
                            .addComponent(lbRegistarIngresos)
                            .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                                .addComponent(jcbEstado, javax.swing.GroupLayout.PREFERRED_SIZE, 230, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jcbObservaciones, javax.swing.GroupLayout.PREFERRED_SIZE, 488, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                    .addComponent(jcbMotivo, 0, 230, Short.MAX_VALUE)
                                    .addComponent(lbPaciente, javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jcbPaciente, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                    .addComponent(lbMotivo, javax.swing.GroupLayout.Alignment.LEADING))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                                        .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(txtDueño, javax.swing.GroupLayout.PREFERRED_SIZE, 230, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(lbDueño)
                                            .addComponent(lbUsuarioAtiende))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                                                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                                    .addComponent(jdcFechaDeIngreso, javax.swing.GroupLayout.PREFERRED_SIZE, 144, javax.swing.GroupLayout.PREFERRED_SIZE)
                                                    .addComponent(lbFechaIngreso))
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                                    .addComponent(spinnerHora, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                                    .addComponent(lbHora))
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                                    .addComponent(lbProcedimiento)
                                                    .addComponent(jcbProcedimiento, javax.swing.GroupLayout.PREFERRED_SIZE, 230, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                            .addComponent(lbAnestesiologo)))
                                    .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                                        .addComponent(jcbUsuarioAtiende, javax.swing.GroupLayout.PREFERRED_SIZE, 230, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(jcbAnestesiologo, javax.swing.GroupLayout.PREFERRED_SIZE, 252, javax.swing.GroupLayout.PREFERRED_SIZE))))))
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jpRegistrarProcedimientosLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jSeparator2))
                    .addComponent(jSeparator4, javax.swing.GroupLayout.Alignment.LEADING))
                .addContainerGap())
        );
        jpRegistrarProcedimientosLayout.setVerticalGroup(
            jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(9, 9, 9)
                .addComponent(lbRegistarIngresos)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator4, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jpRegistrarProcedimientosLayout.createSequentialGroup()
                        .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(lbPaciente)
                            .addComponent(lbDueño))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jcbPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(txtDueño)))
                    .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(lbProcedimiento)
                                    .addComponent(lbHora))
                                .addGap(28, 28, 28))
                            .addGroup(jpRegistrarProcedimientosLayout.createSequentialGroup()
                                .addComponent(lbFechaIngreso)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(spinnerHora, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jcbProcedimiento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                            .addComponent(jdcFechaDeIngreso, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(lbAnestesiologo)
                        .addComponent(lbUsuarioAtiende))
                    .addComponent(lbMotivo, javax.swing.GroupLayout.Alignment.TRAILING))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jcbMotivo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jcbUsuarioAtiende, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jcbAnestesiologo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel3)
                    .addComponent(lbObservacion))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpRegistrarProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jcbEstado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jcbObservaciones, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(35, 35, 35))
        );

        lbListaDePacientes.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbListaDePacientes.setText("Lista de Procedimientos");

        scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableProcedimientos.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "N° de Procedimiento", "Paciente", "Cliente", "Fecha", "Procedimiento", "Motivo", "Cirujano", "Anestesiólogo", "Estado"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                true, false, false, false, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableProcedimientos.setMinimumSize(new java.awt.Dimension(848, 220));
        tableProcedimientos.setPreferredSize(new java.awt.Dimension(848, 220));
        tableProcedimientos.getTableHeader().setReorderingAllowed(false);
        scroll.setViewportView(tableProcedimientos);

        javax.swing.GroupLayout jpListaProcedimientosLayout = new javax.swing.GroupLayout(jpListaProcedimientos);
        jpListaProcedimientos.setLayout(jpListaProcedimientosLayout);
        jpListaProcedimientosLayout.setHorizontalGroup(
            jpListaProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpListaProcedimientosLayout.createSequentialGroup()
                .addGroup(jpListaProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(scroll)
                    .addGroup(jpListaProcedimientosLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jpListaProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator7)
                            .addGroup(jpListaProcedimientosLayout.createSequentialGroup()
                                .addGap(6, 6, 6)
                                .addComponent(lbListaDePacientes)
                                .addGap(0, 855, Short.MAX_VALUE))
                            .addComponent(jSeparator6))))
                .addContainerGap())
        );
        jpListaProcedimientosLayout.setVerticalGroup(
            jpListaProcedimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaProcedimientosLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lbListaDePacientes)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator7, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 150, Short.MAX_VALUE))
        );

        btnGuardar.setText("Guardar");
        btnGuardar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnGuardarActionPerformed(evt);
            }
        });

        btnCancelar.setText("Cancelar");
        btnCancelar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCancelarActionPerformed(evt);
            }
        });

        btnLimpiar.setText("Limpiar");
        btnLimpiar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnLimpiarActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpBotonesLayout = new javax.swing.GroupLayout(jpBotones);
        jpBotones.setLayout(jpBotonesLayout);
        jpBotonesLayout.setHorizontalGroup(
            jpBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpBotonesLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(btnGuardar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnCancelar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnLimpiar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        jpBotonesLayout.setVerticalGroup(
            jpBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpBotonesLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpBotonesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnLimpiar)
                    .addComponent(btnCancelar)
                    .addComponent(btnGuardar))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jpListaProcedimientos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpRegistrarProcedimientos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpBotones, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jpHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpRegistrarProcedimientos, javax.swing.GroupLayout.PREFERRED_SIZE, 226, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpBotones, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpListaProcedimientos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnNuevoActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnNuevoActionPerformed
        modoEdicion = false;
        procedimiento = new Procedimiento();
        limpiarCamposFormulario();
        aplicarModoFormulario();
        jpHeader.setVisible(false);
        jpRegistrarProcedimientos.setVisible(true);
        jpBotones.setVisible(true);
        jpListaProcedimientos.setVisible(false);

        // Defaults para evitar NPE y agilizar carga (clínica chica)
        limpiarHorario();actualizarBotonHorario();

        jpListaProcedimientos.setEnabled(false);
        lbRegistarIngresos.setText("Nuevo procedimiento");
        btnGuardar.setEnabled(sesion!=null && sesion.puede("FormProcedimientos.GUARDAR"));
        SwingUtilities.invokeLater(buscarMascota::requestFocusInWindow);
        btnNuevo.setEnabled(false);
        btnEditar.setEnabled(false);
    }//GEN-LAST:event_btnNuevoActionPerformed

    private void btnEditarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEditarActionPerformed
        String perm = "FormProcedimientos.EDITAR";
        if (sesion != null && sesion.puede(perm)) {
            // 1) Debe haber una fila seleccionada (checkbox o selección normal)
            int filaSeleccionada = obtenerFilaMarcadaView();
            if (filaSeleccionada == -1) {
                filaSeleccionada = tableProcedimientos.getSelectedRow();
            }

            if (filaSeleccionada == -1) {
                JOptionPane.showMessageDialog(
                        this,
                        "Por favor seleccione un procedimiento a EDITAR.",
                        "Advertencia",
                        JOptionPane.WARNING_MESSAGE
                );
                return;
            }

            // 1.1) No permitir editar si el estado está finalizado
            try {
                Object estadoTabla = tableProcedimientos.getModel().getValueAt(tableProcedimientos.convertRowIndexToModel(filaSeleccionada), 9);
                EstadoProcedimiento estado = EstadoProcedimiento.fromEtiqueta(estadoTabla != null ? estadoTabla.toString() : null);
                if (estado != EstadoProcedimiento.PENDIENTE) {
                    JOptionPane.showMessageDialog(
                            this,
                            "No se puede editar un procedimiento en estado '" + (estado != null ? estado.getEtiqueta() : "") + "'.",
                            "Edición no permitida",
                            JOptionPane.WARNING_MESSAGE
                    );
                    return;
                }
            } catch (Exception ignore) {
            }

            modoEdicion = true;

            // 2) Cargar datos del procedimiento seleccionado en el formulario
            if (!editarProcedimientoSeleccionado()) {
                return; // El método ya informa si hubo algún problema
            }

            btnGuardar.setEnabled(sesion!=null && sesion.puede("FormProcedimientos.EDITAR"));
            Application.actualizarEstadoUsuario("EditandoProcedimiento");
            jpRegistrarProcedimientos.setVisible(true);
            jpListaProcedimientos.setVisible(false);
            jpBotones.setVisible(true);
            jpHeader.setVisible(false);

        } else {
            JOptionPane.showMessageDialog(
                    null,
                    "No tienes permisos suficientes para editar procedimientos.",
                    "Acceso restringido",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }//GEN-LAST:event_btnEditarActionPerformed

    
    private String motivoCancelacion() {
        Object valor=jcbObservaciones.isEditable()?jcbObservaciones.getEditor().getItem():jcbObservaciones.getSelectedItem();
        return valor==null?"":valor.toString().strip();
    }

    private boolean validarFormulario() {
        try { spinnerHora.commitEdit(); } catch (java.text.ParseException ex) {
            JOptionPane.showMessageDialog(this,"Ingrese una hora válida en formato HH:mm."); return false;
        }
        if (mascotaSeleccionada == null) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar una mascota.");
            return false;
        }
        if (jdcFechaDeIngreso.getDate() == null || (!modoEdicion && horarioSeleccionado==null)) {
            JOptionPane.showMessageDialog(this, "Debe elegir un horario disponible en la agenda.");
            return false;
        }
        if (jcbProcedimiento.getSelectedItem() == null || ((String) jcbProcedimiento.getSelectedItem()).startsWith("Seleccionar")) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un procedimiento.");
            return false;
        }
        if (esProcedimientoCastracion((String) jcbProcedimiento.getSelectedItem())
                && (jcbMotivo.getSelectedItem() == null || ((String) jcbMotivo.getSelectedItem()).startsWith("Seleccionar"))) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un motivo.");
            return false;
        }
        if (jcbUsuarioAtiende.getSelectedItem() == null || ((String) jcbUsuarioAtiende.getSelectedItem()).startsWith("Seleccionar")) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar el usuario que atiende.");
            return false;
        }
        if (necesitaAnestesia((String) jcbProcedimiento.getSelectedItem())
                && getEstadoSeleccionado()!=EstadoProcedimiento.CANCELADO) {
            EstadoProcedimiento previo=modoEdicion && procedimiento!=null?EstadoProcedimiento.fromEtiqueta(procedimiento.getEstado()):null;
            var externo=anestesiologosExternos.get(jcbAnestesiologo.getSelectedItem());
            boolean requiereNuevo=!modoEdicion || previo==EstadoProcedimiento.PENDIENTE || previo==EstadoProcedimiento.EN_PREPARACION;
            if(requiereNuevo && (externo==null || !externo.isActivo())) {
                JOptionPane.showMessageDialog(this,"Seleccione un anestesiólogo externo activo. Puede registrarlo en Configuración → Profesionales externos.","Profesional requerido",JOptionPane.WARNING_MESSAGE);
                return false;
            }
        }
        EstadoProcedimiento estado = getEstadoSeleccionado();
        if (estado == null || estado == EstadoProcedimiento.SELECCIONAR_ESTADO) {
            JOptionPane.showMessageDialog(this, "Debe seleccionar un estado.");
            return false;
        }
        // Si está cancelado, observación es obligatoria (básico)
        if (estado == EstadoProcedimiento.CANCELADO) {
            String motivo = motivoCancelacion();
            if (!jcbObservaciones.isEnabled() || motivo.isBlank() || motivo.toLowerCase(java.util.Locale.ROOT).startsWith("seleccionar") || motivo.length()>250) {
                JOptionPane.showMessageDialog(this, "Ingrese un motivo de cancelación válido (hasta 250 caracteres).");
                return false;
            }
        }
        return true;
    }

    private static String htmlSeguro(Object valor) {
        return java.util.Objects.toString(valor,"—").replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");
    }
    private String construirConfirmacion(Procedimiento p) {
        boolean nuevo=p.getIdProcedimiento()==null;
        boolean pendiente=EstadoProcedimiento.fromEtiqueta(p.getEstado())==EstadoProcedimiento.PENDIENTE;
        String titulo=nuevo?(pendiente?"Vas a programar un nuevo procedimiento":"Vas a registrar un procedimiento"):"Vas a actualizar el procedimiento N.º "+p.getIdProcedimiento();
        String paciente=p.getMascota().getNombre()+" ("+p.getMascota().getEspecie()+" - "+p.getMascota().getRaza()+")";
        var df=java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        var hf=java.time.format.DateTimeFormatter.ofPattern("HH:mm");
        String turno=p.getFechaIngreso().format(df)+" | "+p.getHora().format(hf)+(horarioSeleccionado==null?"":" - "+horarioSeleccionado.getHoraFin().format(hf));
        StringBuilder sb=new StringBuilder("<html><div style='width:340px'><b>").append(htmlSeguro(titulo)).append("</b><br><br>");
        sb.append("<b>Cliente:</b> ").append(htmlSeguro(txtDueño.getText())).append("<br>");
        sb.append("<b>Paciente:</b> ").append(htmlSeguro(paciente)).append("<br>");
        sb.append("<b>Procedimiento:</b> ").append(htmlSeguro(p.getProcedimiento())).append("<br>");
        if(p.getMotivo()!=null)sb.append("<b>Motivo:</b> ").append(htmlSeguro(p.getMotivo())).append("<br>");
        sb.append("<b>Turno:</b> ").append(htmlSeguro(turno)).append("<br>");
        sb.append("<b>").append(esProcedimientoCastracion(p.getProcedimiento())?"Cirujano":"Profesional responsable").append(":</b> ").append(htmlSeguro(p.getUsuarioAtiende())).append("<br>");
        if(p.getAnestesiologo()!=null)sb.append("<b>Anestesiólogo:</b> ").append(htmlSeguro(p.getAnestesiologo())).append(p.getAnestesiologoExterno()==null?"":" — Matr. "+htmlSeguro(p.getAnestesiologoExterno().getMatricula())).append("<br>");
        sb.append("<b>Estado:</b> ").append(htmlSeguro(p.getEstado())).append("<br>");
        sb.append("<b>Atención:</b> ").append(p.getHospitalizacion()==null?"Ambulatoria":"Hospitalización N.º "+p.getHospitalizacion().getIdHospitalizacion()).append("<br>");
        if(p.getObservaciones()!=null&&!p.getObservaciones().isBlank())sb.append("<b>Motivo de cancelación:</b> ").append(htmlSeguro(p.getObservaciones())).append("<br>");
        return sb.append("<br>¿Confirmás ").append(nuevo?"el registro":"los cambios").append("?</div></html>").toString();
    }

private void btnGuardarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnGuardarActionPerformed
    if (!validarFormulario()) {
        return;
    }
    if (mascotaSeleccionada != null) {
        String user = Application.getNombreApellidoUsuarioLogeado();
        procedimiento.setUsuarioGestion(user);
        procedimiento.setMascota(mascotaSeleccionada);
        procedimiento.setCliente(mascotaSeleccionada.getCliente());
        procedimiento.setFechaIngreso(jdcFechaDeIngreso.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
        procedimiento.setHora(((Date) spinnerHora.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalTime().truncatedTo(java.time.temporal.ChronoUnit.MINUTES));
        procedimiento.setSlot(horarioSeleccionado);
        procedimiento.setProcedimiento((String) jcbProcedimiento.getSelectedItem());
        boolean esCastracion = esProcedimientoCastracion((String) jcbProcedimiento.getSelectedItem());
        procedimiento.setMotivo(esCastracion ? (String) jcbMotivo.getSelectedItem() : null);
        procedimiento.setUsuarioAtiende((String) jcbUsuarioAtiende.getSelectedItem());
        boolean anestesia=necesitaAnestesia((String)jcbProcedimiento.getSelectedItem());
        var externo=anestesia?anestesiologosExternos.get(jcbAnestesiologo.getSelectedItem()):null;
        if(!anestesia){procedimiento.setAnestesiologoExterno(null);procedimiento.setAnestesiologo(null);}
        else if(externo!=null){procedimiento.setAnestesiologoExterno(externo);procedimiento.setAnestesiologo(veterinaria.servicio.TratamientoProfesionalService.nombreExterno(externo));}
        // Si se cierra un registro legado, conservar el texto original y no inventar la asociación.
        EstadoProcedimiento estado = getEstadoSeleccionado();
        procedimiento.setEstado(estado != null ? estado.getEtiqueta() : null);
        procedimiento.setObservaciones((String) jcbObservaciones.getSelectedItem());

        if (jcbObservaciones.isEnabled()) {
            procedimiento.setObservaciones(motivoCancelacion());
        } else {
            procedimiento.setObservaciones(null); // No guarda observaciones si no está habilitado
        }

        // Mantener el vínculo histórico aunque el paciente ya haya recibido el alta.
        if (procedimiento.getIdProcedimiento()==null) {
            procedimiento.setHospitalizacion(estado==EstadoProcedimiento.PENDIENTE?null:hospitalizacionActivaSeleccionada);
        } else if (procedimiento.getHospitalizacion()==null && hospitalizacionActivaSeleccionada!=null
                && estado!=EstadoProcedimiento.PENDIENTE && estado!=EstadoProcedimiento.CANCELADO) {
            int vincular=JOptionPane.showConfirmDialog(this,
                    "El paciente tiene una hospitalización activa. ¿Vincular este procedimiento a ese episodio de observación?",
                    "Vincular a hospitalización",JOptionPane.YES_NO_OPTION);
            if(vincular==JOptionPane.YES_OPTION) procedimiento.setHospitalizacion(hospitalizacionActivaSeleccionada);
        }

        int opcion=JOptionPane.showConfirmDialog(this,construirConfirmacion(procedimiento),
                "Confirmar procedimiento",JOptionPane.YES_NO_OPTION,JOptionPane.QUESTION_MESSAGE);

        if (opcion != JOptionPane.YES_OPTION) {
            return; // Mantiene el formulario abierto
        }

        try {
            if (procedimiento.getIdProcedimiento() == null) {
                procedimientoControlador.crearProcedimiento(procedimiento);
                JOptionPane.showMessageDialog(this,"<html><b>Procedimiento registrado correctamente.</b><br>Los datos se guardaron en VetPRO.</html>","Registro confirmado",JOptionPane.INFORMATION_MESSAGE);
            } else {
                procedimientoControlador.actualizarProcedimiento(procedimiento);
                JOptionPane.showMessageDialog(this,"<html><b>Procedimiento actualizado correctamente.</b><br>Los cambios quedaron registrados.</html>","Actualización confirmada",JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (veterinaria.persistencia.ProcedimientoDAO.ProcedimientoDuplicadoException e) {
            String aviso="<html><div style='width:340px'><b>El paciente ya tiene un procedimiento registrado.</b><br><br>"
                +"<b>Paciente:</b> "+htmlSeguro(mascotaSeleccionada.getNombre())+"<br>"
                +"<b>Procedimiento existente:</b><br>"+htmlSeguro(e.getDetalle())
                +"<br><br>No se creó un nuevo registro. Volverás al listado para consultar o editar el procedimiento existente.</div></html>";
            JOptionPane.showMessageDialog(this,aviso,"Procedimiento existente",JOptionPane.WARNING_MESSAGE);
            volverAlListado();return;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Procedimiento no guardado", JOptionPane.WARNING_MESSAGE);
            return;
        }
        volverAlListado();
    }
    }//GEN-LAST:event_btnGuardarActionPerformed

    private void btnCancelarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarActionPerformed
        volverAlListado();
    }//GEN-LAST:event_btnCancelarActionPerformed

    private void volverAlListado(){
        modoEdicion=false;procedimiento=new Procedimiento();
        limpiarCamposFormulario();aplicarModoFormulario();
        jpRegistrarProcedimientos.setVisible(false);jpBotones.setVisible(false);
        jpHeader.setVisible(true);jpListaProcedimientos.setEnabled(true);jpListaProcedimientos.setVisible(true);
        btnNuevo.setEnabled(sesion!=null&&sesion.puede("FormProcedimientos.NUEVO"));
        cargarProcedimientosEnTabla();paginas.limpiarSeleccion();actualizarAcciones();
        revalidate();repaint();SwingUtilities.invokeLater(txtBusqueda::requestFocusInWindow);
    }
    private void btnLimpiarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLimpiarActionPerformed
        limpiarCamposFormulario();
        aplicarModoFormulario();
    }//GEN-LAST:event_btnLimpiarActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnCancelar;
    private javax.swing.JButton btnEditar;
    private javax.swing.JButton btnGuardar;
    private javax.swing.JButton btnLimpiar;
    private javax.swing.JButton btnNuevo;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator4;
    private javax.swing.JSeparator jSeparator6;
    private javax.swing.JSeparator jSeparator7;
    private javax.swing.JComboBox<String> jcbAnestesiologo;
    private javax.swing.JComboBox<String> jcbEstado;
    private javax.swing.JComboBox<String> jcbMotivo;
    private javax.swing.JComboBox<String> jcbObservaciones;
    private javax.swing.JComboBox<String> jcbPaciente;
    private javax.swing.JComboBox<String> jcbPacienteFiltro;
    private javax.swing.JComboBox<String> jcbProcedimiento;
    private javax.swing.JComboBox<String> jcbUsuarioAtiende;
    private com.toedter.calendar.JDateChooser jdcFechaDeIngreso;
    private javax.swing.JPanel jpBotones;
    private javax.swing.JPanel jpHeader;
    private javax.swing.JPanel jpListaProcedimientos;
    private javax.swing.JPanel jpRegistrarProcedimientos;
    private javax.swing.JLabel lbAnestesiologo;
    private javax.swing.JLabel lbBuscar;
    private javax.swing.JLabel lbBusqueda;
    private javax.swing.JLabel lbDueño;
    private javax.swing.JLabel lbFechaIngreso;
    private javax.swing.JLabel lbHora;
    private javax.swing.JLabel lbInternaciones;
    private javax.swing.JLabel lbListaDePacientes;
    private javax.swing.JLabel lbMotivo;
    private javax.swing.JLabel lbObservacion;
    private javax.swing.JLabel lbPaciente;
    private javax.swing.JLabel lbPacienteFiltro;
    private javax.swing.JLabel lbProcedimiento;
    private javax.swing.JLabel lbRegistarIngresos;
    private javax.swing.JLabel lbUsuarioAtiende;
    private javax.swing.JScrollPane scroll;
    private javax.swing.JSpinner spinnerHora;
    private javax.swing.JTable tableProcedimientos;
    private javax.swing.JTextField txtBusqueda;
    private javax.swing.JTextField txtDueño;
    // End of variables declaration//GEN-END:variables
}
