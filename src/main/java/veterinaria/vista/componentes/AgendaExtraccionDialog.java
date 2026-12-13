package veterinaria.vista.componentes;

import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.AgendaSlot;
import veterinaria.entidad.Usuario;
import veterinaria.servicio.AgendaSlotService;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.table.TableGradientCell;

/** Agenda semanal de extracciones. Elegir un horario asigna un profesional libre. La reserva se confirma al guardar el pedido. */
public final class AgendaExtraccionDialog {
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEE dd/MM", Locale.forLanguageTag("es-AR"));
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private AgendaExtraccionDialog() {}

    public static AgendaSlot elegir(Component padre, List<Usuario> veterinarios, AgendaSlotService servicio,
            Predicate<LocalDate> habilitado, AgendaSlot actual, AgendaSlot preseleccionado) {
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(padre), "Elegir turno de extracción", Dialog.ModalityType.APPLICATION_MODAL);
        JPanel cuerpo = new JPanel(new MigLayout("insets 16, fill, wrap 1, gapy 10", "[grow,fill]", "[][][][grow,fill][][]"));
        JLabel titulo = new JLabel("Agenda de extracciones");
        EstiloHibrido.tituloPrincipal(titulo);
        cuerpo.add(titulo);
        JPanel navegacion = new JPanel(new MigLayout("insets 0, fillx", "[][][][grow]"));
        JButton anterior = new JButton("‹ Semana anterior"), hoy = new JButton("Hoy"), siguiente = new JButton("Semana siguiente ›");
        EstiloHibrido.botonesSecundarios(anterior, hoy, siguiente);
        JLabel semanaTexto = new JLabel();
        navegacion.add(anterior); navegacion.add(hoy); navegacion.add(siguiente); navegacion.add(semanaTexto, "align right");
        cuerpo.add(navegacion);
        JPanel dias = new JPanel(new GridLayout(1, 7, 6, 0));
        cuerpo.add(dias);
        DefaultTableModel modelo = new DefaultTableModel(new String[]{"Horario", "Veterinario asignado", "Disponibilidad"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modelo);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        EstiloHibrido.tablaClientes(tabla, -1);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        for (int i=0;i<3;i++) tabla.getColumnModel().getColumn(i).setCellRenderer(new TableGradientCell(-1));
        tabla.getColumnModel().getColumn(0).setPreferredWidth(140);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(350);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(130);
        PaginacionTablas paginas = new PaginacionTablas(tabla, new JTextField(), 8, 0, 1);
        paginas.preservarRenderizadoresPersonalizados();
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        scroll.setPreferredSize(new Dimension(730, 265));
        cuerpo.add(EstiloHibrido.tablaRedondeada(scroll), "grow");
        cuerpo.add(paginas.getControles(), "align center");
        JLabel aviso = new JLabel("Seleccioná un horario disponible.");
        JButton cancelar = new JButton("Cancelar"), usar = new JButton("Usar este horario");
        EstiloHibrido.botonesSecundarios(cancelar); EstiloHibrido.botonesPrimarios(usar);
        usar.setEnabled(false);
        JPanel pie = new JPanel(new MigLayout("insets 0, fillx", "[grow][][]"));
        pie.add(aviso); pie.add(cancelar); pie.add(usar);
        cuerpo.add(pie);
        AgendaSlot[] resultado = {null};
        List<AgendaSlot> opciones = new ArrayList<>();
        LocalDate inicial = preseleccionado == null ? LocalDate.now() : preseleccionado.getFecha();
        if (inicial.isBefore(LocalDate.now())) inicial = LocalDate.now();
        LocalDate[] fecha = {inicial};
        LocalDate[] lunes = {inicial.minusDays(inicial.getDayOfWeek().getValue()-1)};
        int[] revision = {0};
        Runnable cargar = () -> {
            int version = ++revision[0];
            LocalDate dia = fecha[0];
            tabla.clearSelection(); modelo.setRowCount(0); opciones.clear(); usar.setEnabled(false);
            paginas.actualizar();
            if (!habilitado.test(dia)) { aviso.setText("El servicio no atiende este día."); return; }
            aviso.setText("Consultando horarios disponibles...");
            new SwingWorker<List<AgendaSlot>, Void>() {
                @Override protected List<AgendaSlot> doInBackground() {
                    List<AgendaSlot> disponibles = new ArrayList<>();
                    for (Usuario vet : veterinarios) disponibles.addAll(servicio.listarLibres(dia, vet));
                    if (actual != null && dia.equals(actual.getFecha())) disponibles.add(actual);
                    LocalTime ahora = LocalTime.now();
                    disponibles.removeIf(s -> (actual == null || !Objects.equals(actual.getIdSlot(), s.getIdSlot()))
                            && dia.equals(LocalDate.now()) && s.getHoraInicio().isBefore(ahora));
                    disponibles.sort(Comparator.comparing(AgendaSlot::getHoraInicio)
                            .thenComparing(s -> actual != null && Objects.equals(actual.getIdSlot(), s.getIdSlot()) ? 0 : 1)
                            .thenComparing(s -> s.getVeterinario().getIdUsuario()));
                    // Un horario por franja: se asigna automáticamente un profesional disponible.
                    Map<String,AgendaSlot> franjas = new LinkedHashMap<>();
                    for (AgendaSlot s : disponibles) franjas.putIfAbsent(s.getHoraInicio()+"-"+s.getHoraFin(), s);
                    return new ArrayList<>(franjas.values());
                }
                @Override protected void done() {
                    if (version != revision[0] || !d.isDisplayable()) return;
                    try {
                        opciones.addAll(get());
                        for (AgendaSlot s : opciones) modelo.addRow(new Object[]{s.getHoraInicio().format(HORA)+" - "+s.getHoraFin().format(HORA),
                                nombre(s.getVeterinario()), actual != null && Objects.equals(actual.getIdSlot(), s.getIdSlot()) ? "Turno actual" : "Libre"});
                        paginas.actualizar();
                        aviso.setText(opciones.isEmpty() ? "No hay horarios libres para este día." : opciones.size()+" horarios disponibles");
                    } catch (Exception ex) { aviso.setText("No se pudieron consultar los horarios. Elegí otro día para reintentar."); }
                }
            }.execute();
        };
        Runnable dibujar = () -> {
            dias.removeAll();
            semanaTexto.setText(lunes[0].format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" – "+lunes[0].plusDays(6).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            LocalDate inicioHoy = LocalDate.now().minusDays(LocalDate.now().getDayOfWeek().getValue()-1);
            anterior.setEnabled(lunes[0].isAfter(inicioHoy));
            for (int i=0;i<7;i++) {
                LocalDate dia = lunes[0].plusDays(i);
                boolean pasado = dia.isBefore(LocalDate.now()), atiende = habilitado.test(dia);
                JButton boton = new JButton("<html><center>"+dia.format(DIA)+"<br>"+(pasado?"Pasado":atiende?"Consultar":"Sin atención")+"</center></html>");
                if (dia.equals(fecha[0])) EstiloHibrido.botonesPrimarios(boton); else EstiloHibrido.botonesSecundarios(boton);
                boton.setEnabled(!pasado && atiende);
                boton.setPreferredSize(new Dimension(98, 48));
                boton.addActionListener(e -> { fecha[0]=dia; for(Component comp:dias.getComponents()) if(comp instanceof JButton b) EstiloHibrido.botonesSecundarios(b); EstiloHibrido.botonesPrimarios(boton); cargar.run(); });
                dias.add(boton);
            }
            dias.revalidate(); dias.repaint(); cargar.run();
        };
        anterior.addActionListener(e -> { lunes[0]=lunes[0].minusWeeks(1); fecha[0]=lunes[0].isBefore(LocalDate.now())?LocalDate.now():lunes[0]; dibujar.run(); });
        siguiente.addActionListener(e -> { lunes[0]=lunes[0].plusWeeks(1); fecha[0]=lunes[0]; dibujar.run(); });
        hoy.addActionListener(e -> { fecha[0]=LocalDate.now(); lunes[0]=fecha[0].minusDays(fecha[0].getDayOfWeek().getValue()-1); dibujar.run(); });
        tabla.getSelectionModel().addListSelectionListener(e -> usar.setEnabled(tabla.getSelectedRow()>=0));
        usar.addActionListener(e -> { int fila=tabla.getSelectedRow(); if(fila>=0) { int m=tabla.convertRowIndexToModel(fila); if(m<opciones.size()) { resultado[0]=opciones.get(m); d.dispose(); } } });
        cancelar.addActionListener(e -> d.dispose());
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        d.setContentPane(cuerpo); d.pack();
        Rectangle area=EstiloHibrido.areaUtilDialogo(d);
        d.setSize(Math.min(850,area.width-32), Math.min(520,area.height-40));
        EstiloHibrido.centrarDialogo(d);
        SwingUtilities.invokeLater(dibujar);
        d.setVisible(true);
        return resultado[0];
    }
    private static String nombre(Usuario u) {
        if(u==null) return "";
        if(u.getPersona()==null) return Objects.toString(u.getNombreUsuario(),"");
        return (Objects.toString(u.getPersona().getNombre(),"")+" "+Objects.toString(u.getPersona().getApellido(),"")).strip();
    }
}
