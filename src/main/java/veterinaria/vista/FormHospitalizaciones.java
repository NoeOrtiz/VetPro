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
import veterinaria.util.GestorTablas;
import veterinaria.vista.table.TableGradientCell;
import veterinaria.vista.table.TableGradientCheckBoxRenderer;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.time.format.DateTimeFormatter;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JOptionPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.RowFilter;
import javax.swing.SpinnerDateModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import veterinaria.controlador.HospitalizacionControlador;
import veterinaria.controlador.ClienteControlador;
import veterinaria.controlador.MascotaControlador;
import veterinaria.entidad.AgendaSlot;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.Hospitalizacion;
import veterinaria.entidad.Mascota;
import veterinaria.entidad.Usuario;
import veterinaria.persistencia.UsuarioDAO;
import veterinaria.util.ManejoTablas;
import veterinaria.util.SesionUsuario;
import veterinaria.util.UtilidadesTabla;
import veterinaria.vista.application.Application;
import veterinaria.util.AppLog;
import veterinaria.util.PermisoUI;
import veterinaria.util.ui.HistoriaEventoAbrible;
import veterinaria.util.ui.ClienteMascotaSelector;
import veterinaria.util.Constantes;
import veterinaria.servicio.AgendaSlotService;
import veterinaria.servicio.ConfiguracionService;
import veterinaria.servicio.HospitalizacionService;
import java.util.Calendar;
import java.time.LocalDateTime;

import javax.swing.SwingUtilities;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteService;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.vista.componentes.RegistroHospitalizacionDialog;
import veterinaria.util.enums.EstadoHospitalizacion;

public class FormHospitalizaciones extends javax.swing.JPanel implements HistoriaEventoAbrible, veterinaria.util.ui.ConfiguracionEditable {
    private final veterinaria.util.ui.ProteccionBorrador proteccionBorrador=new veterinaria.util.ui.ProteccionBorrador();
    @Override public void iniciarSeguimientoBorrador(){proteccionBorrador.observar(jpAgendarHospitalizacion,jpRegistrarIngresos,jpAltaPaciente);}
    @Override public boolean confirmarSalidaBorrador(){return !proteccionBorrador.hayCambios()||veterinaria.util.ui.ConfiguracionEditable.confirmar(this);}


    private final ClienteControlador clienteControlador = new ClienteControlador();
    private ClienteMascotaSelector clienteMascotaSelector;
    private final MascotaControlador mascotaControlador = new MascotaControlador();
    private Mascota mascotaSeleccionada;
    private Hospitalizacion hospitalizacion = new Hospitalizacion();
    private final HospitalizacionControlador hospitalizacionControlador = new HospitalizacionControlador();
    private final HospitalizacionService hospitalizacionService = new HospitalizacionService();
    private final AgendaSlotService agendaSlotService = new AgendaSlotService();
    private final ConfiguracionService configService = new ConfiguracionService();
    private List<Usuario> listaVeterinarios = new ArrayList<>();
    private boolean actualizandoFormulario = false;
    private boolean modoEdicion = false;
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private boolean modoUrgencia = false;
    private TableRowSorter<TableModel> sorterHospitalizaciones;
    private final Map<Integer, TableCellRenderer> originalColumnRenderers = new HashMap<>();
    private SesionUsuario sesion = Application.getSesionUsuario();
    private PaginacionTablas paginas;
    private final Map<Integer, Hospitalizacion> hospitalizacionesVisibles = new HashMap<>();
    private final JButton ingresoUrgente=new JButton("Ingreso urgente"), limpiarBusqueda=new JButton("Limpiar");
    private final JComboBox<String> modalidad=new JComboBox<>(new String[]{"Observación"});
    private final JTextField clienteVisible=new JTextField(), pacienteVisible=new JTextField();
    private final JButton buscarCliente=new JButton("Buscar mascota"), quitarCliente=new JButton("Quitar selección");
    private JPanel campoVet,campoFecha,campoTurno,datosUrgencia,campoVetUrgente,tarjetaMotivo,campoModalidad,campoMotivo;
    private boolean mostrarModalidad;
    private final JTextField veterinarioUrgenteVisible=new JTextField(), fechaUrgenteVisible=new JTextField(), horaUrgenteVisible=new JTextField();
    private final JLabel tituloIngresoUrgente=new JLabel("Gestión de hospitalizaciones");
    private final JLabel resumenAlta=new JLabel(), resumenPaciente=new JLabel("Seleccioná un paciente");
    private final JLabel ayudaModalidad=new JLabel();
    private final JLabel etiquetaVeterinario=new JLabel("Veterinario previsto: *");
    private final JTextField horarioVisible=new JTextField();
    private final JButton elegirHorario=new JButton("Elegir horario");

    public FormHospitalizaciones() {
        initComponents();
        configurarPresentacion();
        try {
            tableHospitalizaciones.setPreferredSize(null);
            tableHospitalizaciones.setMinimumSize(null);
            tableHospitalizaciones.setMaximumSize(null);
            tableHospitalizaciones.setFillsViewportHeight(true);
        } catch (Exception ignore) {
        }
        PermisoUI.aplicar(this);
        initRenderers();
        initListeners();
        configurarSpinnerFechaHoraAlta();

        configurarRestriccionFechaAlta();

        jpAgendarHospitalizacion.setVisible(false);
        jpRegistrarIngresos.setVisible(false);
        jpAltaPaciente.setVisible(false);
        jpButtonPanel.setVisible(false);

        btnVerRegistro.addActionListener(e -> btnVerRegistroAction());
        initFiltroEstado();cargarCombosBoxs();configurarSpinnerHora(null);llenarComboBoxMotivos();cargarComboVeterinarios();initListenersAgenda();
        cargarHospitalizacionesEnTabla();mostrarSoloListado();SwingUtilities.invokeLater(txtBusqueda::requestFocusInWindow);
    }

    /**
     * Abre una hospitalización puntual desde Historia Clínica (modo lectura).
     */
    @Override
    public void abrirDetallePorId(Integer refId) {
        if (refId == null) {
            return;
        }

        Hospitalizacion h=hospitalizacionControlador.buscarHospitalizacionPorId(refId);
        if(h==null || !permiso("VER")){JOptionPane.showMessageDialog(this,"No se encontró el registro o no tiene permiso para consultarlo.");return;}
        RegistroHospitalizacionDialog.mostrar(SwingUtilities.getWindowAncestor(this),h);
    }

    private Integer buscarFilaPorId(Integer idHospitalizacion) {
        try {
            for (int viewRow = 0; viewRow < tableHospitalizaciones.getRowCount(); viewRow++) {
                int modelRow = tableHospitalizaciones.convertRowIndexToModel(viewRow);
                Object val = tableHospitalizaciones.getModel().getValueAt(modelRow, 1); // ID col 1
                if (val != null && idHospitalizacion.toString().equals(val.toString())) {
                    return viewRow;
                }
            }
        } catch (Exception ignore) {
        }
        return null;
    }

    private void bloquearLecturaDetalle() {
        try {
            // Ocultar acciones del header (evita edición desde historial)
            deshabilitarHeader();

            // Botonera inferior
            btnGuardar.setEnabled(false);
            btnCancelar.setEnabled(true);

            // Campos
            jcbClienteDueño.setEnabled(false);
            jcbPaciente.setEnabled(false);
            jcbMotivo.setEnabled(false);
            jcbVeterinario.setEnabled(false);
            jdcFechaTurnoHospitalizacion.setEnabled(false);
            jdcFechaDeIngreso.setEnabled(false);
            jcbTurnoExtracion.setEnabled(false);
        } catch (Exception ignore) {
        }
    }

    private void initListenersAgenda() {
        // Cambio de fecha (BUSCAR TURNO) -> sincronizar y refrescar turnos
        jdcFechaTurnoHospitalizacion.addPropertyChangeListener("date", new PropertyChangeListener() {
            @Override
            public void propertyChange(PropertyChangeEvent evt) {
                if (actualizandoFormulario) {
                    return;
                }
                try {
                    Date d = jdcFechaTurnoHospitalizacion.getDate();
                    actualizandoFormulario = true;
                    jdcFechaDeIngreso.setDate(d);
                    actualizandoFormulario = false;

                    if (d != null && getVeterinarioSeleccionado() != null) {
                        LocalDate f = d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
                        cargarTurnosComboParaFechaHospitalizacion(f);
                    } else {
                        limpiarTurnosComboHospitalizacion();
                    }
                } catch (Exception ignore) {
                    actualizandoFormulario = false;
                }
            }
        });

        // Cambio de fecha (Ingreso) -> sincronizar con BUSCAR TURNO (por si el usuario toca la otra)
        jdcFechaDeIngreso.addPropertyChangeListener("date", new PropertyChangeListener() {
            @Override
            public void propertyChange(PropertyChangeEvent evt) {
                if (actualizandoFormulario) {
                    return;
                }
                try {
                    Date d = jdcFechaDeIngreso.getDate();
                    actualizandoFormulario = true;
                    jdcFechaTurnoHospitalizacion.setDate(d);
                    actualizandoFormulario = false;

                    if (d != null && getVeterinarioSeleccionado() != null) {
                        LocalDate f = d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
                        cargarTurnosComboParaFechaHospitalizacion(f);
                    } else {
                        limpiarTurnosComboHospitalizacion();
                    }
                } catch (Exception ignore) {
                    actualizandoFormulario = false;
                }
            }
        });

        // Cambio de veterinario -> refrescar turnos con la fecha actual
        jcbVeterinario.addActionListener(e -> {
            if (actualizandoFormulario) {
                return;
            }
            try {
                Date d = (jdcFechaTurnoHospitalizacion.getDate() != null) ? jdcFechaTurnoHospitalizacion.getDate() : jdcFechaDeIngreso.getDate();
                if (d != null && getVeterinarioSeleccionado() != null) {
                    LocalDate f = d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
                    cargarTurnosComboParaFechaHospitalizacion(f);
                } else {
                    limpiarTurnosComboHospitalizacion();
                }
            } catch (Exception ignore) {
            }
        });

        // Cambio de turno -> reflejar hora en spinner (solo visual)
        jcbTurnoExtracion.addActionListener(e -> {
            if (actualizandoFormulario) {
                return;
            }
            try {
                AgendaSlot s = getSlotSeleccionadoCombo();
                if (s != null) {
                    configurarSpinnerHora(s.getHoraInicio());
                }
            } catch (Exception ignore) {
            }
        });
    }

    private void cargarCombosBoxs() {
        // Unificado: selección Cliente -> Mascota (mismo helper para todos los formularios)
        if (clienteMascotaSelector == null) {
            clienteMascotaSelector = new ClienteMascotaSelector(
                    jcbClienteDueño,
                    jcbPaciente,
                    clienteControlador,
                    mascotaControlador,
                    (m) -> { mascotaSeleccionada = m; actualizarResumenPaciente(); }
            );
            clienteMascotaSelector.init();
        } else {
            clienteMascotaSelector.reset();
        }
    }

    private String nombreCliente(Cliente c) {
        if (c == null) {
            return "";
        }
        if (c.getPersona() != null) {
            String n = c.getPersona().getNombre() != null ? c.getPersona().getNombre().trim() : "";
            String a = c.getPersona().getApellido() != null ? c.getPersona().getApellido().trim() : "";
            String full = (n + " " + a).trim();
            if (!full.isBlank()) {
                return full;
            }
        }
        if (c.getRazonSocial() != null && !c.getRazonSocial().isBlank()) {
            return c.getRazonSocial();
        }
        return (c.getIdCliente() != null) ? ("Cliente #" + c.getIdCliente()) : "Cliente";
    }

    private void initRenderers() {
        // Dueños: muestra nombre/apellido o razón social
        jcbClienteDueño.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Cliente) {
                    setText(nombreCliente((Cliente) value));
                } else if (value != null) {
                    setText(value.toString());
                } else {
                    setText("");
                }
                return this;
            }
        });

        // Mascotas: Nombre (Especie/Raza)
        jcbPaciente.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Mascota) {
                    setText(nombreMascota((Mascota) value));
                } else if (value != null) {
                    setText(value.toString());
                } else {
                    setText("");
                }
                return this;
            }
        });

        // Turnos: HH:mm - HH:mm (y marca Actual si corresponde)
        jcbTurnoExtracion.setRenderer(new javax.swing.DefaultListCellRenderer() {
            final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm");

            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof AgendaSlot) {
                    AgendaSlot s = (AgendaSlot) value;
                    String label = (s.getHoraInicio() != null ? s.getHoraInicio().format(fmt) : "")
                            + " - " + (s.getHoraFin() != null ? s.getHoraFin().format(fmt) : "");
                    if (hospitalizacion != null && hospitalizacion.getSlot() != null
                            && hospitalizacion.getSlot().getIdSlot() != null
                            && hospitalizacion.getSlot().getIdSlot().equals(s.getIdSlot())) {
                        label += " (Actual)";
                    }
                    setText(label);
                } else if (value != null) {
                    setText(value.toString());
                } else {
                    setText("");
                }
                return this;
            }
        });
    }

    private String safe(String s) {
        return (s == null) ? "" : s.trim();
    }

    private String clienteSortKey(Cliente c) {
        if (c == null) {
            return "";
        }
        if (c.getPersona() != null) {
            String a = safe(c.getPersona().getApellido());
            String n = safe(c.getPersona().getNombre());
            String key = (a + " " + n).trim();
            if (!key.isBlank()) {
                return key;
            }
        }
        if (c.getRazonSocial() != null && !c.getRazonSocial().isBlank()) {
            return c.getRazonSocial().trim();
        }
        return (c.getIdCliente() != null) ? ("Cliente " + c.getIdCliente()) : "Cliente";
    }

    private String nombreMascota(Mascota m) {
        if (m == null) {
            return "";
        }
        String nombre = safe(m.getNombre());
        if (nombre.isBlank()) {
            nombre = (m.getIdMascota() != null) ? ("Mascota #" + m.getIdMascota()) : "Mascota";
        }
        String especie = safe(m.getEspecie());
        String raza = safe(m.getRaza());
        if (especie.isBlank() && raza.isBlank()) {
            return nombre;
        }
        if (especie.isBlank()) {
            especie = "-";
        }
        if (raza.isBlank()) {
            raza = "-";
        }
        return nombre + " (" + especie + "/" + raza + ")";
    }

    private void limpiarComboMascotas() {
        DefaultComboBoxModel<Object> modelMascotas = new DefaultComboBoxModel<>();
        modelMascotas.addElement("Seleccionar Mascota");
        jcbPaciente.setModel(modelMascotas);
        mascotaSeleccionada = null;
    }

    private Cliente getClienteSeleccionado() {
        Object item = jcbClienteDueño.getSelectedItem();
        return (item instanceof Cliente) ? (Cliente) item : null;
    }

    private Mascota getMascotaSeleccionadaCombo() {
        Object item = jcbPaciente.getSelectedItem();
        return (item instanceof Mascota) ? (Mascota) item : null;
    }

    private void cargarMascotasParaCliente(Cliente c) {
        limpiarComboMascotas();
        if (c == null || c.getIdCliente() == null) {
            return;
        }

        List<Mascota> todas = mascotaControlador.buscarTodasLasMascotas();
        if (todas == null) {
            return;
        }

        List<Mascota> filtradas = new ArrayList<>();
        for (Mascota m : todas) {
            try {
                if (m != null && m.getCliente() != null && c.getIdCliente().equals(m.getCliente().getIdCliente())) {
                    filtradas.add(m);
                }
            } catch (Exception ignore) {
            }
        }

        filtradas.sort((a, b) -> safe(a != null ? a.getNombre() : "").compareToIgnoreCase(safe(b != null ? b.getNombre() : "")));

        DefaultComboBoxModel<Object> modelMascotas = new DefaultComboBoxModel<>();
        modelMascotas.addElement("Seleccionar Mascota");
        for (Mascota m : filtradas) {
            modelMascotas.addElement(m); // ID interno oculto
        }
        jcbPaciente.setModel(modelMascotas);
    }

    private void seleccionarClienteEnComboPorId(Integer idCliente) {
        if (idCliente == null) {
            jcbClienteDueño.setSelectedIndex(0);
            return;
        }
        for (int i = 0; i < jcbClienteDueño.getItemCount(); i++) {
            Object it = jcbClienteDueño.getItemAt(i);
            if (it instanceof Cliente) {
                Cliente c = (Cliente) it;
                if (idCliente.equals(c.getIdCliente())) {
                    jcbClienteDueño.setSelectedIndex(i);
                    return;
                }
            }
        }
        jcbClienteDueño.setSelectedIndex(0);
    }

    private void seleccionarMascotaEnComboPorId(Integer idMascota) {
        if (idMascota == null) {
            jcbPaciente.setSelectedIndex(0);
            return;
        }
        for (int i = 0; i < jcbPaciente.getItemCount(); i++) {
            Object it = jcbPaciente.getItemAt(i);
            if (it instanceof Mascota) {
                Mascota m = (Mascota) it;
                if (idMascota.equals(m.getIdMascota())) {
                    jcbPaciente.setSelectedIndex(i);
                    mascotaSeleccionada = m;
                    return;
                }
            }
        }
        jcbPaciente.setSelectedIndex(0);
        mascotaSeleccionada = null;
    }

    private void cargarComboVeterinarios() {
        try {
            listaVeterinarios = new UsuarioDAO().obtenerUsuariosVeterinarios();
            DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
            model.addElement("Seleccione veterinario");
            for (Usuario u : listaVeterinarios) {
                model.addElement(nombreCompletoUsuario(u));
            }
            jcbVeterinario.setModel(model);

            jcbVeterinario.addActionListener(e -> {
                if (actualizandoFormulario) {
                    return;
                }
                try {
                    if (jdcFechaDeIngreso.getDate() != null) {
                        LocalDate f = jdcFechaDeIngreso.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
                        cargarTurnosComboParaFechaHospitalizacion(f);
                    } else {
                        limpiarTurnosComboHospitalizacion();
                    }
                } catch (Exception ignore) {
                }
            });
        } catch (Exception e) {
            jcbVeterinario.setModel(new DefaultComboBoxModel<>(new String[]{"Seleccione veterinario"}));
        }
    }

    /** Selección explícita del profesional clínico para operaciones hechas por administración. */
    private Usuario seleccionarProfesionalOperacion(String operacion) {
        if (hospitalizacionService.esVeterinario()) return sesion.getUsuario();
        java.util.List<Usuario> profesionales = new UsuarioDAO().obtenerUsuariosVeterinarios();
        if (profesionales.isEmpty()) {
            JOptionPane.showMessageDialog(this,"No hay veterinarios activos habilitados.","Profesional requerido",JOptionPane.WARNING_MESSAGE);
            return null;
        }
        javax.swing.JComboBox<String> opciones = new javax.swing.JComboBox<>();
        opciones.addItem("Seleccione veterinario");
        for (Usuario u : profesionales) opciones.addItem(nombreCompletoUsuario(u));
        javax.swing.JPanel panel = new javax.swing.JPanel(new net.miginfocom.swing.MigLayout("insets 4,fillx,wrap 1","[grow,fill]"));
        panel.add(new javax.swing.JLabel("Veterinario que "+operacion+": *"));
        panel.add(opciones,"growx");
        panel.add(new javax.swing.JLabel("El usuario administrativo quedará identificado en auditoría."));
        while (JOptionPane.showConfirmDialog(this,panel,"Profesional responsable",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION) {
            if (opciones.getSelectedIndex()>0) return profesionales.get(opciones.getSelectedIndex()-1);
            JOptionPane.showMessageDialog(this,"Seleccione el veterinario responsable.","Profesional requerido",JOptionPane.WARNING_MESSAGE);
        }
        return null;
    }

    private Usuario getVeterinarioSeleccionado() {
        int idx = jcbVeterinario.getSelectedIndex();
        if (idx <= 0) {
            return null;
        }
        int mapIndex = idx - 1;
        if (mapIndex < 0 || mapIndex >= listaVeterinarios.size()) {
            return null;
        }
        return listaVeterinarios.get(mapIndex);
    }

    private String nombreCompletoUsuario(Usuario u) {
        if (u == null) {
            return "";
        }
        try {
            if (u.getPersona() != null) {
                String nombre = (u.getPersona().getNombre() != null) ? u.getPersona().getNombre().trim() : "";
                String apellido = (u.getPersona().getApellido() != null) ? u.getPersona().getApellido().trim() : "";
                String full = (nombre + " " + apellido).trim();
                if (!full.isBlank()) {
                    return full;
                }
            }
        } catch (Exception ignore) {
        }
        return (u.getNombreUsuario() != null) ? u.getNombreUsuario() : "";
    }

    private void seleccionarVeterinarioEnComboPorId(Integer idVet) {
        if (idVet == null) {
            jcbVeterinario.setSelectedIndex(0);
            return;
        }
        for (int i = 0; i < listaVeterinarios.size(); i++) {
            Usuario u = listaVeterinarios.get(i);
            if (u != null && u.getIdUsuario() != null && u.getIdUsuario().equals(idVet)) {
                jcbVeterinario.setSelectedIndex(i + 1);
                return;
            }
        }
        jcbVeterinario.setSelectedIndex(0);
    }

    private boolean esDiaHabilitadoHospitalizacion(LocalDate fecha) {
        if (fecha == null) {
            return false;
        }
        String diasCsv = configService.getString(
                ConfiguracionService.KEY_DIAS_HABILITADOS_HOSPITALIZACION,
                ConfiguracionService.DEFAULT_DIAS_HABILITADOS_HOSPITALIZACION
        );
        int dayValue = fecha.getDayOfWeek().getValue();
        if (diasCsv == null || diasCsv.trim().isEmpty()) {
            return false;
        }
        String[] parts = diasCsv.split(",");
        for (String p : parts) {
            try {
                if (Integer.parseInt(p.trim()) == dayValue) {
                    return true;
                }
            } catch (Exception ignore) {
            }
        }
        return false;
    }

    private void limpiarTurnosComboHospitalizacion() {
        DefaultComboBoxModel<Object> model = new DefaultComboBoxModel<>();
        model.addElement("Seleccione horario");
        jcbTurnoExtracion.setModel(model);
        lbTurnoExtraccion.setText("Turno: *");
        actualizarHorario();
    }

    private void cargarTurnosComboParaFechaHospitalizacion(LocalDate fecha) {
        Usuario vet = getVeterinarioSeleccionado();
        if (fecha == null || vet == null) {
            limpiarTurnosComboHospitalizacion();
            return;
        }

        if (!esDiaHabilitadoHospitalizacion(fecha)) {
            limpiarTurnosComboHospitalizacion();
            if (!modoUrgencia) {
                JOptionPane.showMessageDialog(this, "El día seleccionado no está habilitado para Hospitalización.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                AppLog.info(FormHospitalizaciones.class, "Modo Urgencia True");
                return;
            }
        }

        Long idSlotActual = (hospitalizacion != null && hospitalizacion.getSlot() != null) ? hospitalizacion.getSlot().getIdSlot() : null;
        List<AgendaSlot> slots = agendaSlotService.listarParaEdicion(fecha, vet, idSlotActual);

        DefaultComboBoxModel<Object> model = new DefaultComboBoxModel<>();
        model.addElement("Seleccione horario");

        int selectIndex = 0;
        int idx = 0;
        for (AgendaSlot s : slots) {
            idx++;
            model.addElement(s); // ID interno oculto (AgendaSlot)
            if (idSlotActual != null && idSlotActual.equals(s.getIdSlot())) {
                selectIndex = idx;
            }
        }

        jcbTurnoExtracion.setModel(model);
        jcbTurnoExtracion.setSelectedIndex(selectIndex);
        actualizarHorario();
    }

    private AgendaSlot getSlotSeleccionadoCombo() {
        Object item = jcbTurnoExtracion.getSelectedItem();
        return (item instanceof AgendaSlot) ? (AgendaSlot) item : null;
    }

    private void llenarComboBoxMotivos() {
        jcbMotivo.removeAllItems();
        jcbMotivo.addItem("Seleccione un motivo");
        jcbMotivo.addItem("Observación clínica");
        jcbMotivo.addItem("Deshidratación");
        jcbMotivo.addItem("Fluidoterapia / observación");
        jcbMotivo.addItem("Infecciones");
        jcbMotivo.addItem("Observación por Intoxicación");
        jcbMotivo.addItem("ACV");
        jcbMotivo.addItem("Accidente o trauma");
        jcbMotivo.addItem("Dificultad para respirar");
        jcbMotivo.addItem("Heridas o sangrado");
        jcbMotivo.setSelectedIndex(0);

    }

    private void limpiarCamposFormulario() {
        jcbClienteDueño.setSelectedIndex(0);clienteVisible.setText("");quitarCliente.setEnabled(false);jcbPaciente.setEnabled(false);
        limpiarComboMascotas();
        mascotaSeleccionada = null;
        actualizarResumenPaciente();
        llenarComboBoxMotivos();
        configurarSpinnerHora(null);
        jdcFechaDeIngreso.setDate(null);
        spFechaHoraAlta.setValue(new Date());
        taDiagnosticoHospitalizacion.setText("");
        taTratamiento.setText("");
        jcbVeterinario.setSelectedIndex(0);
        limpiarTurnosComboHospitalizacion();
    }

    private void initFiltroEstado() {
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
        model.addElement("Activos");
        model.addElement("Todos");
        model.addElement(Constantes.ESTADO_HOSPITALIZACION_PENDIENTE);
        model.addElement(Constantes.ESTADO_HOSPITALIZACION_INTERNADO);
        model.addElement(Constantes.ESTADO_HOSPITALIZACION_ALTA);
        model.addElement(Constantes.ESTADO_HOSPITALIZACION_CANCELADO);
        jcbFiltroEstado.setModel(model);
        jcbFiltroEstado.setSelectedItem("Activos");
    }

    private void mostrarSoloListado() {
        jpHeader.setVisible(true);
        jpAgendarHospitalizacion.setVisible(false);
        jpRegistrarIngresos.setVisible(false);
        jpAltaPaciente.setVisible(false);
        jpButtonPanel.setVisible(false);
        jpListaHospitalizaciones.setVisible(true);
        modoEdicion=false;modoUrgencia=false;
        aplicarModoUrgenciaUI(false);
        btnAgendarHospitalizacion.setVisible(true);
        btnAgendarHospitalizacion.setEnabled(permiso("GUARDAR"));
        ingresoUrgente.setEnabled(hospitalizacionService.puedeRegistrarIngreso());
        paginas.limpiarSeleccion();
        actualizarBotonesPorSeleccion();
    }

    private void configurarUIEdicionSimple(boolean esEdicion) {
        // En este formulario sólo se agenda/edita: fecha, veterinario, turno y motivo.
        modoEdicion=esEdicion;
        aplicarModoUrgenciaUI(false);
        prepararModalidades(esEdicion?hospitalizacion.getModalidad():"Observación");
        buscarCliente.setEnabled(!esEdicion);quitarCliente.setEnabled(!esEdicion && jcbClienteDueño.getSelectedIndex()>0);
        lbTituloAgendaHospitalizacion.setText(esEdicion?"Editar ingreso programado":"Agendar ingreso");
        btnGuardar.setText("Guardar");EstiloHibrido.iconosBoton("guardar_disquete.svg",btnGuardar);btnGuardar.setEnabled(permiso(esEdicion?"EDITAR":"GUARDAR"));btnLimpiar.setVisible(!esEdicion);
        if(!esEdicion) SwingUtilities.invokeLater(buscarCliente::requestFocusInWindow);
        jpHeader.setVisible(false);
        jpAgendarHospitalizacion.setVisible(true);
        jpButtonPanel.setVisible(true);
        jpRegistrarIngresos.setVisible(false);
        jpAltaPaciente.setVisible(false);

        // Campos no editables en edición
        jcbClienteDueño.setEnabled(false);
        jcbPaciente.setEnabled(false);

        // Permitidos
        jcbMotivo.setEnabled(true);
        jcbVeterinario.setEnabled(true);
        jdcFechaTurnoHospitalizacion.setEnabled(true);
        jdcFechaDeIngreso.setEnabled(true);
        jcbTurnoExtracion.setEnabled(true);
        elegirHorario.setEnabled(getVeterinarioSeleccionado()!=null);
        actualizarHorario(); actualizarResumenPaciente();

        // No se usan en este flujo
        taDiagnosticoHospitalizacion.setEnabled(false);
        taTratamiento.setEnabled(false);
        spHoraHospitalizacion.setEnabled(false);
        spFechaHoraAlta.setEnabled(false);
    }

    private void deshabilitarHeader() {
        // En vez de deshabilitar, ocultamos botones del header para limpiar la UI
        btnAgendarHospitalizacion.setVisible(false);
        btnEditarHospitalizacion.setVisible(false);
        btnCancelarHospitalizacion.setVisible(false);
        btnRegistrarIngresoHospitalizacion.setVisible(false);
        btnAltaPacienteHospitalizacion.setVisible(false);
        btnVerRegistro.setVisible(false);
        btnImprimirRegistro.setVisible(false);
        jpHeader.revalidate();
        jpHeader.repaint();
    }

    private boolean entrarModoEdicionPorEstado(String estado) {

        if (Constantes.ESTADO_HOSPITALIZACION_ALTA.equals(estado)
                || Constantes.ESTADO_HOSPITALIZACION_CANCELADO.equals(estado)) {
            JOptionPane.showMessageDialog(
                    this,
                    "No se puede editar una hospitalización en estado \"" + estado + "\".",
                    "Edición no permitida",
                    JOptionPane.WARNING_MESSAGE
            );
            return false;
        }

        modoEdicion = true;
        deshabilitarHeader();

        // En edición se oculta el listado y se usa el panel de botones
        jpListaHospitalizaciones.setVisible(false);
        jpButtonPanel.setVisible(true);

        jpAgendarHospitalizacion.setVisible(true);
        jpAltaPaciente.setVisible(false);

        if (Constantes.ESTADO_HOSPITALIZACION_INTERNADO.equals(estado)) {
            jpRegistrarIngresos.setVisible(true);
        } else {
            jpRegistrarIngresos.setVisible(false);
        }
        return true;
    }

    private int filaSeleccionadaHospitalizacion() {
        for(int fila=0;fila<tableHospitalizaciones.getRowCount();fila++)
            if(Boolean.TRUE.equals(tableHospitalizaciones.getValueAt(fila,0)))return fila;
        return -1;
    }

    private String getEstadoSeleccionado() {
        int viewRow = filaSeleccionadaHospitalizacion();
        if (viewRow < 0) {
            return null;
        }
        int modelRow = tableHospitalizaciones.convertRowIndexToModel(viewRow);
        Object estadoObj = tableHospitalizaciones.getModel().getValueAt(modelRow, 10);
        return (estadoObj != null) ? estadoObj.toString() : null;
    }

    private boolean permiso(String accion){return sesion!=null && sesion.getUsuario()!=null && sesion.puede("FormHospitalizaciones") && ("VER".equals(accion)||sesion.puede("FormHospitalizaciones."+accion));}
    private JButton[] accionesHospital(){return new JButton[]{btnVerRegistro,btnEditarHospitalizacion,btnRegistrarIngresoHospitalizacion,btnAltaPacienteHospitalizacion,btnCancelarHospitalizacion,btnImprimirRegistro};}
    private void ocultarBotonesHeaderContextuales(){for(JButton b:accionesHospital()){b.setVisible(true);b.setEnabled(false);}}
    private void refrescarHeader(){jpHeader.revalidate();jpHeader.repaint();}
    private void actualizarBotonesPorSeleccion(){
        ocultarBotonesHeaderContextuales();
        if(modoEdicion||!jpListaHospitalizaciones.isVisible())return;
        int f=filaSeleccionadaHospitalizacion();if(f<0)return;
        String estado=java.util.Objects.toString(tableHospitalizaciones.getModel().getValueAt(tableHospitalizaciones.convertRowIndexToModel(f),10),"");
        boolean p=Constantes.ESTADO_HOSPITALIZACION_PENDIENTE.equals(estado),i=Constantes.ESTADO_HOSPITALIZACION_INTERNADO.equals(estado);
        btnVerRegistro.setEnabled(permiso("VER"));btnImprimirRegistro.setEnabled(permiso("IMPRIMIR"));btnEditarHospitalizacion.setEnabled(p&&permiso("EDITAR"));
        boolean ingresoVigente=false;
        if(p){
            // Usar los datos ya cargados para evitar consultas bloqueantes al seleccionar.
            // El servicio vuelve a validar el ingreso contra MySQL al registrar la operación.
            Hospitalizacion h=hospitalizacionesVisibles.get((Integer)tableHospitalizaciones.getModel().getValueAt(tableHospitalizaciones.convertRowIndexToModel(f),1));
            ingresoVigente=HospitalizacionService.horarioDeIngresoAlcanzado(h);
        }
        btnRegistrarIngresoHospitalizacion.setEnabled(p&&ingresoVigente&&hospitalizacionService.puedeRegistrarIngreso());
        String fechaProgramada=java.util.Objects.toString(tableHospitalizaciones.getModel().getValueAt(tableHospitalizaciones.convertRowIndexToModel(f),4),"");
        btnRegistrarIngresoHospitalizacion.setToolTipText(!p?"Seleccioná un ingreso pendiente":!hospitalizacionService.puedeRegistrarIngreso()?"No tenés permiso para registrar el ingreso":!ingresoVigente?"Disponible desde el "+fechaProgramada:null);
        btnAltaPacienteHospitalizacion.setEnabled(i&&hospitalizacionService.puedeRegistrarAlta());btnCancelarHospitalizacion.setEnabled(p&&hospitalizacionService.puedeCancelarIngreso());
    }
    private void initListeners(){
        jcbFiltroEstado.addActionListener(e->aplicarFiltros());
        tableHospitalizaciones.putClientProperty("vetpro.seleccion.rapida", Boolean.TRUE);
        new ManejoTablas().asegurarSeleccionUnica(tableHospitalizaciones);
        GestorTablas.instalarSeleccion(tableHospitalizaciones,this::actualizarBotonesPorSeleccion);
        tableHospitalizaciones.getRowSorter().addRowSorterListener(e->SwingUtilities.invokeLater(this::actualizarBotonesPorSeleccion));
        spFechaHoraAlta.addChangeListener(e->{if(!actualizandoFormulario)corregirFechaAltaSiEsPasado();});
    }

    private void configurarSpinnerFechaHoraAlta() {
        try {
            SpinnerDateModel model = new SpinnerDateModel(new Date(), null, null, Calendar.MINUTE);
            spFechaHoraAlta.setModel(model);
            spFechaHoraAlta.setEditor(new JSpinner.DateEditor(spFechaHoraAlta, "dd-MM-yyyy HH:mm"));
            if (spFechaHoraAlta.getValue() == null) {
                spFechaHoraAlta.setValue(new Date());
            }
            spFechaHoraAlta.setEnabled(false);
        } catch (Exception ignore) {
        }
    }

    private void configurarRestriccionFechaAlta() {
        try {
            Date hoy = dateDesdeLocalDate(LocalDate.now()); // 00:00 de hoy
            SpinnerDateModel model = (SpinnerDateModel) spFechaHoraAlta.getModel();
            model.setStart(hoy);
            model.setEnd(null);

            Date actual = (Date) spFechaHoraAlta.getValue();
            if (actual == null || normalizarFecha(actual).before(hoy)) {
                spFechaHoraAlta.setValue(hoy);
            }
        } catch (Exception ignore) {
        }

    }

    private void corregirFechaAltaSiEsPasado() {
        try {
            Date hoy = dateDesdeLocalDate(LocalDate.now());
            SpinnerDateModel model = (SpinnerDateModel) spFechaHoraAlta.getModel();
            model.setStart(hoy);
            model.setEnd(null);

            Date sel = (Date) spFechaHoraAlta.getValue();
            if (sel != null && normalizarFecha(sel).before(hoy)) {
                spFechaHoraAlta.setValue(hoy);
                JOptionPane.showMessageDialog(this,
                        "La fecha/hora de alta no puede ser anterior a la fecha actual.",
                        "Fecha inválida",
                        JOptionPane.WARNING_MESSAGE);
            }
        } catch (Exception ignore) {
        }

    }

    private Date dateDesdeLocalDate(LocalDate ld) {
        return Date.from(ld.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private Date normalizarFecha(Date d) {
        if (d == null) {
            return null;
        }
        LocalDate ld = d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        return dateDesdeLocalDate(ld);
    }

    private void aplicarFiltros(){
        if(paginas==null)return;
        String estado=java.util.Objects.toString(jcbFiltroEstado.getSelectedItem(),"Activos");
        paginas.limpiarSeleccion();
        paginas.establecerFiltroAdicional(f->{String a=java.util.Objects.toString(tableHospitalizaciones.getModel().getValueAt(f,10),"");
        return "Todos".equals(estado)||("Activos".equals(estado)?Constantes.ESTADO_HOSPITALIZACION_PENDIENTE.equals(a)||Constantes.ESTADO_HOSPITALIZACION_INTERNADO.equals(a):estado.equals(a));});
        actualizarBotonesPorSeleccion();
    }

    private void cacheOriginalRenderersIfNeeded() {
        if (!originalColumnRenderers.isEmpty()) {
            return;
        }
        int[] cols = new int[]{2, 3, 4, 5, 10};
        for (int c : cols) {
            try {
                TableCellRenderer r = tableHospitalizaciones.getColumnModel().getColumn(c).getCellRenderer();
                originalColumnRenderers.put(c, r); // puede ser null
            } catch (Exception ignore) {
            }
        }
    }

    private void aplicarRendererBusqueda(String query) {
        cacheOriginalRenderersIfNeeded();
        int[] cols = new int[]{2, 3, 4, 5, 10};
        TableCellRenderer r = new ResaltarCoincidenciasRenderer(query, cols);
        for (int c : cols) {
            try {
                tableHospitalizaciones.getColumnModel().getColumn(c).setCellRenderer(r);
            } catch (Exception ignore) {
            }
        }
    }

    private void restaurarRendererBusqueda() {
        cacheOriginalRenderersIfNeeded();
        for (Map.Entry<Integer, TableCellRenderer> e : originalColumnRenderers.entrySet()) {
            try {
                tableHospitalizaciones.getColumnModel().getColumn(e.getKey()).setCellRenderer(e.getValue());
            } catch (Exception ignore) {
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

    private void actualizarTabla() {
        tableHospitalizaciones.getModel().addTableModelListener(e -> {
            if (e.getColumn() == 0 && !isUpdating) {
                isUpdating = true;
                int rowCount = tableHospitalizaciones.getRowCount();
                for (int i = 0; i < rowCount; i++) {
                    if (i != e.getFirstRow() && Boolean.TRUE.equals(tableHospitalizaciones.getValueAt(i, 0))) {
                        tableHospitalizaciones.setValueAt(false, i, 0);
                    }
                }
                isUpdating = false;
            }
        });
    }

    private void cargarHospitalizacionesEnTabla() {
        paginas.limpiarSeleccion();
        DefaultTableModel model=(DefaultTableModel)tableHospitalizaciones.getModel();
        model.setRowCount(0);
        hospitalizacionesVisibles.clear();
        List<Hospitalizacion> hospitalizaciones = new java.util.ArrayList<>(
                hospitalizacionControlador.obtenerTodasLasHospitalizacion());
        // Orden cronológico antes de paginar, usando fechas reales (no texto dd/MM/yyyy).
        hospitalizaciones.sort(java.util.Comparator
                .comparing(Hospitalizacion::getFechaIngreso, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))
                .thenComparing(Hospitalizacion::getHora, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))
                .thenComparing(Hospitalizacion::getIdHospitalizacion, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())));

        for (Hospitalizacion hospitalizacion : hospitalizaciones) {
            String fechaIngreso = (hospitalizacion.getFechaIngreso() != null) ? hospitalizacion.getFechaIngreso().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "—";
            String hora = (hospitalizacion.getHora() != null) ? hospitalizacion.getHora().format(DateTimeFormatter.ofPattern("HH:mm")) : "";
            String fechaHora = fechaIngreso + " " + hora;
            //String fechaAlta = (hospitalizacion.getFechaAlta() != null) ? hospitalizacion.getFechaAlta().toString() : "Aún hospitalizado";
            //String fechaRango = fechaIngreso + " - " + fechaAlta;
            String nombreMascota = (hospitalizacion.getMascota() != null) ? hospitalizacion.getMascota().getNombre() : "Sin mascota";

            String cliente = "Sin cliente";
            if (hospitalizacion.getCliente() != null && hospitalizacion.getCliente().getPersona() != null) {
                cliente = hospitalizacion.getCliente().getPersona().getNombre() + " " + hospitalizacion.getCliente().getPersona().getApellido();
            }
            String vet = "Sin veterinario";
            if (hospitalizacion.getVeterinario() != null && hospitalizacion.getVeterinario().getPersona() != null) {
                vet = hospitalizacion.getVeterinario().getPersona().getNombre() + " " + hospitalizacion.getVeterinario().getPersona().getApellido();
            }
            String fechaAltaStr = renderFechaAltaSegunEstado(hospitalizacion);

            Object[] fila = {
                false,
                hospitalizacion.getIdHospitalizacion(),
                nombreMascota,
                cliente,
                fechaHora,
                //hospitalizacion.getFechaIngreso(),
                hospitalizacion.getMotivo(),
                hospitalizacion.getDiagnostico(),
                hospitalizacion.getTratamiento(),
                vet,
                //fechaRango,
                fechaAltaStr,
                hospitalizacion.getEstado(),hospitalizacion.getModalidad(),hospitalizacion.estadoVisible()
            };
            hospitalizacionesVisibles.put(hospitalizacion.getIdHospitalizacion(), hospitalizacion);
            model.addRow(fila);
        }
        aplicarFiltros();
    }

    /**
     * Renderiza la columna "Fecha Alta" respetando el estado funcional del
     * flujo: - Pendiente -> "Aún No Hospitalizado" (si no hay fechaAlta) -
     * Internado -> "Aún hospitalizado" (si no hay fechaAlta) - Alta medica->
     * fecha formateada (si faltara, "-") - Cancelado -> "-" (independiente de
     * fechaAlta)
     */
    private String renderFechaAltaSegunEstado(Hospitalizacion h) {
        if (h == null) {
            return "-";
        }

        EstadoHospitalizacion estado = EstadoHospitalizacion.fromEtiqueta(h.getEstado());

        // Cancelado: siempre guion medio
        if (estado == EstadoHospitalizacion.CANCELADO) {
            return "-";
        }

        // Alta médica: debería tener fecha; si no, guion medio
        if (estado == EstadoHospitalizacion.ALTA) {
            return formatFechaAlta(h.getFechaAlta(), "-");
        }

        // Pendiente / Internado (o estado desconocido): depende de fechaAlta
        if (h.getFechaAlta() == null) {
            if (estado == EstadoHospitalizacion.PENDIENTE) {
                return "—";
            }
            if (estado == EstadoHospitalizacion.INTERNADO) {
                return "—";
            }
            // Fallback seguro si el estado viene null o distinto
            return "Aún hospitalizado";
        }

        // Si hay fechaAlta, mostrarla formateada (aunque el estado esté inconsistente)
        return formatFechaAlta(h.getFechaAlta(), h.getFechaAlta().toString());
    }

    private boolean fechaAltaPosteriorOIgualAlIngreso(LocalDateTime fechaHoraAlta) {
        if (fechaHoraAlta == null || hospitalizacion == null || hospitalizacion.getFechaIngreso() == null) {
            return true;
        }
        LocalTime horaIngreso = hospitalizacion.getHora() != null ? hospitalizacion.getHora() : LocalTime.MIN;
        LocalDateTime fechaHoraIngreso = LocalDateTime.of(hospitalizacion.getFechaIngreso(), horaIngreso);
        return !fechaHoraAlta.isBefore(fechaHoraIngreso);
    }

    private String formatFechaAlta(java.time.LocalDateTime fechaAlta, String fallback) {
        if (fechaAlta == null) {
            return fallback;
        }
        try {
            java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
            return fechaAlta.format(f);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private void configurarSpinnerHora(LocalTime value) {
        SpinnerDateModel model = new SpinnerDateModel();
        spHoraHospitalizacion.setModel(model);

        JSpinner.DateEditor timeEditor = new JSpinner.DateEditor(spHoraHospitalizacion, "HH:mm");
        spHoraHospitalizacion.setEditor(timeEditor);

        if (value != null) {
            LocalDate hoy = LocalDate.now();
            Date fechaConHora = Date.from(value.atDate(hoy).atZone(ZoneId.systemDefault()).toInstant());
            spHoraHospitalizacion.setValue(fechaConHora);
        } else {
            spHoraHospitalizacion.setValue(new Date());
        }
    }

    private LocalTime getHoraSpinnerHospitalizacion() {
        try {
            Object v = spHoraHospitalizacion.getValue();
            if (v instanceof Date) {
                Date d = (Date) v;
                return d.toInstant().atZone(ZoneId.systemDefault()).toLocalTime()
                        .withSecond(0).withNano(0);
            }
        } catch (Exception ignore) {
        }
        return null;
    }

    /**
     * Ajusta el formulario según modo urgencia. - En urgencia, el turno NO es
     * obligatorio y se omiten restricciones de agenda.
     */
    private void aplicarModoUrgenciaUI(boolean urgencia) {
        try {
            jcbTurnoExtracion.setEnabled(!urgencia);campoVet.setVisible(true);campoFecha.setVisible(false);campoTurno.setVisible(!urgencia);elegirHorario.setVisible(!urgencia);datosUrgencia.setVisible(urgencia);
            campoVetUrgente.setVisible(false);tituloIngresoUrgente.setVisible(urgencia);
            etiquetaVeterinario.setText(urgencia?"Veterinario responsable: *":"Veterinario previsto: *");
            acomodarMotivo(urgencia);
            if(urgencia && hospitalizacionService.esVeterinario()){seleccionarVeterinarioEnComboPorId(sesion.getUsuario().getIdUsuario());jcbVeterinario.setEnabled(false);}else jcbVeterinario.setEnabled(true);
            elegirHorario.setEnabled(!urgencia && getVeterinarioSeleccionado()!=null);
            // En urgencia, mantenemos visible la fecha pero el turno deja de ser obligatorio.
            lbTurnoExtraccion.setText(urgencia ? "Turno:" : "Turno: *");

            if (urgencia) {
                // Selección por defecto
                if (jcbTurnoExtracion.getItemCount() > 0) {
                    jcbTurnoExtracion.setSelectedIndex(0);
                }
            }
        } catch (Exception ignore) {
        }
    }

    private boolean editarHospitalizacionSeleccionada() {
        boolean bRetorno = false;
        int viewRow = filaSeleccionadaHospitalizacion();

        if (viewRow >= 0) {
            int modelRow = tableHospitalizaciones.convertRowIndexToModel(viewRow);
            Integer idHospitalizacion = (Integer) tableHospitalizaciones.getModel().getValueAt(modelRow, 1);
            hospitalizacion = hospitalizacionControlador.buscarHospitalizacionPorId(idHospitalizacion);

            if (hospitalizacion != null) {
                actualizandoFormulario = true;
                mascotaSeleccionada = hospitalizacion.getMascota();

// Asegurar que la mascota tenga su Dueño cargado (HospitalizacionDAO puede no traer m.cliente en algunas versiones)
                try {
                    if (mascotaSeleccionada != null
                            && mascotaSeleccionada.getIdMascota() != null
                            && (mascotaSeleccionada.getCliente() == null
                            || mascotaSeleccionada.getCliente().getIdCliente() == null)) {

                        Mascota recargada = mascotaControlador.buscarMascotaPorId(mascotaSeleccionada.getIdMascota());
                        if (recargada != null) {
                            mascotaSeleccionada = recargada;
                            hospitalizacion.setMascota(recargada);
                        }
                    }
                } catch (Exception ignore) {
                }

// Dueño + Mascota
                Cliente dueño = null;
                try {
                    if (hospitalizacion.getCliente() != null && hospitalizacion.getCliente().getIdCliente() != null) {
                        dueño = hospitalizacion.getCliente();
                    } else if (mascotaSeleccionada != null && mascotaSeleccionada.getCliente() != null) {
                        dueño = mascotaSeleccionada.getCliente();
                    }
                } catch (Exception ignore) {
                }

// Cargar y seleccionar en combos (reutilizando selector, si está inicializado)
                Integer idCliente = (dueño != null) ? dueño.getIdCliente() : null;
                Integer idMascota = (mascotaSeleccionada != null) ? mascotaSeleccionada.getIdMascota() : null;

                if (clienteMascotaSelector != null) {
                    clienteMascotaSelector.seleccionarPorIds(idCliente, idMascota);
                    // Mantener variable local para validaciones/guardado
                    mascotaSeleccionada = clienteMascotaSelector.getMascotaSeleccionada();
                } else {
                    if (dueño != null) {
                        seleccionarClienteEnComboPorId(idCliente);
                        cargarMascotasParaCliente(dueño);
                    } else {
                        jcbClienteDueño.setSelectedIndex(0);
                        limpiarComboMascotas();
                    }
                    if (idMascota != null) {
                        seleccionarMascotaEnComboPorId(idMascota);
                    }
                }
                if (hospitalizacion.getFechaIngreso() != null) {
                    Date fechaIngreso = Date.from(hospitalizacion.getFechaIngreso().atStartOfDay(ZoneId.systemDefault()).toInstant());
                    jdcFechaDeIngreso.setDate(fechaIngreso);
                    jdcFechaTurnoHospitalizacion.setDate(fechaIngreso);
                } else {
                    jdcFechaDeIngreso.setDate(null);
                    jdcFechaTurnoHospitalizacion.setDate(null);
                }

                configurarSpinnerHora(hospitalizacion.getHora());
                llenarComboBoxMotivos();
                String motivoHistorico = hospitalizacion.getMotivo();
                if (motivoHistorico != null && ((javax.swing.DefaultComboBoxModel<String>)jcbMotivo.getModel()).getIndexOf(motivoHistorico)<0)
                    jcbMotivo.addItem(motivoHistorico);
                jcbMotivo.setSelectedItem(motivoHistorico);
                taDiagnosticoHospitalizacion.setText(hospitalizacion.getDiagnostico() != null ? hospitalizacion.getDiagnostico() : "");
                taTratamiento.setText(hospitalizacion.getTratamiento() != null ? hospitalizacion.getTratamiento() : "");

                // Fecha/Hora de alta (si existe). Si no, dejamos la actual.
                if (hospitalizacion.getFechaAlta() != null) {
                    try {
                        Date dAlta = Date.from(hospitalizacion.getFechaAlta().atZone(ZoneId.systemDefault()).toInstant());
                        spFechaHoraAlta.setValue(dAlta);
                    } catch (Exception ignore) {
                    }
                } else {
                    spFechaHoraAlta.setValue(new Date());
                }

                if (hospitalizacion.getVeterinario() != null) {
                    seleccionarVeterinarioEnComboPorId(hospitalizacion.getVeterinario().getIdUsuario());
                } else {
                    jcbVeterinario.setSelectedIndex(0);
                }
                // refrescar turnos para incluir el actual
                if (hospitalizacion.getFechaIngreso() != null && getVeterinarioSeleccionado() != null) {
                    if (!Constantes.ESTADO_HOSPITALIZACION_INTERNADO
                            .equals(hospitalizacion.getEstado())) {
                        cargarTurnosComboParaFechaHospitalizacion(
                                hospitalizacion.getFechaIngreso()
                        );
                    }
                } else {
                    limpiarTurnosComboHospitalizacion();
                }

                actualizandoFormulario = false;

                bRetorno = true;
            } else {
                JOptionPane.showMessageDialog(null, "No se encontró la Hospitalización seleccionada.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            }
        } else {
            JOptionPane.showMessageDialog(null, "¡Debe seleccionar una Hospitalización a editar!", "Advertencia", JOptionPane.WARNING_MESSAGE);
        }
        return bRetorno;
    }

    private String solicitarMotivoCancelacion(Hospitalizacion h) {
        javax.swing.JPanel contenido = new javax.swing.JPanel(new net.miginfocom.swing.MigLayout("insets 4, fillx, wrap 1", "[grow,fill]"));
        contenido.add(new javax.swing.JLabel("¿Desea cancelar el ingreso N.º "+h.getIdHospitalizacion()+" de "+h.getMascota().getNombre()+"?"));
        contenido.add(new javax.swing.JLabel("Motivo de cancelación: *"));
        javax.swing.JTextArea motivo = new javax.swing.JTextArea(4, 34);
        motivo.setLineWrap(true); motivo.setWrapStyleWord(true);
        contenido.add(new javax.swing.JScrollPane(motivo), "growx");
        javax.swing.JLabel ayuda = new javax.swing.JLabel("Se guardará en la ficha y en auditoría. Máximo 500 caracteres.");
        contenido.add(ayuda);
        javax.swing.JButton volver = new javax.swing.JButton("Volver");
        javax.swing.JButton confirmar = new javax.swing.JButton("Confirmar cancelación");
        // Mismo aspecto que Cancelar y Guardar del formulario principal.
        volver.putClientProperty("FlatLaf.styleClass", "hibridoCancelar");
        volver.setContentAreaFilled(true);
        volver.setBorderPainted(true);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", volver);
        EstiloHibrido.botonesPrimarios(confirmar);
        EstiloHibrido.iconosBoton("guardar_disquete.svg", confirmar);
        EstiloHibrido.alturaAcciones(volver, confirmar);
        confirmar.setEnabled(false);

        javax.swing.JPanel cuerpo = new javax.swing.JPanel(new net.miginfocom.swing.MigLayout(
                "insets 16, fillx, wrap 1, gapy 8", "[grow,fill]"));
        cuerpo.add(contenido, "growx");
        javax.swing.JPanel acciones = new javax.swing.JPanel(new net.miginfocom.swing.MigLayout(
                "insets 0, fillx, gapx 8", "[grow][150!][190!]"));
        acciones.setOpaque(false);
        acciones.add(volver, "cell 1 0, growx, h 34!");
        acciones.add(confirmar, "cell 2 0, growx, h 34!");
        cuerpo.add(acciones, "growx");
        javax.swing.JDialog dialogo = new javax.swing.JDialog(
                javax.swing.SwingUtilities.getWindowAncestor(this), "Cancelar ingreso",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        dialogo.setContentPane(cuerpo);
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialogo.pack();
        dialogo.setResizable(false);
        EstiloHibrido.centrarDialogo(dialogo);
        final boolean[] aceptado = {false};
        motivo.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void actualizar() {
                String valor = motivo.getText().strip();
                confirmar.setEnabled(!valor.isEmpty() && valor.length() <= 500);
                ayuda.setText(valor.length()>500?"El motivo supera los 500 caracteres.":"Se guardará en la ficha y en auditoría. Máximo 500 caracteres.");
            }
            public void insertUpdate(javax.swing.event.DocumentEvent e) { actualizar(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { actualizar(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { actualizar(); }
        });
        volver.addActionListener(e -> dialogo.dispose());
        confirmar.addActionListener(e -> { if(confirmar.isEnabled()) { aceptado[0]=true; dialogo.dispose(); } });
        javax.swing.SwingUtilities.invokeLater(motivo::requestFocusInWindow);
        dialogo.setVisible(true);
        dialogo.dispose();
        return aceptado[0] ? motivo.getText().strip() : null;
    }

    private boolean eliminarHospitalizacionSeleccionada() {
        int viewRow = filaSeleccionadaHospitalizacion();

        if (viewRow != -1) {
            int modelRow = tableHospitalizaciones.convertRowIndexToModel(viewRow);
            Integer idHospitalizacion = (Integer) tableHospitalizaciones.getModel().getValueAt(modelRow, 1);
            hospitalizacion = hospitalizacionControlador.buscarHospitalizacionPorId(idHospitalizacion);

            if (hospitalizacion != null) {
                String motivo = solicitarMotivoCancelacion(hospitalizacion);
                if (motivo == null) return false;
                try {
                    boolean ok = hospitalizacionService.cancelarIngreso(hospitalizacion.getIdHospitalizacion(), motivo);
                    if (ok) {
                        JOptionPane.showMessageDialog(this, "Hospitalización cancelada con éxito.", "Información", JOptionPane.INFORMATION_MESSAGE);
                        return true;
                    }
                    JOptionPane.showMessageDialog(this, "No se pudo cancelar el ingreso. Verifique el estado y los permisos.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(this, "No se pudo cancelar el ingreso: "+e.getMessage(), "Advertencia", JOptionPane.WARNING_MESSAGE);
                }
            } else {
                JOptionPane.showMessageDialog(this, "La Hospitalización seleccionada no se encontró.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            }
        } else {
            JOptionPane.showMessageDialog(this, "Por favor, seleccione una hospitalización para cancelar.", "Advertencia", JOptionPane.WARNING_MESSAGE);
        }
        return false;
    }

    private void configurarPresentacion() {
        lbInternaciones.setText("Hospitalización");
        EstiloHibrido.tituloPrincipal(lbInternaciones);
        EstiloHibrido.titulos(lbTituloAgendaHospitalizacion, lbRegistarIngresos, lbAltaPaciente, lbListaDeHospitalizaciones);
        lbBusqueda.setText("Buscar paciente");
        lbListaDeHospitalizaciones.setText("Hospitalizaciones registradas");
        EstiloHibrido.botonesPrimarios(btnAgendarHospitalizacion, btnGuardar);
        EstiloHibrido.botonesSecundarios(btnRegistrarIngresoHospitalizacion, btnAltaPacienteHospitalizacion, btnEditarHospitalizacion, btnVerRegistro, btnImprimirRegistro, btnCancelar);
        EstiloHibrido.botonesPeligro(btnCancelarHospitalizacion);
        EstiloHibrido.botonesSutiles(btnLimpiar);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", btnLimpiar);
        EstiloHibrido.iconosBoton("nuevo_usuario.svg", btnAgendarHospitalizacion);
        EstiloHibrido.iconosBoton("ver_recibo.svg", btnVerRegistro);
        EstiloHibrido.iconosBoton("imprimir_recibo.svg", btnImprimirRegistro);
        EstiloHibrido.alturaAcciones(btnAgendarHospitalizacion, btnGuardar);
        EstiloHibrido.alturaAcciones(btnRegistrarIngresoHospitalizacion, btnAltaPacienteHospitalizacion, btnEditarHospitalizacion, btnVerRegistro, btnImprimirRegistro, btnCancelar);
        EstiloHibrido.alturaAcciones(btnCancelarHospitalizacion);
        EstiloHibrido.alturaAcciones(btnLimpiar);
        tableHospitalizaciones.putClientProperty("FlatLaf.styleClass", "hibridoTabla");
        configurarDisenoSamuel();
    }

    private JPanel tarjeta(String titulo,String columnas){
        JPanel p=new JPanel(new MigLayout("insets 5 10,fillx,gapx 10,gapy 3,hidemode 3",columnas));p.putClientProperty("FlatLaf.styleClass","tarjeta");
        JLabel l=new JLabel(titulo);l.setFont(l.getFont().deriveFont(Font.BOLD));p.add(l,"span,wrap");return p;
    }
    private JPanel campo(String titulo,JComponent componente){
        JPanel p=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 3","[grow,fill]"));p.setOpaque(false);p.add(new JLabel(titulo));p.add(componente,"h 34!");return p;
    }
    private void prepararModalidades(String elegida){
        mostrarModalidad=configService.getBoolean("HOSPITALIZACION_PERMITIR_INTERNACION",false);
        String anterior=elegida==null||elegida.isBlank()?"Observación":elegida;
        modalidad.removeAllItems();
        modalidad.addItem("Observación");
        if(mostrarModalidad)modalidad.addItem("Internación");
        // Conservar la clasificación de episodios existentes sin recodificar sus datos.
        if(!"Observación".equals(anterior) && !(mostrarModalidad && "Internación".equals(anterior))) modalidad.addItem(anterior);
        modalidad.setSelectedItem(anterior);
        modalidad.setEnabled(mostrarModalidad);
        actualizarAyudaModalidad();
        acomodarMotivo(modoUrgencia);
    }

    private void acomodarMotivo(boolean urgencia){
        if(tarjetaMotivo==null || campoModalidad==null || campoMotivo==null || campoVet==null || campoTurno==null)return;
        MigLayout layout=(MigLayout)tarjetaMotivo.getLayout();
        campoModalidad.setVisible(mostrarModalidad);
        ayudaModalidad.setVisible(mostrarModalidad);
        layout.setComponentConstraints(campoMotivo,mostrarModalidad?"cell 1 1":"cell 0 1");
        layout.setComponentConstraints(campoVet,mostrarModalidad?(urgencia?"cell 2 1":"cell 0 3"):"cell 1 1");
        layout.setComponentConstraints(campoTurno,mostrarModalidad?"cell 1 3":"cell 0 2");
        layout.setComponentConstraints(elegirHorario,mostrarModalidad?"cell 2 3,h 34!,w 140!,alignx left,aligny bottom":"cell 1 2,h 34!,w 140!,alignx left,aligny bottom");
        tarjetaMotivo.revalidate();tarjetaMotivo.repaint();
    }
    private void actualizarResumenPaciente() {
        Mascota m=mascotaSeleccionada;
        pacienteVisible.setText(m==null?"":valorSeguro(m.getNombre()));
        clienteVisible.setText(m==null?"":nombreCliente(m.getCliente()));
        resumenPaciente.setText(m==null ? "" : "Especie: "+valorSeguro(m.getEspecie())+"   |   Raza: "+valorSeguro(m.getRaza())+"   |   Sexo: "+valorSeguro(m.getSexo())+"   |   Castrado/a: "+(m.getCastrado()==null||m.getCastrado().isBlank()?"Sin registrar":m.getCastrado()));
        resumenPaciente.setVisible(m!=null);
        resumenPaciente.revalidate();
    }
    private void actualizarAyudaModalidad() {
        String tipo=java.util.Objects.toString(modalidad.getSelectedItem(),"Observación");
        ayudaModalidad.setText(switch(tipo){
            case "Internación" -> "Permanencia prolongada bajo atención veterinaria.";
            case "Sueroterapia" -> "Administración de fluidos bajo supervisión veterinaria.";
            case "Postquirúrgico" -> "Observación durante la recuperación posterior a cirugía.";
            case "Control / recuperación" -> "Control temporal del paciente durante su recuperación.";
            default -> "Permanencia temporal bajo supervisión, sin internación prolongada.";
        });
    }
    private void actualizarHorario() {
        AgendaSlot s=getSlotSeleccionadoCombo();
        horarioVisible.setText(s==null?"":s.getFecha().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+"  |  "+s.getHoraInicio().format(DateTimeFormatter.ofPattern("HH:mm"))+" - "+s.getHoraFin().format(DateTimeFormatter.ofPattern("HH:mm")));
    }
    private void abrirAgendaHospitalizacion() {
        Usuario vet=getVeterinarioSeleccionado();
        if(vet==null){JOptionPane.showMessageDialog(this,"Seleccioná un veterinario previsto.");return;}
        AgendaSlot previo=getSlotSeleccionadoCombo();
        Long idActual=modoEdicion && hospitalizacion!=null && hospitalizacion.getSlot()!=null ? hospitalizacion.getSlot().getIdSlot():null;
        AgendaSlot elegido=veterinaria.vista.componentes.AgendaExtraccionDialog.elegirServicio(this,
                "Elegir horario de ingreso","Agenda de hospitalización",nombreCompletoUsuario(vet),
                this::esDiaHabilitadoHospitalizacion,
                dia -> agendaSlotService.listarParaEdicion(dia,vet,idActual).stream()
                    .filter(s->java.util.Objects.equals(idActual,s.getIdSlot()) || !s.getFecha().atTime(s.getHoraInicio()).isBefore(LocalDateTime.now())).toList(),
                s->idActual!=null&&idActual.equals(s.getIdSlot()),previo);
        if(elegido==null)return;
        actualizandoFormulario=true;
        try {
            Date d=dateDesdeLocalDate(elegido.getFecha());
            jdcFechaTurnoHospitalizacion.setDate(d);jdcFechaDeIngreso.setDate(d);
            DefaultComboBoxModel<Object> modelo=new DefaultComboBoxModel<>();
            modelo.addElement("Seleccione horario");modelo.addElement(elegido);
            jcbTurnoExtracion.setModel(modelo);jcbTurnoExtracion.setSelectedIndex(1);
            configurarSpinnerHora(elegido.getHoraInicio());
        } finally {actualizandoFormulario=false;}
        actualizarHorario();
    }
    private void configurarDisenoSamuel(){
        lbInternaciones.setText("Gestión de hospitalizaciones");btnAgendarHospitalizacion.setText("Agendar internación");btnVerRegistro.setText("Ver ficha");
        btnRegistrarIngresoHospitalizacion.setText("Registrar ingreso");btnAltaPacienteHospitalizacion.setText("Dar alta médica");btnCancelarHospitalizacion.setText("Cancelar ingreso");btnImprimirRegistro.setText("Imprimir ficha");
        btnLimpiar.setText("Limpiar campos");
        txtBusqueda.putClientProperty("JTextField.placeholderText","Paciente, tutor, fecha, motivo o estado");
        EstiloHibrido.estilizarAccionOperacion(ingresoUrgente,"alerta_ingreso.svg");EstiloHibrido.alturaAcciones(ingresoUrgente);
        EstiloHibrido.iconosBoton("agendar_internacion.svg",btnAgendarHospitalizacion);
        EstiloHibrido.botonesSutiles(limpiarBusqueda);EstiloHibrido.iconosBoton("limpiar_usuario.svg",limpiarBusqueda);
        EstiloHibrido.estilizarAccionOperacion(btnVerRegistro,"ver_recibo.svg");EstiloHibrido.estilizarAccionOperacion(btnEditarHospitalizacion,"editar_usuario.svg");EstiloHibrido.estilizarAccionOperacion(btnImprimirRegistro,"imprimir_recibo.svg");EstiloHibrido.iconosBoton("guardar_disquete.svg",btnGuardar);
        EstiloHibrido.estilizarAccionOperacion(btnRegistrarIngresoHospitalizacion,"registrar_ingreso.svg");EstiloHibrido.estilizarAccionOperacion(btnAltaPacienteHospitalizacion,"revisar_aprobacion.svg");EstiloHibrido.iconosBoton("desactivar_usuario.svg",btnCancelarHospitalizacion);EstiloHibrido.iconosBoton("cancelar_usuario.svg",btnCancelar);
        jpHeader.removeAll();jpHeader.setLayout(new MigLayout("insets 0,fillx,wrap 1,gapy 8","[grow,fill]"));jpHeader.add(lbInternaciones);
        JPanel filtros=new JPanel(new MigLayout("insets 0,fillx","[][grow,fill][][][140:160,fill][][]"));
        filtros.add(new JLabel("Buscar paciente:"));filtros.add(txtBusqueda,"h 34!");filtros.add(limpiarBusqueda,"h 34!");filtros.add(new JLabel("Estado:"));filtros.add(jcbFiltroEstado,"h 34!");filtros.add(ingresoUrgente,"h 34!");filtros.add(btnAgendarHospitalizacion,"h 34!");jpHeader.add(filtros);
        JPanel acciones=new JPanel(new MigLayout("insets 0,fillx,gapx 6","[grow][][][][][][]"));acciones.add(new JPanel(),"growx");
        for(JButton b:accionesHospital()){EstiloHibrido.alturaAcciones(b);acciones.add(b,"h 34!");}jpHeader.add(acciones);
        ingresoUrgente.addActionListener(e->abrirIngresoInmediato());limpiarBusqueda.addActionListener(e->{txtBusqueda.setText("");paginas.limpiarSeleccion();});
        tableHospitalizaciones.setModel(new DefaultTableModel(new String[]{"Seleccionar","N.º","Paciente","Tutor","Fecha de ingreso","Motivo","Diagnóstico","Tratamiento","Veterinario","Fecha de alta","Estado interno","Modalidad","Estado"},0){
            @Override public Class<?> getColumnClass(int c){return c==0?Boolean.class:c==1?Integer.class:Object.class;}
            @Override public boolean isCellEditable(int r,int c){return c==0;}
        });
        for(int i:new int[]{11,10,7,6,3})tableHospitalizaciones.removeColumn(tableHospitalizaciones.getColumnModel().getColumn(i));
        if(tableHospitalizaciones instanceof veterinaria.vista.table.AutoTable t){t.setAjustarAnchoAutomaticamente(false);t.setAjustarAlturaAutomaticamente(false);t.setIgnorarActualizacionesCheckbox(true);}
        tableHospitalizaciones.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);EstiloHibrido.tablaClientes(tableHospitalizaciones,-1);
        int[] anchos={88,48,135,155,255,155,145,135};
        for(int i=0;i<tableHospitalizaciones.getColumnCount();i++){var col=tableHospitalizaciones.getColumnModel().getColumn(i);var h=tableHospitalizaciones.getTableHeader();int min=h.getFontMetrics(h.getFont().deriveFont(Font.BOLD)).stringWidth(String.valueOf(col.getHeaderValue()))+18;col.setMinWidth(min);col.setPreferredWidth(Math.max(min,anchos[i]));if(i==0)col.setCellRenderer(new TableGradientCheckBoxRenderer());else col.setCellRenderer(new TableGradientCell(0));}
        tableHospitalizaciones.getColumnModel().getColumn(7).setCellRenderer(new TableGradientCell(0){
            private String estado;
            @Override public Component getTableCellRendererComponent(JTable t,Object v,boolean s,boolean f,int r,int col){super.getTableCellRendererComponent(t,"",s,f,r,col);estado=java.util.Objects.toString(v,"");return this;}
            @Override protected void paintComponent(java.awt.Graphics g0){super.paintComponent(g0);if(estado==null||estado.isBlank())return;java.awt.Graphics2D g=(java.awt.Graphics2D)g0.create();try{
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                String tipo=switch(estado){case "Alta médica"->"ok";case "Pendiente"->"warning";case "Cancelado"->"error";default->"info";};
                var bg=UIManager.getColor("App.status."+tipo+".background");var fg=UIManager.getColor("App.status."+tipo+".foreground");boolean oscuro=com.formdev.flatlaf.FlatLaf.isLafDark();
                if(bg==null)bg=new java.awt.Color(oscuro?0x1C3D5C:0xDFEDFA);if(fg==null)fg=new java.awt.Color(oscuro?0xA9D5F5:0x185481);
                g.setFont(getFont());var fm=g.getFontMetrics();int w=fm.stringWidth(estado)+16,h=fm.getHeight()+6,x=(getWidth()-w)/2,y=(getHeight()-h)/2;g.setColor(bg);g.fillRoundRect(x,y,w,h,h,h);g.setColor(fg);g.drawString(estado,x+8,y+3+fm.getAscent());
            }finally{g.dispose();}}
        });
        paginas=new PaginacionTablas(tableHospitalizaciones,txtBusqueda,30,1,2,3,4,5,8,12);paginas.preservarRenderizadoresPersonalizados();paginas.activarBusquedaPorPrefijo();
        spTableHospitalizaciones.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);spTableHospitalizaciones.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);spTableHospitalizaciones.setWheelScrollingEnabled(false);
        jpListaHospitalizaciones.removeAll();jpListaHospitalizaciones.setLayout(new BorderLayout(0,6));jpListaHospitalizaciones.add(EstiloHibrido.tablaRedondeada(spTableHospitalizaciones),BorderLayout.CENTER);jpListaHospitalizaciones.add(paginas.getControles(),BorderLayout.SOUTH);
        var a=EstiloHibrido.envolverColumnaAjustada(tableHospitalizaciones,2,txtBusqueda);var b=EstiloHibrido.envolverColumnaAjustada(tableHospitalizaciones,4,txtBusqueda);var cc=EstiloHibrido.envolverColumnaAjustada(tableHospitalizaciones,5,txtBusqueda);paginas.activarFilasMultilinea(f->Math.max(a.applyAsInt(f),Math.max(b.applyAsInt(f),cc.applyAsInt(f))));
        for(JTextField f:new JTextField[]{clienteVisible,pacienteVisible,horarioVisible,veterinarioUrgenteVisible,fechaUrgenteVisible,horaUrgenteVisible}){
            f.setEditable(false);f.setFocusable(false);f.setColumns(24);f.putClientProperty("FlatLaf.style","background: $TextField.background");
        }
        clienteVisible.putClientProperty("JTextField.placeholderText","Cliente de la mascota");
        pacienteVisible.putClientProperty("JTextField.placeholderText","Seleccionar mascota");
        resumenPaciente.setVisible(false);
        EstiloHibrido.botonesPrimarios(buscarCliente);EstiloHibrido.iconosBoton("buscar_primario.svg",buscarCliente);EstiloHibrido.botonesSutiles(quitarCliente);EstiloHibrido.iconosBoton("limpiar_usuario.svg",quitarCliente);
        buscarCliente.addActionListener(e->SelectorMascota.abrir(this,"",m->m!=null && m.isActivo() && m.getCliente()!=null && m.getCliente().isActivo(),m->{
            clienteMascotaSelector.seleccionarPorIds(m.getCliente().getIdCliente(),m.getIdMascota());
            mascotaSeleccionada=clienteMascotaSelector.getMascotaSeleccionada();
            actualizarResumenPaciente();quitarCliente.setEnabled(mascotaSeleccionada!=null);jcbMotivo.requestFocusInWindow();
        }));
        quitarCliente.addActionListener(e->{clienteMascotaSelector.reset();clienteVisible.setText("");jcbPaciente.setEnabled(false);quitarCliente.setEnabled(false);mascotaSeleccionada=null;actualizarResumenPaciente();});

        jpAgendarHospitalizacion.removeAll();jpAgendarHospitalizacion.setLayout(new MigLayout("insets 0,fillx,wrap 1,gapy 6,hidemode 3","[grow,fill]"));EstiloHibrido.tituloPrincipal(tituloIngresoUrgente);tituloIngresoUrgente.setVisible(false);jpAgendarHospitalizacion.add(tituloIngresoUrgente);jpAgendarHospitalizacion.add(lbTituloAgendaHospitalizacion);
        String columnas="[0:300:320,fill][0:300:320,fill][grow,fill]";
        JPanel paciente=tarjeta("Paciente",columnas),selector=new JPanel(new BorderLayout(4,0));selector.setOpaque(false);
        EstiloHibrido.alturaAcciones(buscarCliente,quitarCliente);
        JPanel accionesPaciente=new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT,4,0));accionesPaciente.setOpaque(false);
        accionesPaciente.add(buscarCliente);accionesPaciente.add(quitarCliente);
        selector.add(accionesPaciente,BorderLayout.WEST);
        paciente.add(campo("Paciente: *",pacienteVisible),"cell 0 1");paciente.add(campo("Cliente: *",clienteVisible),"cell 1 1");paciente.add(selector,"cell 2 1,alignx left,aligny bottom");
        paciente.add(resumenPaciente,"cell 0 2,span 3,growx");jpAgendarHospitalizacion.add(paciente);
        JPanel motivo=tarjeta("Motivo y horario",columnas);tarjetaMotivo=motivo;
        campoModalidad=campo("Tipo de atención: *",modalidad);motivo.add(campoModalidad,"cell 0 1");
        campoMotivo=campo("Motivo: *",jcbMotivo);motivo.add(campoMotivo,"cell 1 1");
        campoVetUrgente=campo("Veterinario responsable",veterinarioUrgenteVisible);campoVetUrgente.setVisible(false);
        modalidad.addActionListener(e->actualizarAyudaModalidad());actualizarAyudaModalidad();
        motivo.add(ayudaModalidad,"cell 0 2,span 3,growx");
        campoVet=new JPanel(new MigLayout("insets 0,fillx,wrap 1,gapy 3","[grow,fill]"));campoVet.setOpaque(false);
        campoVet.add(etiquetaVeterinario);campoVet.add(jcbVeterinario,"h 34!");
        campoFecha=new JPanel();campoFecha.setVisible(false);
        horarioVisible.setEditable(false);horarioVisible.setFocusable(false);horarioVisible.putClientProperty("JTextField.placeholderText","Sin horario seleccionado");
        horarioVisible.putClientProperty("FlatLaf.style","background: $TextField.background");
        EstiloHibrido.botonesPrimarios(elegirHorario);EstiloHibrido.alturaAcciones(elegirHorario);
        elegirHorario.setEnabled(false);elegirHorario.addActionListener(e->abrirAgendaHospitalizacion());
        campoTurno=campo("Turno: *",horarioVisible);
        motivo.add(campoVet,"cell 0 3");motivo.add(campoTurno,"cell 1 3");
        motivo.add(elegirHorario,"cell 2 3,h 34!,w 140!,alignx left,aligny bottom");jpAgendarHospitalizacion.add(motivo);
        acomodarMotivo(false);
        jcbVeterinario.addActionListener(e->{if(!actualizandoFormulario){limpiarTurnosComboHospitalizacion();elegirHorario.setEnabled(!modoUrgencia&&getVeterinarioSeleccionado()!=null);}});
        jcbTurnoExtracion.addActionListener(e->{if(!actualizandoFormulario)actualizarHorario();});
        jpRegistrarIngresos.removeAll();jpRegistrarIngresos.setLayout(new MigLayout("insets 0,fillx,gapx 8,gapy 4,hidemode 3","[0:340:370,fill][grow,fill]"));
        lbRegistarIngresos.setText("Registrar ingreso");jpRegistrarIngresos.add(lbRegistarIngresos,"cell 0 0,span 2");
        datosUrgencia=tarjeta("Datos del ingreso","[grow,fill][grow,fill]");
        fechaUrgenteVisible.setColumns(10);horaUrgenteVisible.setColumns(6);
        datosUrgencia.add(campo("Fecha de ingreso",fechaUrgenteVisible));datosUrgencia.add(campo("Hora",horaUrgenteVisible),"wrap");
        datosUrgencia.setVisible(false);jpRegistrarIngresos.add(datosUrgencia,"cell 0 1,grow");
        JPanel clinica=tarjeta("Diagnóstico","[grow,fill]");
        clinica.add(new JLabel("Diagnóstico: *"),"wrap");jScrollPane2.setMinimumSize(new Dimension(0,0));clinica.add(jScrollPane2,"growx,h 72!,wrap");jpRegistrarIngresos.add(clinica,"cell 1 1,grow");
        taDiagnosticoHospitalizacion.setLineWrap(true);taDiagnosticoHospitalizacion.setWrapStyleWord(true);
        jpAltaPaciente.removeAll();jpAltaPaciente.setLayout(new MigLayout("insets 0,fillx,wrap 1","[grow,fill]"));jpAltaPaciente.add(lbAltaPaciente);JPanel alta=tarjeta("Alta médica","[grow,fill]");alta.add(resumenAlta,"wrap");alta.add(campo("Fecha y hora de alta: *",spFechaHoraAlta),"wrap");alta.add(new JLabel("Tratamiento e indicaciones: *"),"wrap");alta.add(jScrollPane1,"growx,h 150!,wrap");jpAltaPaciente.add(alta);
        jpButtonPanel.removeAll();jpButtonPanel.setLayout(new MigLayout("insets 0,fillx","[grow][][][]"));jpButtonPanel.add(new JPanel(),"growx");jpButtonPanel.add(btnLimpiar,"h 34!");jpButtonPanel.add(btnCancelar,"h 34!,w 150!");jpButtonPanel.add(btnGuardar,"h 34!,w 150!");
        removeAll();setLayout(new BorderLayout(0,6));setBorder(BorderFactory.createEmptyBorder(8,12,8,12));
        JPanel cuerpo=new JPanel(new MigLayout("insets 0,fill,wrap 1,hidemode 3,gapy 5","[grow,fill]","[][][][][][grow,fill]"));cuerpo.setOpaque(false);
        cuerpo.add(jpHeader,"cell 0 0,growx");cuerpo.add(jpAgendarHospitalizacion,"cell 0 1,growx");cuerpo.add(jpRegistrarIngresos,"cell 0 2,growx");cuerpo.add(jpAltaPaciente,"cell 0 3,growx");
        cuerpo.add(jpButtonPanel,"cell 0 4,growx,gaptop 8");cuerpo.add(jpListaHospitalizaciones,"cell 0 5,grow");
        add(cuerpo,BorderLayout.CENTER);
        setMinimumSize(new Dimension(0,0));
    }
    private void abrirIngresoInmediato(){
        if(!hospitalizacionService.puedeRegistrarIngreso())return;
        btnAgendarHospitalizacionActionPerformed(null);modoUrgencia=true;aplicarModoUrgenciaUI(true);
        lbTituloAgendaHospitalizacion.setText("Ingreso urgente");jpRegistrarIngresos.setVisible(true);datosUrgencia.setVisible(true);
        actualizarDatosUrgencia();
        jdcFechaDeIngreso.setEnabled(false);spHoraHospitalizacion.setEnabled(false);taDiagnosticoHospitalizacion.setEnabled(true);btnGuardar.setText("Registrar ingreso");EstiloHibrido.iconosBoton("registrar_ingreso_primario.svg",btnGuardar);btnGuardar.setEnabled(true);
    }

    private void actualizarDatosUrgencia(){
        LocalDateTime ahora=LocalDateTime.now();
        actualizandoFormulario=true;
        try {
            jdcFechaDeIngreso.setDate(dateDesdeLocalDate(ahora.toLocalDate()));
            configurarSpinnerHora(ahora.toLocalTime());
            fechaUrgenteVisible.setText(ahora.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            horaUrgenteVisible.setText(ahora.format(DateTimeFormatter.ofPattern("HH:mm")));
            veterinarioUrgenteVisible.setText(sesion==null?"":nombreCompletoUsuario(sesion.getUsuario()));
        } finally { actualizandoFormulario=false; }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jpHeader = new javax.swing.JPanel();
        jSeparator1 = new javax.swing.JSeparator();
        lbInternaciones = new javax.swing.JLabel();
        lbBusqueda = new javax.swing.JLabel();
        lbBuscar = new javax.swing.JLabel();
        txtBusqueda = new javax.swing.JTextField();
        btnAgendarHospitalizacion = new javax.swing.JButton();
        btnEditarHospitalizacion = new javax.swing.JButton();
        btnCancelarHospitalizacion = new javax.swing.JButton();
        btnRegistrarIngresoHospitalizacion = new javax.swing.JButton();
        btnAltaPacienteHospitalizacion = new javax.swing.JButton();
        lbEstado = new javax.swing.JLabel();
        jcbFiltroEstado = new javax.swing.JComboBox<>();
        btnVerRegistro = new javax.swing.JButton();
        btnImprimirRegistro = new javax.swing.JButton();
        jpAgendarHospitalizacion = new javax.swing.JPanel();
        jSeparator7 = new javax.swing.JSeparator();
        lbTituloAgendaHospitalizacion = new javax.swing.JLabel();
        lbPaciente = new javax.swing.JLabel();
        jcbPaciente = new javax.swing.JComboBox();
        jcbMotivo = new javax.swing.JComboBox<>();
        lbMotivo = new javax.swing.JLabel();
        jcbVeterinario = new javax.swing.JComboBox<>();
        lbVeterinarioAsignado = new javax.swing.JLabel();
        lbTurnoExtraccion = new javax.swing.JLabel();
        jcbTurnoExtracion = new javax.swing.JComboBox();
        jcbClienteDueño = new javax.swing.JComboBox();
        lbCliente = new javax.swing.JLabel();
        jdcFechaTurnoHospitalizacion = new com.toedter.calendar.JDateChooser();
        lbFechaExtracción = new javax.swing.JLabel();
        jpRegistrarIngresos = new javax.swing.JPanel();
        jSeparator2 = new javax.swing.JSeparator();
        jSeparator4 = new javax.swing.JSeparator();
        lbRegistarIngresos = new javax.swing.JLabel();
        lbFechaIngreso = new javax.swing.JLabel();
        jdcFechaDeIngreso = new com.toedter.calendar.JDateChooser();
        lbDiagnostico = new javax.swing.JLabel();
        lbHora = new javax.swing.JLabel();
        spHoraHospitalizacion = new javax.swing.JSpinner();
        jScrollPane2 = new javax.swing.JScrollPane();
        taDiagnosticoHospitalizacion = new javax.swing.JTextArea();
        jpAltaPaciente = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        taTratamiento = new javax.swing.JTextArea();
        lbTratamiento = new javax.swing.JLabel();
        jSeparator8 = new javax.swing.JSeparator();
        lbFechaNacimiento1 = new javax.swing.JLabel();
        spFechaHoraAlta = new javax.swing.JSpinner();
        lbAltaPaciente = new javax.swing.JLabel();
        jpButtonPanel = new javax.swing.JPanel();
        btnGuardar = new javax.swing.JButton();
        btnCancelar = new javax.swing.JButton();
        btnLimpiar = new javax.swing.JButton();
        jpListaHospitalizaciones = new javax.swing.JPanel();
        jSeparator5 = new javax.swing.JSeparator();
        lbListaDeHospitalizaciones = new javax.swing.JLabel();
        jSeparator6 = new javax.swing.JSeparator();
        spTableHospitalizaciones = new javax.swing.JScrollPane();
        tableHospitalizaciones = new veterinaria.vista.table.AutoTable();

        lbInternaciones.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        lbInternaciones.setText("Gestión de Hospitalizaciónes");

        lbBusqueda.setText("BUSCAR PACIENTE");

        lbBuscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/veterinaria/icon/png/search.png"))); // NOI18N

        btnAgendarHospitalizacion.setText("Agendar Hospitalización");
        btnAgendarHospitalizacion.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnAgendarHospitalizacionActionPerformed(evt);
            }
        });

        btnEditarHospitalizacion.setText("Editar");
        btnEditarHospitalizacion.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnEditarHospitalizacionActionPerformed(evt);
            }
        });

        btnCancelarHospitalizacion.setText("Cancelar");
        btnCancelarHospitalizacion.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnCancelarHospitalizacionActionPerformed(evt);
            }
        });

        btnRegistrarIngresoHospitalizacion.setText("Registrar Ingreso");
        btnRegistrarIngresoHospitalizacion.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnRegistrarIngresoHospitalizacionActionPerformed(evt);
            }
        });

        btnAltaPacienteHospitalizacion.setText("Alta Paciente");
        btnAltaPacienteHospitalizacion.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnAltaPacienteHospitalizacionActionPerformed(evt);
            }
        });

        lbEstado.setText("Estado:");

        jcbFiltroEstado.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Todos" }));

        btnVerRegistro.setText("Ver ");
        btnVerRegistro.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVerRegistroActionPerformed(evt);
            }
        });

        btnImprimirRegistro.setText("Imprimir");
        btnImprimirRegistro.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnImprimirRegistroActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jpHeaderLayout = new javax.swing.GroupLayout(jpHeader);
        jpHeader.setLayout(jpHeaderLayout);
        jpHeaderLayout.setHorizontalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGap(9, 9, 9)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addComponent(lbBuscar)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, 156, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(lbBusqueda))
                        .addGap(12, 12, 12)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbEstado)
                            .addComponent(jcbFiltroEstado, javax.swing.GroupLayout.PREFERRED_SIZE, 180, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addGap(18, 18, Short.MAX_VALUE)
                                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addGroup(jpHeaderLayout.createSequentialGroup()
                                        .addComponent(btnVerRegistro, javax.swing.GroupLayout.PREFERRED_SIZE, 100, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(btnImprimirRegistro, javax.swing.GroupLayout.PREFERRED_SIZE, 99, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addGroup(jpHeaderLayout.createSequentialGroup()
                                        .addComponent(btnAgendarHospitalizacion)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(btnEditarHospitalizacion, javax.swing.GroupLayout.PREFERRED_SIZE, 99, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(btnCancelarHospitalizacion, javax.swing.GroupLayout.PREFERRED_SIZE, 99, javax.swing.GroupLayout.PREFERRED_SIZE))))
                            .addGroup(jpHeaderLayout.createSequentialGroup()
                                .addGap(0, 0, Short.MAX_VALUE)
                                .addComponent(btnRegistrarIngresoHospitalizacion)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(btnAltaPacienteHospitalizacion, javax.swing.GroupLayout.PREFERRED_SIZE, 99, javax.swing.GroupLayout.PREFERRED_SIZE))))
                    .addComponent(jSeparator1)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGap(19, 19, 19)
                        .addComponent(lbInternaciones)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        jpHeaderLayout.setVerticalGroup(
            jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpHeaderLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbInternaciones)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnVerRegistro)
                    .addComponent(btnImprimirRegistro))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(btnAgendarHospitalizacion)
                            .addComponent(btnEditarHospitalizacion)
                            .addComponent(btnCancelarHospitalizacion))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(btnAltaPacienteHospitalizacion)
                            .addComponent(btnRegistrarIngresoHospitalizacion)))
                    .addGroup(jpHeaderLayout.createSequentialGroup()
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(lbEstado)
                            .addComponent(lbBusqueda))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jpHeaderLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(jcbFiltroEstado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addComponent(lbBuscar))))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        lbTituloAgendaHospitalizacion.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        lbTituloAgendaHospitalizacion.setText("Agendar Hospitalización");

        lbPaciente.setText("Paciente: *");

        jcbPaciente.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Seleccionar Paciente" }));

        jcbMotivo.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Motivo" }));

        lbMotivo.setText("Motivo: *");

        jcbVeterinario.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccione veterinario" }));

        lbVeterinarioAsignado.setText("Veterinario: *");

        lbTurnoExtraccion.setText("Turno: *");

        jcbTurnoExtracion.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Seleccione un turno" }));
        jcbTurnoExtracion.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jcbTurnoExtracionActionPerformed(evt);
            }
        });

        jcbClienteDueño.setModel(new javax.swing.DefaultComboBoxModel(new String[] { "Seleccionar cliente" }));

        lbCliente.setText("Cliente: *");

        lbFechaExtracción.setText("Fecha: *");

        javax.swing.GroupLayout jpAgendarHospitalizacionLayout = new javax.swing.GroupLayout(jpAgendarHospitalizacion);
        jpAgendarHospitalizacion.setLayout(jpAgendarHospitalizacionLayout);
        jpAgendarHospitalizacionLayout.setHorizontalGroup(
            jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                        .addComponent(lbTituloAgendaHospitalizacion)
                        .addGap(0, 870, Short.MAX_VALUE))
                    .addComponent(jSeparator7))
                .addContainerGap())
            .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                .addGap(21, 21, 21)
                .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                        .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbFechaExtracción)
                            .addComponent(jdcFechaTurnoHospitalizacion, javax.swing.GroupLayout.PREFERRED_SIZE, 204, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(18, 18, 18)
                        .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbTurnoExtraccion)
                            .addComponent(jcbTurnoExtracion, javax.swing.GroupLayout.PREFERRED_SIZE, 162, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                        .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jcbClienteDueño, javax.swing.GroupLayout.PREFERRED_SIZE, 204, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbCliente))
                        .addGap(18, 18, 18)
                        .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbPaciente)
                            .addComponent(jcbPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, 162, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addGap(18, 18, 18)
                .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lbMotivo)
                    .addComponent(jcbMotivo, javax.swing.GroupLayout.PREFERRED_SIZE, 310, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbVeterinarioAsignado)
                    .addComponent(jcbVeterinario, javax.swing.GroupLayout.PREFERRED_SIZE, 204, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jpAgendarHospitalizacionLayout.setVerticalGroup(
            jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(lbTituloAgendaHospitalizacion)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator7, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                        .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(lbPaciente)
                            .addComponent(lbCliente))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jcbClienteDueño, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jcbPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                        .addComponent(lbVeterinarioAsignado)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbVeterinario, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(18, 18, 18)
                .addGroup(jpAgendarHospitalizacionLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                        .addComponent(lbTurnoExtraccion)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbTurnoExtracion, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                        .addComponent(lbMotivo)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jcbMotivo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jpAgendarHospitalizacionLayout.createSequentialGroup()
                        .addComponent(lbFechaExtracción)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jdcFechaTurnoHospitalizacion, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(12, 12, 12))
        );

        lbRegistarIngresos.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        lbRegistarIngresos.setText("Registrar Ingreso a Hospitalización:");

        lbFechaIngreso.setText("Fecha de Ingreso:");

        lbDiagnostico.setText("Diagnostico: *");

        lbHora.setText("Hora: *");

        spHoraHospitalizacion.setModel(new javax.swing.SpinnerDateModel(new java.util.Date(), null, null, java.util.Calendar.HOUR));

        taDiagnosticoHospitalizacion.setColumns(20);
        taDiagnosticoHospitalizacion.setRows(5);
        jScrollPane2.setViewportView(taDiagnosticoHospitalizacion);

        javax.swing.GroupLayout jpRegistrarIngresosLayout = new javax.swing.GroupLayout(jpRegistrarIngresos);
        jpRegistrarIngresos.setLayout(jpRegistrarIngresosLayout);
        jpRegistrarIngresosLayout.setHorizontalGroup(
            jpRegistrarIngresosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpRegistrarIngresosLayout.createSequentialGroup()
                .addGroup(jpRegistrarIngresosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator2)
                    .addGroup(jpRegistrarIngresosLayout.createSequentialGroup()
                        .addGap(15, 15, 15)
                        .addGroup(jpRegistrarIngresosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbDiagnostico)
                            .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 550, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGroup(jpRegistrarIngresosLayout.createSequentialGroup()
                                .addGroup(jpRegistrarIngresosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jdcFechaDeIngreso, javax.swing.GroupLayout.PREFERRED_SIZE, 144, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(lbFechaIngreso))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addGroup(jpRegistrarIngresosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lbHora)
                                    .addComponent(spHoraHospitalizacion, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                            .addComponent(lbRegistarIngresos))
                        .addGap(0, 499, Short.MAX_VALUE)))
                .addContainerGap())
            .addComponent(jSeparator4)
        );
        jpRegistrarIngresosLayout.setVerticalGroup(
            jpRegistrarIngresosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpRegistrarIngresosLayout.createSequentialGroup()
                .addGap(18, 18, 18)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lbRegistarIngresos)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jpRegistrarIngresosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lbHora, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(lbFechaIngreso, javax.swing.GroupLayout.Alignment.TRAILING))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpRegistrarIngresosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jdcFechaDeIngreso, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(spHoraHospitalizacion, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lbDiagnostico)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 59, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        taTratamiento.setColumns(20);
        taTratamiento.setRows(5);
        jScrollPane1.setViewportView(taTratamiento);

        lbTratamiento.setText("Tratamiento: *");

        lbFechaNacimiento1.setText("Fecha/Hora de Alta: *");

        lbAltaPaciente.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        lbAltaPaciente.setText("Alta de Paciente:");

        javax.swing.GroupLayout jpAltaPacienteLayout = new javax.swing.GroupLayout(jpAltaPaciente);
        jpAltaPaciente.setLayout(jpAltaPacienteLayout);
        jpAltaPacienteLayout.setHorizontalGroup(
            jpAltaPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpAltaPacienteLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpAltaPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpAltaPacienteLayout.createSequentialGroup()
                        .addGroup(jpAltaPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator8)
                            .addGroup(jpAltaPacienteLayout.createSequentialGroup()
                                .addComponent(lbAltaPaciente)
                                .addGap(0, 0, Short.MAX_VALUE)))
                        .addContainerGap())
                    .addGroup(jpAltaPacienteLayout.createSequentialGroup()
                        .addGap(12, 12, 12)
                        .addGroup(jpAltaPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(lbTratamiento)
                            .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 550, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jpAltaPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(spFechaHoraAlta, javax.swing.GroupLayout.PREFERRED_SIZE, 144, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbFechaNacimiento1))
                        .addContainerGap(352, Short.MAX_VALUE))))
        );
        jpAltaPacienteLayout.setVerticalGroup(
            jpAltaPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpAltaPacienteLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbAltaPaciente)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator8, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(13, 13, 13)
                .addGroup(jpAltaPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbTratamiento)
                    .addComponent(lbFechaNacimiento1))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpAltaPacienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 115, Short.MAX_VALUE)
                    .addGroup(jpAltaPacienteLayout.createSequentialGroup()
                        .addComponent(spFechaHoraAlta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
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

        javax.swing.GroupLayout jpButtonPanelLayout = new javax.swing.GroupLayout(jpButtonPanel);
        jpButtonPanel.setLayout(jpButtonPanelLayout);
        jpButtonPanelLayout.setHorizontalGroup(
            jpButtonPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpButtonPanelLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(btnGuardar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnCancelar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(btnLimpiar, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        jpButtonPanelLayout.setVerticalGroup(
            jpButtonPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpButtonPanelLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jpButtonPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btnGuardar)
                    .addComponent(btnCancelar)
                    .addComponent(btnLimpiar))
                .addContainerGap())
        );

        lbListaDeHospitalizaciones.setFont(new java.awt.Font("Segoe UI", 1, 16)); // NOI18N
        lbListaDeHospitalizaciones.setText("Lista de Hospitalizaciones");

        spTableHospitalizaciones.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableHospitalizaciones.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "Nº Paciente", "Nombre", "Cliente (Dueño)", "Fecha de Ingreso", "Motivo", "Diagnóstico", "Tratamiento", "Veterinario", "Fecha de Alta", "Estado"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                true, false, false, false, false, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableHospitalizaciones.setMinimumSize(new java.awt.Dimension(848, 220));
        tableHospitalizaciones.setPreferredSize(new java.awt.Dimension(848, 220));
        tableHospitalizaciones.getTableHeader().setReorderingAllowed(false);
        spTableHospitalizaciones.setViewportView(tableHospitalizaciones);

        javax.swing.GroupLayout jpListaHospitalizacionesLayout = new javax.swing.GroupLayout(jpListaHospitalizaciones);
        jpListaHospitalizaciones.setLayout(jpListaHospitalizacionesLayout);
        jpListaHospitalizacionesLayout.setHorizontalGroup(
            jpListaHospitalizacionesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaHospitalizacionesLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpListaHospitalizacionesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(spTableHospitalizaciones, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(jSeparator6)
                    .addComponent(jSeparator5, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jpListaHospitalizacionesLayout.createSequentialGroup()
                        .addComponent(lbListaDeHospitalizaciones)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        jpListaHospitalizacionesLayout.setVerticalGroup(
            jpListaHospitalizacionesLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpListaHospitalizacionesLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator5, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lbListaDeHospitalizaciones)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(spTableHospitalizaciones, javax.swing.GroupLayout.DEFAULT_SIZE, 83, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jpRegistrarIngresos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpListaHospitalizaciones, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpAgendarHospitalizacion, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpAltaPaciente, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpButtonPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jpHeader, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jpHeader, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpAgendarHospitalizacion, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpRegistrarIngresos, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpAltaPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpButtonPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpListaHospitalizaciones, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnAgendarHospitalizacionActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnAgendarHospitalizacionActionPerformed
        hospitalizacion = new Hospitalizacion();
        limpiarCamposFormulario();
        jdcFechaDeIngreso.setDate(null);
        jdcFechaTurnoHospitalizacion.setDate(null);
        configurarUIEdicionSimple(false);
        modoUrgencia = false;
        aplicarModoUrgenciaUI(false);

        jpHeader.setVisible(false);
        jpListaHospitalizaciones.setVisible(false);

        spHoraHospitalizacion.setEnabled(true);
        jdcFechaDeIngreso.setEnabled(true);
    }//GEN-LAST:event_btnAgendarHospitalizacionActionPerformed

    private void btnEditarHospitalizacionActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnEditarHospitalizacionActionPerformed
        String perm = "FormHospitalizaciones.EDITAR";
        if (sesion != null && sesion.puede(perm)) {
            String estadoSel = getEstadoSeleccionado();
            if (estadoSel == null) {
                JOptionPane.showMessageDialog(this, "Seleccione un registro para editar.");
                return;
            }
            // No permitir edición en ALTA o CANCELADO
            if (Constantes.ESTADO_HOSPITALIZACION_ALTA.equals(estadoSel)
                    || Constantes.ESTADO_HOSPITALIZACION_CANCELADO.equals(estadoSel)) {
                JOptionPane.showMessageDialog(this,
                        "No se puede editar una hospitalización en estado \"" + estadoSel + "\".",
                        "Edición no permitida",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }

            if (editarHospitalizacionSeleccionada()) {
                configurarUIEdicionSimple(true);aplicarModoUrgenciaUI(false);
                entrarModoEdicionPorEstado(estadoSel);
            }
        } else {
            JOptionPane.showMessageDialog(
                    null,
                    "No tienes permisos suficientes para editar hospitalizaciones.",
                    "Acceso restringido",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }//GEN-LAST:event_btnEditarHospitalizacionActionPerformed

    private void btnCancelarHospitalizacionActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarHospitalizacionActionPerformed
        if (eliminarHospitalizacionSeleccionada()) {
            limpiarCamposFormulario();
            mostrarSoloListado();
            cargarHospitalizacionesEnTabla();
        }
    }//GEN-LAST:event_btnCancelarHospitalizacionActionPerformed

    private void btnGuardarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnGuardarActionPerformed

        if (modoEdicion && jpAltaPaciente.isVisible()) {
            if (hospitalizacion == null || hospitalizacion.getIdHospitalizacion() == null) {
                JOptionPane.showMessageDialog(this, "No se encontró la hospitalización seleccionada.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }

            Date dAlta = (Date) spFechaHoraAlta.getValue();
            LocalDateTime fechaHoraAlta = (dAlta != null)
                    ? dAlta.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime()
                    : null;

            if (fechaHoraAlta == null) {
                JOptionPane.showMessageDialog(this, "Seleccione una fecha/hora de alta.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (!fechaAltaPosteriorOIgualAlIngreso(fechaHoraAlta)) {
                JOptionPane.showMessageDialog(this,
                        "La fecha/hora de alta no puede ser anterior al ingreso del paciente.",
                        "Advertencia",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }

            String tratamiento = taTratamiento.getText() != null ? taTratamiento.getText().trim() : "";
            if (tratamiento.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Ingrese el tratamiento indicado para el alta.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }

            Integer idUsuarioGestion = (sesion != null && sesion.getUsuario() != null)
                    ? sesion.getUsuario().getIdUsuario()
                    : null;

            String nombreMascota = (hospitalizacion.getMascota() != null && hospitalizacion.getMascota().getNombre() != null)
                    ? hospitalizacion.getMascota().getNombre()
                    : "-";
            String nombreCliente = (hospitalizacion.getCliente() != null && hospitalizacion.getCliente().getPersona() != null)
                    ? (hospitalizacion.getCliente().getPersona().getNombre() + " " + hospitalizacion.getCliente().getPersona().getApellido())
                    : "-";

            Usuario profesionalAlta = seleccionarProfesionalOperacion("autoriza el alta médica");
            if (profesionalAlta == null) return;
            String msg = "Se registrará el alta médica de:\n"
                    + "Mascota: " + nombreMascota + "\n"
                    + "Cliente: " + nombreCliente + "\n"
                    + "Fecha/Hora Alta: " + fechaHoraAlta.format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm")) + "\n"
                    + "Veterinario que autoriza el alta: " + nombreCompletoUsuario(profesionalAlta) + "\n\n"
                    + (hospitalizacionService.esVeterinario() ? "¿Desea confirmar?" : "¿Confirma que el alta y las indicaciones fueron autorizadas por el veterinario responsable?");

            int resp = JOptionPane.showConfirmDialog(this, msg, "Confirmar alta médica", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (resp != JOptionPane.YES_OPTION) {
                return;
            }

            try {
                boolean ok = hospitalizacionService.registrarAltaMedica(
                        hospitalizacion.getIdHospitalizacion(),
                        fechaHoraAlta,
                        tratamiento,
                        idUsuarioGestion,
                        profesionalAlta.getIdUsuario()
                );

                if (!ok) {
                    JOptionPane.showMessageDialog(this,
                            "No se pudo registrar el alta. Verifique el estado del paciente, el profesional responsable y que la fecha y hora sean válidas.",
                            "Acción no permitida",
                            JOptionPane.WARNING_MESSAGE);
                    return;
                }

                JOptionPane.showMessageDialog(this, "Alta médica registrada con éxito.", "Información", JOptionPane.INFORMATION_MESSAGE);
                cargarHospitalizacionesEnTabla();
                mostrarSoloListado();
                actualizarBotonesPorSeleccion();
                return;
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this,
                        "Error al registrar el alta: " + e.getMessage(),
                        "Advertencia",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        if (modoEdicion && jpRegistrarIngresos.isVisible()) {
            if (hospitalizacion == null || hospitalizacion.getIdHospitalizacion() == null) {
                JOptionPane.showMessageDialog(this, "No se encontró la hospitalización seleccionada.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }

            String diagnostico = taDiagnosticoHospitalizacion.getText() != null ? taDiagnosticoHospitalizacion.getText().trim() : "";
            if (diagnostico.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Ingrese un diagnóstico antes de registrar el ingreso.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }

            Integer idUsuarioGestion = (sesion != null && sesion.getUsuario() != null)
                    ? sesion.getUsuario().getIdUsuario()
                    : null;

            String nombreMascota = (hospitalizacion.getMascota() != null && hospitalizacion.getMascota().getNombre() != null)
                    ? hospitalizacion.getMascota().getNombre()
                    : "-";
            String nombreCliente = hospitalizacion.getCliente() != null ? hospitalizacion.getCliente().getPersona().getNombre() + " " + hospitalizacion.getCliente().getPersona().getApellido() : "-";

            String fechaIng = (hospitalizacion.getFechaIngreso() != null)
                    ? hospitalizacion.getFechaIngreso().format(dtf)
                    : "-";
            String horaIng = (hospitalizacion.getHora() != null) ? hospitalizacion.getHora().toString() : "-";

            Usuario profesionalIngreso = seleccionarProfesionalOperacion("recibe al paciente");
            if (profesionalIngreso == null) return;
            String msg
                    = "Se registrará el ingreso de hospitalización para:\n"
                    + "Mascota: " + nombreMascota + "\n"
                    + "Cliente: " + nombreCliente + "\n"
                    + "Fecha/Hora programada: " + fechaIng + " " + horaIng + "\n"
                    + "Veterinario previsto: " + nombreCompletoUsuario(hospitalizacion.getVeterinarioPrevisto()) + "\n"
                    + "Veterinario de ingreso: " + nombreCompletoUsuario(profesionalIngreso) + "\n\n"
                    + "Acción: actualizar diagnóstico y cambiar estado a Internado.\n\n"
                    + "¿Desea confirmar?";

            int resp = JOptionPane.showConfirmDialog(this, msg, "Confirmar hospitalización", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (resp != JOptionPane.YES_OPTION) {
                return;
            }

            try {
                boolean ok = hospitalizacionService.registrarIngresoPendiente(
                        hospitalizacion.getIdHospitalizacion(),
                        diagnostico,
                        idUsuarioGestion,
                        profesionalIngreso.getIdUsuario()
                );

                if (!ok) {
                    JOptionPane.showMessageDialog(this,
                            "No se pudo registrar el ingreso. Actualice el listado e intente nuevamente.",
                            "Acción no permitida",
                            JOptionPane.WARNING_MESSAGE);
                    return;
                }

                JOptionPane.showMessageDialog(this, "Paciente hospitalizado con éxito.", "Información", JOptionPane.INFORMATION_MESSAGE);
                cargarHospitalizacionesEnTabla();
                mostrarSoloListado();
                btnAgendarHospitalizacion.setEnabled(true);
                modoUrgencia = false;
                aplicarModoUrgenciaUI(false);
                actualizarBotonesPorSeleccion();
                return;
            } catch (HospitalizacionService.HospitalizacionActivaException e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Hospitalización existente", JOptionPane.WARNING_MESSAGE);
                return;
            } catch (HospitalizacionService.IngresoNoPermitidoException e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Ingreso no permitido", JOptionPane.WARNING_MESSAGE);
                return;
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this,
                        "Error al registrar el ingreso: " + e.getMessage(),
                        "Advertencia",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        if (mascotaSeleccionada == null) {
            JOptionPane.showMessageDialog(this, "Por favor, selecciona una mascota.");
            return;
        }

        // En urgencia se usa la fecha/hora efectiva, sin reservar un turno.
        if(modoUrgencia) actualizarDatosUrgencia();
        // Validaciones UX: veterinario + fecha + turno
        Usuario vet = modoUrgencia && hospitalizacionService.esVeterinario() && sesion!=null ? sesion.getUsuario() : getVeterinarioSeleccionado();
        if (vet == null) {
            JOptionPane.showMessageDialog(this, "Seleccione un veterinario.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (jdcFechaDeIngreso.getDate() == null) {
            JOptionPane.showMessageDialog(this, "Seleccione una fecha de ingreso.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return;
        }
        LocalDate fechaIngreso = jdcFechaDeIngreso.getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();

        AgendaSlot slotSel = null;
        if (!modoUrgencia) {
            if (!esDiaHabilitadoHospitalizacion(fechaIngreso)) {
                JOptionPane.showMessageDialog(this, "El día seleccionado no está habilitado para Hospitalización.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }
            slotSel = getSlotSeleccionadoCombo();
            if (slotSel == null) {
                JOptionPane.showMessageDialog(this, "Seleccione un horario disponible para la fecha/veterinario.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        if (mascotaSeleccionada == null) {
            JOptionPane.showMessageDialog(this, "Seleccione un paciente.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (mascotaSeleccionada.getCliente() == null) {
            JOptionPane.showMessageDialog(this, "La mascota seleccionada no tiene un cliente asociado.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Guardar ID (FK) del usuario que gestiona
        if (sesion != null && sesion.getUsuario() != null) {
            hospitalizacion.setUsuarioGestion(sesion.getUsuario());
        } else {
            hospitalizacion.setUsuarioGestion(null);
        }

        if (!modoEdicion) {
            hospitalizacion.setMascota(mascotaSeleccionada);
            hospitalizacion.setCliente(mascotaSeleccionada.getCliente());
            hospitalizacion.setDiagnostico(taDiagnosticoHospitalizacion.getText());
            hospitalizacion.setTratamiento(taTratamiento.getText());
            hospitalizacion.setFechaAlta(null);
        }

        if (jcbMotivo.getSelectedIndex() <= 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un motivo.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return;
        }
        hospitalizacion.setMotivo((String) jcbMotivo.getSelectedItem());
        hospitalizacion.setModalidad((String)modalidad.getSelectedItem());
        if(modoUrgencia && taDiagnosticoHospitalizacion.getText().isBlank()){JOptionPane.showMessageDialog(this,"Ingresá el diagnóstico antes de registrar el ingreso.");return;}

        if (modoUrgencia) {
            hospitalizacion.setVeterinario(vet);
            hospitalizacion.setFechaIngreso(fechaIngreso);
            LocalTime horaUrg = getHoraSpinnerHospitalizacion();
            if (horaUrg == null) {
                JOptionPane.showMessageDialog(this, "Seleccione una hora.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }
            hospitalizacion.setHora(horaUrg);
            if (hospitalizacion.getEstado() == null || hospitalizacion.getEstado().isBlank()) {
                hospitalizacion.setEstado(Constantes.ESTADO_HOSPITALIZACION_INTERNADO);
            }
        }

        if (hospitalizacion.getIdHospitalizacion() == null) {
            String resumen = construirResumenConfirmacionHospitalizacion(mascotaSeleccionada, vet, fechaIngreso, slotSel);
            int r = JOptionPane.showConfirmDialog(this,
                    resumen,
                    "Confirmar hospitalización",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE);
            if (r != JOptionPane.YES_OPTION) {
                return;
            }
        }

        try {
            boolean ok;
            if (hospitalizacion.getIdHospitalizacion() == null) {
                if (modoUrgencia) {
                    ok = hospitalizacionService.registrarIngresoUrgencia(hospitalizacion);
                } else {
                    if (hospitalizacion.getEstado() == null || hospitalizacion.getEstado().isBlank()) {
                        hospitalizacion.setEstado(Constantes.ESTADO_HOSPITALIZACION_PENDIENTE);
                    }
                    ok = hospitalizacionService.reservarIngreso(hospitalizacion, slotSel.getIdSlot());
                }
                if (ok) {
                    JOptionPane.showMessageDialog(this, "Hospitalización registrada con éxito.");
                }
            } else {
                if (slotSel == null) {
                    JOptionPane.showMessageDialog(this, "Seleccione un turno para actualizar.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                ok = hospitalizacionService.actualizarIngresoReasignandoSlot(hospitalizacion, slotSel.getIdSlot());
                if (ok) {
                    JOptionPane.showMessageDialog(this, "Hospitalización actualizada con éxito.");
                }
            }

            if (!ok) {
                if (!modoUrgencia) {
                    JOptionPane.showMessageDialog(this, "No se pudo reservar el horario seleccionado (puede haberse ocupado).\nActualizá la lista y elegí otro.", "Sin disponibilidad", JOptionPane.WARNING_MESSAGE);
                    cargarTurnosComboParaFechaHospitalizacion(fechaIngreso);
                } else {
                    JOptionPane.showMessageDialog(this, "No se pudo registrar la urgencia.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                }
                return;
            }

            cargarHospitalizacionesEnTabla();
            mostrarSoloListado();
            btnAgendarHospitalizacion.setEnabled(true);
            modoUrgencia = false;
            aplicarModoUrgenciaUI(false);
            // Editar/Cancelar dependerán de la selección
            actualizarBotonesPorSeleccion();
        } catch (HospitalizacionService.HospitalizacionActivaException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Hospitalización existente", JOptionPane.WARNING_MESSAGE);
        } catch (HospitalizacionService.IngresoNoPermitidoException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Ingreso no permitido", JOptionPane.WARNING_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error al guardar la Hospitalización: " + e.getMessage(), "Advertencia", JOptionPane.WARNING_MESSAGE);
        }
    }//GEN-LAST:event_btnGuardarActionPerformed

    private void btnCancelarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnCancelarActionPerformed
        hospitalizacion = new Hospitalizacion();
        limpiarCamposFormulario();
        jdcFechaTurnoHospitalizacion.setDate(null);
        mostrarSoloListado();

        modoUrgencia = false;
        aplicarModoUrgenciaUI(false);
        actualizarBotonesPorSeleccion();
    }//GEN-LAST:event_btnCancelarActionPerformed

    private void btnLimpiarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnLimpiarActionPerformed
        if(!modoEdicion){limpiarCamposFormulario();prepararModalidades("Observación");if(modoUrgencia){aplicarModoUrgenciaUI(true);actualizarDatosUrgencia();}}
    }//GEN-LAST:event_btnLimpiarActionPerformed

    private void jcbTurnoExtracionActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jcbTurnoExtracionActionPerformed
        try {
            int idx = jcbTurnoExtracion.getSelectedIndex();
            if (idx <= 0) {
                lbTurnoExtraccion.setText("Turno: *");
                return;
            }
            String label = (String) jcbTurnoExtracion.getSelectedItem();
            if (label == null || label.isBlank()) {
                lbTurnoExtraccion.setText("Turno: *");
                return;
            }
            lbTurnoExtraccion.setText("Turno: *  " + label);
        } catch (Exception ignore) {
        }
    }//GEN-LAST:event_jcbTurnoExtracionActionPerformed

    private void btnRegistrarIngresoHospitalizacionActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnRegistrarIngresoHospitalizacionActionPerformed
        String estadoSel = getEstadoSeleccionado();
        if (!hospitalizacionService.puedeRegistrarIngreso()) return;
        if (estadoSel == null) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro para registrar ingreso.");
            return;
        }
        if (!Constantes.ESTADO_HOSPITALIZACION_PENDIENTE.equals(estadoSel)) {
            JOptionPane.showMessageDialog(this, "Solo se puede registrar ingreso si el estado es Pendiente.", "Acción no permitida", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (editarHospitalizacionSeleccionada()) {
            modoEdicion = true;
            jpHeader.setVisible(false);
            //deshabilitarHeader();
            jpListaHospitalizaciones.setVisible(false);

            // Mostrar datos de la agenda (Dueño/Mascota/Motivo/Veterinario/Fecha/Turno) precargados
            // pero en modo SOLO LECTURA para el flujo de Registrar Ingreso.
            jpAgendarHospitalizacion.setVisible(true);
            jpRegistrarIngresos.setVisible(true);
            jpAltaPaciente.setVisible(false);
            jpButtonPanel.setVisible(true);

            // Bloquear edición de datos de agenda: en este flujo sólo se registra el ingreso
            // (diagnóstico), manteniendo el resto como referencia.
            try {
                jcbClienteDueño.setEnabled(false);
                jcbPaciente.setEnabled(false);
                jcbMotivo.setEnabled(false);
                jcbVeterinario.setEnabled(false);
                jdcFechaTurnoHospitalizacion.setEnabled(false);
                jdcFechaDeIngreso.setEnabled(false);
                jcbTurnoExtracion.setEnabled(false);
                lbTituloAgendaHospitalizacion.setText("Datos del paciente");prepararModalidades(hospitalizacion.getModalidad());modalidad.setEnabled(false);buscarCliente.setEnabled(false);quitarCliente.setEnabled(false);campoVet.setVisible(true);campoFecha.setVisible(false);campoTurno.setVisible(true);elegirHorario.setVisible(true);elegirHorario.setEnabled(false);actualizarHorario();actualizarResumenPaciente();datosUrgencia.setVisible(true);tituloIngresoUrgente.setVisible(true);actualizarDatosUrgencia();btnLimpiar.setVisible(false);btnGuardar.setText("Registrar ingreso");EstiloHibrido.iconosBoton("registrar_ingreso_primario.svg",btnGuardar);btnGuardar.setEnabled(hospitalizacionService.puedeRegistrarIngreso());
            } catch (Exception ignore) {
            }

            // En registrar ingreso, habilitamos campos clínicos
            taDiagnosticoHospitalizacion.setEnabled(true);
            // Regla: en "Registrar Ingreso" solo se actualiza Diagnóstico
            taTratamiento.setEnabled(false);
            spHoraHospitalizacion.setEnabled(false);
            jdcFechaDeIngreso.setEnabled(false);
        }
    }//GEN-LAST:event_btnRegistrarIngresoHospitalizacionActionPerformed

    private void btnAltaPacienteHospitalizacionActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnAltaPacienteHospitalizacionActionPerformed
        String estadoSel = getEstadoSeleccionado();
        if (!hospitalizacionService.puedeRegistrarAlta()) return;
        if (estadoSel == null) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro para dar el alta.");
            return;
        }
        if (!Constantes.ESTADO_HOSPITALIZACION_INTERNADO.equals(estadoSel)) {
            JOptionPane.showMessageDialog(this, "Solo se puede dar el alta si el estado es Internado.", "Acción no permitida", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (editarHospitalizacionSeleccionada()) {
            modoEdicion = true;
            jpHeader.setVisible(false);
            //deshabilitarHeader();
            jpListaHospitalizaciones.setVisible(false);
            jpAgendarHospitalizacion.setVisible(false);
            jpRegistrarIngresos.setVisible(false);
            jpAltaPaciente.setVisible(true);
            jpButtonPanel.setVisible(true);
            // En alta, habilitar fecha alta (si aplica)
            configurarRestriccionFechaAlta();spFechaHoraAlta.setValue(new Date());resumenAlta.setText("Paciente: "+hospitalizacion.getMascota().getNombre()+" | Veterinario de ingreso: "+nombreCompletoUsuario(hospitalizacion.getVeterinarioIngreso()));btnLimpiar.setVisible(false);btnGuardar.setText("Dar alta médica");btnGuardar.setEnabled(permiso("GUARDAR"));
            spFechaHoraAlta.setEnabled(true);
            taTratamiento.setEnabled(true);
        }
    }//GEN-LAST:event_btnAltaPacienteHospitalizacionActionPerformed

    private void btnImprimirRegistroActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnImprimirRegistroActionPerformed
        btnImprimirRegistroAction();
    }//GEN-LAST:event_btnImprimirRegistroActionPerformed

    private void btnVerRegistroActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVerRegistroActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_btnVerRegistroActionPerformed

    // -------------------- Registro: ver / imprimir --------------------
    private Hospitalizacion obtenerHospitalizacionSeleccionadaDesdeTabla() {
        int fila = filaSeleccionadaHospitalizacion();
        if (fila < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro en la tabla.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        try {
            int modelRow = tableHospitalizaciones.convertRowIndexToModel(fila);
            Integer id = (Integer) tableHospitalizaciones.getModel().getValueAt(modelRow, 1);
            Hospitalizacion h = hospitalizacionControlador.buscarHospitalizacionPorId(id);
            if (h == null) {
                JOptionPane.showMessageDialog(this, "No se encontró el registro seleccionado.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return null;
            }
            return h;
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo leer el registro seleccionado.", "Error", JOptionPane.ERROR_MESSAGE);
            return null;
        }
    }

    private void btnVerRegistroAction() {
        Hospitalizacion h = obtenerHospitalizacionSeleccionadaDesdeTabla();
        if (h == null) {
            return;
        }
        RegistroHospitalizacionDialog.mostrar(SwingUtilities.getWindowAncestor(this), h);
    }

    private void btnImprimirRegistroAction() {
        Hospitalizacion h = obtenerHospitalizacionSeleccionadaDesdeTabla();
        if (h == null) {
            return;
        }

        // 1. Armamos los parámetros del reporte (manteniendo tus claves)
        ReporteRequest req = new ReporteRequest()
                .put("hospitalizacion", h)
                .put("usuario", Application.getNombreApellidoUsuarioLogeado());

        // 2. 🚀 AL EJECUTOR: Limpio de "new", usa el Singleton del profesor y corre con cartel de carga
        veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(this,
                "Configurar informe de hospitalización", ReporteTipo.HOSPITALIZACION_REGISTRO, req);
    }

    private String construirResumenConfirmacionHospitalizacion(Mascota mascota, Usuario vet, LocalDate fechaIngreso, AgendaSlot slotSel) {
        StringBuilder sb = new StringBuilder("<html>");
        sb.append(modoUrgencia?"<b>Vas a registrar un ingreso urgente</b><br><br>":"<b>Vas a programar una nueva hospitalización</b><br><br>");

        // Mascota + Cliente
        String mascotaTxt = (mascota != null)
                ? (valorSeguro(mascota.getNombre()) + " (" + valorSeguro(mascota.getEspecie()) + (mascota.getRaza() != null && !mascota.getRaza().isBlank() ? " - " + mascota.getRaza() : "") + ")")
                : "-";
        String clienteTxt = "-";
        try {
            if (mascota != null && mascota.getCliente() != null) {
                clienteTxt = valorSeguro(mascota.getCliente().getPersona().getNombre()) + (mascota.getCliente().getPersona().getApellido() != null ? " " + mascota.getCliente().getPersona().getApellido() : "");
                clienteTxt = clienteTxt.trim();
            }
        } catch (Exception ignore) {
        }

        sb.append("<b>Cliente:</b> ").append(escapeHtml(clienteTxt)).append("<br>");
        sb.append("<b>Mascota:</b> ").append(escapeHtml(mascotaTxt)).append("<br>");

        // Motivo
        String motivo = (jcbMotivo.getSelectedIndex() > 0) ? String.valueOf(jcbMotivo.getSelectedItem()) : "-";
        if(mostrarModalidad)sb.append("<b>Tipo de atención:</b> ").append(escapeHtml(String.valueOf(modalidad.getSelectedItem()))).append("<br>");
        sb.append("<b>Motivo:</b> ").append(escapeHtml(motivo)).append("<br>");

        // Fecha/Hora/Veterinario (slot o urgencia)
        LocalDate f = fechaIngreso;
        LocalTime h = null;
        Usuario v = vet;

        if (!modoUrgencia && slotSel != null) {
            try {
                f = slotSel.getFecha();
                h = slotSel.getHoraInicio();
                v = slotSel.getVeterinario();
            } catch (Exception ignore) {
            }
        } else {
            h = getHoraSpinnerHospitalizacion();
        }

        // Si el usuario seleccionó un veterinario en el combo, ese es el "source of truth" para el resumen
        try {
            Usuario vetSel = getVeterinarioSeleccionado();
            if (!modoUrgencia && vetSel != null) {
                v = vetSel;
            }
        } catch (Exception ignore) {
        }

        sb.append("<b>Ingreso:</b> ").append(escapeHtml(formatearFecha(f))).append(" ").append(escapeHtml(formatearHora(h))).append("<br>");
        sb.append("<b>Veterinario:</b> ").append(escapeHtml(nombreVisibleUsuario(v))).append("<br>");

        // Estado previsto
        String estadoPrev = modoUrgencia ? (Hospitalizacion.MODALIDADES_OBSERVACION.contains(String.valueOf(modalidad.getSelectedItem()))?"En observación":Constantes.ESTADO_HOSPITALIZACION_INTERNADO) : Constantes.ESTADO_HOSPITALIZACION_PENDIENTE;
        sb.append("<b>Estado inicial:</b> ").append(escapeHtml(estadoPrev)).append("<br>");

        // Diagnóstico / Tratamiento (vista previa)
        String diag = taDiagnosticoHospitalizacion.getText();
        String trat = taTratamiento.getText();
        if (diag != null && !diag.isBlank()) {
            sb.append("<br><b>Diagnóstico:</b><br>")
                    .append(escapeHtml(recortar(diag, 220))).append("<br>");
        }
        if (trat != null && !trat.isBlank()) {
            sb.append("<br><b>Tratamiento:</b><br>")
                    .append(escapeHtml(recortar(trat, 220))).append("<br>");
        }

        sb.append("<br>¿Confirmás el registro?</html>");
        return sb.toString();
    }

    private String valorSeguro(String s) {
        return (s == null || s.isBlank()) ? "-" : s.trim();
    }

    private String recortar(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.trim().replaceAll("\\s+", " ");
        if (t.length() <= max) {
            return t;
        }
        return t.substring(0, Math.max(0, max - 3)) + "...";
    }

    private String formatearFecha(LocalDate d) {
        if (d == null) {
            return "-";
        }
        try {
            return d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (Exception e) {
            return String.valueOf(d);
        }
    }

    private String formatearHora(LocalTime t) {
        if (t == null) {
            return "-";
        }
        try {
            return t.format(DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception e) {
            return String.valueOf(t);
        }
    }

    private String nombreVisibleUsuario(Usuario u) {
        if (u == null) {
            return "-";
        }
        try {
            if (u.getPersona() != null) {
                String n = u.getPersona().getNombre() != null ? u.getPersona().getNombre() + " " : " ";
                String m = u.getPersona().getApellido() != null ? u.getPersona().getApellido() : " ";
                n = n.trim() + m.trim();
                if (!n.isBlank()) {
                    return n;
                }
            }
        } catch (Exception ignore) {
        }
        try {
            if (u.getNombreUsuario() != null && !u.getNombreUsuario().isBlank()) {
                return u.getNombreUsuario();
            }
        } catch (Exception ignore) {
        }
        return u.toString();
    }

    private String escapeHtml(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnAgendarHospitalizacion;
    private javax.swing.JButton btnAltaPacienteHospitalizacion;
    private javax.swing.JButton btnCancelar;
    private javax.swing.JButton btnCancelarHospitalizacion;
    private javax.swing.JButton btnEditarHospitalizacion;
    private javax.swing.JButton btnGuardar;
    private javax.swing.JButton btnImprimirRegistro;
    private javax.swing.JButton btnLimpiar;
    private javax.swing.JButton btnRegistrarIngresoHospitalizacion;
    private javax.swing.JButton btnVerRegistro;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator4;
    private javax.swing.JSeparator jSeparator5;
    private javax.swing.JSeparator jSeparator6;
    private javax.swing.JSeparator jSeparator7;
    private javax.swing.JSeparator jSeparator8;
    private javax.swing.JComboBox jcbClienteDueño;
    private javax.swing.JComboBox<String> jcbFiltroEstado;
    private javax.swing.JComboBox<String> jcbMotivo;
    private javax.swing.JComboBox jcbPaciente;
    private javax.swing.JComboBox jcbTurnoExtracion;
    private javax.swing.JComboBox<String> jcbVeterinario;
    private com.toedter.calendar.JDateChooser jdcFechaDeIngreso;
    private com.toedter.calendar.JDateChooser jdcFechaTurnoHospitalizacion;
    private javax.swing.JPanel jpAgendarHospitalizacion;
    private javax.swing.JPanel jpAltaPaciente;
    private javax.swing.JPanel jpButtonPanel;
    private javax.swing.JPanel jpHeader;
    private javax.swing.JPanel jpListaHospitalizaciones;
    private javax.swing.JPanel jpRegistrarIngresos;
    private javax.swing.JLabel lbAltaPaciente;
    private javax.swing.JLabel lbBuscar;
    private javax.swing.JLabel lbBusqueda;
    private javax.swing.JLabel lbCliente;
    private javax.swing.JLabel lbDiagnostico;
    private javax.swing.JLabel lbEstado;
    private javax.swing.JLabel lbFechaExtracción;
    private javax.swing.JLabel lbFechaIngreso;
    private javax.swing.JLabel lbFechaNacimiento1;
    private javax.swing.JLabel lbHora;
    private javax.swing.JLabel lbInternaciones;
    private javax.swing.JLabel lbListaDeHospitalizaciones;
    private javax.swing.JLabel lbMotivo;
    private javax.swing.JLabel lbPaciente;
    private javax.swing.JLabel lbRegistarIngresos;
    private javax.swing.JLabel lbTituloAgendaHospitalizacion;
    private javax.swing.JLabel lbTratamiento;
    private javax.swing.JLabel lbTurnoExtraccion;
    private javax.swing.JLabel lbVeterinarioAsignado;
    private javax.swing.JSpinner spFechaHoraAlta;
    private javax.swing.JSpinner spHoraHospitalizacion;
    private javax.swing.JScrollPane spTableHospitalizaciones;
    private javax.swing.JTextArea taDiagnosticoHospitalizacion;
    private javax.swing.JTextArea taTratamiento;
    private javax.swing.JTable tableHospitalizaciones;
    private javax.swing.JTextField txtBusqueda;
    // End of variables declaration//GEN-END:variables
}
