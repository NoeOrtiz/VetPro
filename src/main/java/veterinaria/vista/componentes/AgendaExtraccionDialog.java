package veterinaria.vista.componentes;

import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.AgendaSlot;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.vista.table.TableGradientCell;

/** Agenda semanal por servicio. La reserva se confirma al guardar el pedido. */
public final class AgendaExtraccionDialog {
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEE dd/MM", Locale.forLanguageTag("es-AR"));
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private AgendaExtraccionDialog() {}

    public static AgendaSlot elegir(Component padre, veterinaria.servicio.AgendaLaboratorioService servicio,
            veterinaria.entidad.Laboratorio actual, AgendaSlot preseleccionado) {
        return elegirServicio(padre, "Elegir turno de extracción", "Agenda de extracciones", "Laboratorio",
                servicio::habilitado, dia -> servicio.listarDisponibles(dia, actual == null ? null : actual.getIdLaboratorio()),
                s -> actual != null && Objects.equals(actual.getFechaExtraccion(), s.getFecha()) && Objects.equals(actual.getHoraExtraccion(), s.getHoraInicio()),
                preseleccionado);
    }

    public static AgendaSlot elegirServicio(Component padre, String tituloDialogo, String tituloAgenda, String nombreServicio,
            java.util.function.Predicate<LocalDate> habilitado, java.util.function.Function<LocalDate,List<AgendaSlot>> disponibles,
            java.util.function.Predicate<AgendaSlot> turnoActual, AgendaSlot preseleccionado) {
        return elegirServicio(padre,tituloDialogo,tituloAgenda,nombreServicio,habilitado,disponibles,turnoActual,preseleccionado,dia->false);
    }

    public static AgendaSlot elegirServicio(Component padre, String tituloDialogo, String tituloAgenda, String nombreServicio,
            java.util.function.Predicate<LocalDate> habilitado, java.util.function.Function<LocalDate,List<AgendaSlot>> disponibles,
            java.util.function.Predicate<AgendaSlot> turnoActual, AgendaSlot preseleccionado, java.util.function.Predicate<LocalDate> sinHorarios) {
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(padre), tituloDialogo, Dialog.ModalityType.APPLICATION_MODAL);
        JPanel cuerpo = new JPanel(new MigLayout("insets 16, fill, wrap 1, gapy 10", "[grow,fill]", "[][][][grow,fill][][]"));
        JLabel titulo = new JLabel(tituloAgenda);
        EstiloHibrido.tituloPrincipal(titulo);
        cuerpo.add(titulo);
        JPanel navegacion = new JPanel(new MigLayout("insets 0, fillx", "[][][][grow]"));
        JButton anterior = new JButton("‹ Semana anterior"), hoy = new JButton("Hoy"), siguiente = new JButton("Semana siguiente ›");
        EstiloHibrido.botonesSecundarios(anterior, hoy, siguiente);
        JLabel semanaTexto = new JLabel();
        igualarBotones(anterior, hoy, siguiente);
        navegacion.add(anterior); navegacion.add(hoy); navegacion.add(siguiente); navegacion.add(semanaTexto, "align right");
        cuerpo.add(navegacion);
        JPanel dias = new JPanel(new GridLayout(1, 7, 6, 0));
        cuerpo.add(dias);
        DefaultTableModel modelo = new DefaultTableModel(new String[]{"Horario", "Laboratorio".equals(nombreServicio)||"Peluquería".equals(nombreServicio)?"Servicio":"Veterinario", "Disponibilidad"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JLabel mensajeCentral = new JLabel("Consultando horarios disponibles...", SwingConstants.CENTER);
        mensajeCentral.setFont(mensajeCentral.getFont().deriveFont(Font.BOLD, 16f));
        mensajeCentral.setForeground(UIManager.getColor("Label.foreground"));
        mensajeCentral.setOpaque(false);
        JTable tabla = new JTable(modelo);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        EstiloHibrido.tablaClientes(tabla, -1);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        for (int i=0;i<3;i++) tabla.getColumnModel().getColumn(i).setCellRenderer(new TableGradientCell(-1));
        tabla.getColumnModel().getColumn(0).setPreferredWidth(140);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(350);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(130);
        tabla.getColumnModel().getColumn(2).setCellRenderer(new TableGradientCell(-1) {
            private String estado;
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int col) {
                super.getTableCellRendererComponent(t, "", s, f, r, col);
                estado = Objects.toString(v, "");
                return this;
            }
            @Override protected void paintComponent(Graphics original) {
                super.paintComponent(original);
                if (estado == null || estado.isBlank()) return;
                Graphics2D g = (Graphics2D) original.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    boolean libre = "Libre".equals(estado);
                    String tipo = libre ? "ok" : "info";
                    Color fondo = UIManager.getColor("App.status." + tipo + ".background");
                    Color texto = UIManager.getColor("App.status." + tipo + ".foreground");
                    boolean oscuro = com.formdev.flatlaf.FlatLaf.isLafDark();
                    if (fondo == null) fondo = new Color(libre ? (oscuro ? 0x214D39 : 0xDDF2E4) : (oscuro ? 0x1C3D5C : 0xDFEDFA));
                    if (texto == null) texto = new Color(libre ? (oscuro ? 0x9BDEB4 : 0x20633A) : (oscuro ? 0xA9D5F5 : 0x185481));
                    g.setFont(getFont()); FontMetrics fm = g.getFontMetrics();
                    int w = fm.stringWidth(estado) + 16, h = fm.getHeight() + 6;
                    int x = (getWidth()-w)/2, y = (getHeight()-h)/2;
                    g.setColor(fondo); g.fillRoundRect(x,y,w,h,h,h);
                    g.setColor(texto); g.drawString(estado,x+8,y+3+fm.getAscent());
                } finally { g.dispose(); }
            }
        });
        PaginacionTablas paginas = new PaginacionTablas(tabla, new JTextField(), 30, 0, 1);
        paginas.preservarRenderizadoresPersonalizados();
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setWheelScrollingEnabled(false);
        scroll.setMinimumSize(new Dimension(0, 0));
        scroll.setPreferredSize(new Dimension(730, 370));
        JComponent tablaContenedor = EstiloHibrido.tablaRedondeada(scroll);
        tablaContenedor.setMinimumSize(new Dimension(0, 0));
        JPanel areaTabla = new JPanel(new BorderLayout()) {
            @Override public void doLayout() {
                tablaContenedor.setBounds(0,0,getWidth(),getHeight());
                mensajeCentral.setBounds(12, 40, Math.max(0,getWidth()-24), Math.max(0,getHeight()-40));
            }
        };
        areaTabla.add(tablaContenedor, BorderLayout.CENTER);
        areaTabla.add(mensajeCentral, BorderLayout.NORTH);
        areaTabla.setComponentZOrder(mensajeCentral, 0);
        cuerpo.add(areaTabla, "grow");
        paginas.activarTamanoAdaptable();
        cuerpo.add(paginas.getControles(), "align center");
        JLabel aviso = new JLabel("Seleccioná un horario disponible.");
        aviso.setFont(aviso.getFont().deriveFont(Font.BOLD, 13f));
        java.util.function.Consumer<String> mostrarAviso = texto -> {
            aviso.setText(texto);
            mensajeCentral.setText(texto);
            mensajeCentral.setVisible(modelo.getRowCount()==0);
            areaTabla.repaint();
        };
        JButton cancelar = new JButton("Cancelar"), usar = new JButton("Usar este horario");
        EstiloHibrido.botonesSecundarios(cancelar); EstiloHibrido.botonesPrimarios(usar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", cancelar);
        igualarBotones(cancelar, usar);
        usar.setEnabled(false);
        JPanel pie = new JPanel(new MigLayout("insets 0, fillx", "[grow][][]"));
        pie.add(aviso); pie.add(cancelar, "h 34!"); pie.add(usar, "h 34!");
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
            if (!habilitado.test(dia)) { mostrarAviso.accept("El servicio no atiende este día."); return; }
            mostrarAviso.accept("Consultando horarios disponibles...");
            new SwingWorker<List<AgendaSlot>, Void>() {
                @Override protected List<AgendaSlot> doInBackground() {
                    return disponibles.apply(dia);
                }
                @Override protected void done() {
                    if (version != revision[0] || !d.isDisplayable()) return;
                    try {
                        opciones.addAll(get());
                        if("Peluquería".equals(nombreServicio)){LocalDateTime ahora=LocalDateTime.now();opciones.removeIf(s->s.getFecha().atTime(s.getHoraInicio()).isBefore(ahora));}
                        for (AgendaSlot s : opciones) modelo.addRow(new Object[]{s.getHoraInicio().format(HORA)+" - "+s.getHoraFin().format(HORA),
                                nombreServicio, turnoActual.test(s) ? "Turno actual" : "Libre"});
                        paginas.actualizar();
                        mostrarAviso.accept(opciones.isEmpty() ? "No hay horarios libres para este día." : opciones.size()+" horarios disponibles");
                    } catch (Exception ex) { mostrarAviso.accept("No se pudieron consultar los horarios. Elegí otro día para reintentar."); }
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
                boolean pasado = dia.isBefore(LocalDate.now()), atiende = !pasado && habilitado.test(dia);
                boolean agotado=atiende&&sinHorarios.test(dia);
                JButton boton = new JButton("<html><center>"+dia.format(DIA)+"<br>"+(pasado?"Pasado":!atiende?"Sin atención":agotado?"Sin horarios":"Consultar")+"</center></html>");
                if (dia.equals(fecha[0])&&!pasado&&atiende&&!agotado) EstiloHibrido.botonesPrimarios(boton); else EstiloHibrido.botonesSecundarios(boton);
                boton.setEnabled(!pasado && atiende && !agotado);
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
        usar.addActionListener(e -> { int fila=tabla.getSelectedRow(); if(fila>=0) { int m=tabla.convertRowIndexToModel(fila); if(m<opciones.size()) { AgendaSlot elegido=opciones.get(m);if("Peluquería".equals(nombreServicio)&&elegido.getFecha().atTime(elegido.getHoraInicio()).isBefore(LocalDateTime.now())){dibujar.run();return;} resultado[0]=elegido; d.dispose(); } } });
        cancelar.addActionListener(e -> d.dispose());
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        d.setContentPane(cuerpo); d.pack();
        Rectangle area=EstiloHibrido.areaUtilDialogo(d);
        int altoDeseado = com.formdev.flatlaf.util.UIScale.scale(680);
        d.setSize(Math.min(com.formdev.flatlaf.util.UIScale.scale(980),area.width-32), Math.min(altoDeseado,area.height-64));
        EstiloHibrido.centrarDialogo(d);
        SwingUtilities.invokeLater(dibujar);
        d.setVisible(true);
        return resultado[0];
    }
    private static void igualarBotones(JButton... botones) {
        EstiloHibrido.alturaAcciones(botones);
        int ancho = com.formdev.flatlaf.util.UIScale.scale(120);
        int alto = com.formdev.flatlaf.util.UIScale.scale(EstiloHibrido.ALTO_BOTON_ACCION);
        for (JButton boton : botones) ancho = Math.max(ancho, boton.getPreferredSize().width);
        Dimension medida = new Dimension(ancho, alto);
        for (JButton boton : botones) {
            boton.setPreferredSize(medida);
            boton.setMinimumSize(medida);
            boton.setMaximumSize(medida);
        }
    }
}
