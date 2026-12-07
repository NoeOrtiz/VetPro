package veterinaria.vista;

import veterinaria.vista.application.form.FichaDialog;
import java.util.List;
import javax.swing.table.DefaultTableModel;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.JOptionPane;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.controlador.HistoriaEventoControlador;
import veterinaria.controlador.MascotaControlador;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.HistoriaEvento;
import veterinaria.entidad.Mascota;
import veterinaria.util.PermisoUI;
import veterinaria.reportes.pdf.ReporteEjecutor;

public class FormHistoriaClinica extends javax.swing.JPanel {

    private static final int[] COLUMNAS_BUSQUEDA = {2, 3, 4, 5};
    private final JButton btnImprimirEvento = new JButton("Imprimir evento");
    private final JTextField buscarPaciente = new JTextField();
    private final JButton btnBuscarPaciente = new JButton("Buscar");
    private final javax.swing.JLabel estadoHistoria = new javax.swing.JLabel();
    private javax.swing.SwingWorker<List<HistoriaEvento>, Void> cargaHistoria;
    private Mascota mascotaSeleccionada;
    private veterinaria.util.PaginacionTablas paginacionHistoria;
    private final javax.swing.JTextField buscarRegistros = new javax.swing.JTextField(22);
    private final javax.swing.JButton btnCancelarHistoria = new javax.swing.JButton("Limpiar");
    private boolean marcandoFila;
    private javax.swing.JPanel resumenPaciente;
    private final HistoriaEventoControlador historiaEventoControlador = new HistoriaEventoControlador();
    private final MascotaControlador mascotaControlador = new MascotaControlador();
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public FormHistoriaClinica() {
        initComponents();
        jPanel1.setOpaque(false);
        jPanel2.setOpaque(false);
        jPanel3.setOpaque(false);
        veterinaria.util.ui.EstiloHibrido.titulos(lbListaServicios);
        PermisoUI.aplicar(this);
        inicializarTabla();
        configurarCabeceraHistoria();
        configurarListaHistoria();
        configurarEstructuraHistoria();
        btnVerRegistros.setText("Ver ficha");
        btnImprimirListaHistorias.setText("Imprimir listado");
        btnImprimirListaHistorias.setToolTipText("Imprime las coincidencias de todas las páginas.");
        btnVerRegistros.setToolTipText("Consultar el evento sin modificar el registro original.");
        initListeners();
        actualizarCantidadRegistros(0);
        actualizarEstadoBotones();
        mostrarHistorial(false);

    }

    private void initListeners() {

        btnImprimirEvento.addActionListener(e -> imprimirEventoClinico());
        btnBuscarPaciente.addActionListener(e -> abrirSelectorPaciente());
        buscarPaciente.addActionListener(e -> abrirSelectorPaciente());

        btnVerHistoria.addActionListener(e -> {

            cargarHistoria();

        });

        // Habilita el detalle de solo lectura al seleccionar una fila
        tableHistoriaClinica.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                tableHistoriaClinica.repaint();
                actualizarEstadoBotones();
            }
        });
        tableHistoriaClinica.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                int fila = tableHistoriaClinica.rowAtPoint(e.getPoint());
                // El checkbox tiene su propio listener: no seleccionar dos veces
                // ni recalcular el listado cuando se hace clic sobre la casilla.
                int columna = tableHistoriaClinica.columnAtPoint(e.getPoint());
                if (fila >= 0 && columna >= 0
                        && tableHistoriaClinica.convertColumnIndexToModel(columna) != 0) {
                    seleccionarFilaUnica(tableHistoriaClinica.convertRowIndexToModel(fila));
                }
            }
        });
        tableHistoriaClinica.getModel().addTableModelListener(e -> {
            if (e.getType() != javax.swing.event.TableModelEvent.UPDATE
                    || e.getColumn() != 0 || e.getFirstRow() < 0) return;
            // Editor del checkbox: primero se confirma el valor, después
            // se repinta la fila COMPLETA, no solo la primera columna.
            if (!marcandoFila && Boolean.TRUE.equals(
                    tableHistoriaClinica.getModel().getValueAt(e.getFirstRow(), 0))) {
                seleccionarFilaUnica(e.getFirstRow());
            }
            tableHistoriaClinica.repaint();
        });
        btnCancelarHistoria.addActionListener(e -> limpiarPantallaHistoria());
    }

    private void seleccionarFilaUnica(int filaModelo) {
        if (marcandoFila) return;
        marcandoFila = true;
        try {
            javax.swing.table.TableModel modelo = tableHistoriaClinica.getModel();
            for (int i = 0; i < modelo.getRowCount(); i++) {
                if (!Boolean.valueOf(i == filaModelo).equals(modelo.getValueAt(i, 0)))
                    modelo.setValueAt(i == filaModelo, i, 0);
            }
            int vista = tableHistoriaClinica.convertRowIndexToView(filaModelo);
            if (vista >= 0) tableHistoriaClinica.setRowSelectionInterval(vista, vista);
        } finally {
            marcandoFila = false;
        }
        // El degradado depende de la marca en el modelo, no del foco de JTable.
        // Repintar todas las columnas en el mismo ciclo EDT.
        tableHistoriaClinica.repaint();
        actualizarEstadoBotones();
    }

    private void limpiarPantallaHistoria() {
        if (paginacionHistoria != null) paginacionHistoria.limpiarBusqueda();
        buscarPaciente.setText("");
        limpiarDetalleMascota();
        cargarHistoria();
        mostrarHistorial(false);
        buscarPaciente.requestFocusInWindow();
    }

    /** Panel de historial con búsqueda, paginación y navegación consistente con Consultas. */
    private javax.swing.JPanel campoFicha(javax.swing.JLabel etiqueta, java.awt.Component control) {
        javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.BorderLayout(0, 5));
        panel.setOpaque(false);
        panel.add(etiqueta, java.awt.BorderLayout.NORTH);
        panel.add(control, java.awt.BorderLayout.CENTER);
        panel.setMinimumSize(new java.awt.Dimension(70, 0));
        return panel;
    }

    /** Encabezado compacto, independiente del diseño generado por NetBeans. */
    private void configurarCabeceraHistoria() {
        jPanel1.removeAll();
        jPanel1.setLayout(new java.awt.BorderLayout(0, 8));
        jPanel1.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 16, 10, 16));
        jPanel1.add(lbConsumos, java.awt.BorderLayout.NORTH);

        javax.swing.JPanel selector = new javax.swing.JPanel(new java.awt.BorderLayout(8, 0));
        selector.setOpaque(false);
        lbConsumos.setText("Historia clínica");
        EstiloHibrido.tituloPrincipal(lbConsumos);
        lbPaciente.setText("Mascota:");
        lbPaciente.setLabelFor(buscarPaciente);
        buscarPaciente.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT,
                "Nombre de la mascota, dueño o DNI");
        btnImprimirHistoria.setText("Imprimir historia clínica");
        JPanel acciones = new JPanel(new net.miginfocom.swing.MigLayout("insets 0", "[]8[]", "[]"));
        acciones.setOpaque(false);
        acciones.add(btnBuscarPaciente, "h 34px!");
        acciones.add(btnCancelarHistoria, "h 34px!");
        EstiloHibrido.botonesPrimarios(btnBuscarPaciente);
        EstiloHibrido.botonesSutiles(btnCancelarHistoria);
        EstiloHibrido.iconosBoton("buscar_primario.svg", btnBuscarPaciente);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", btnCancelarHistoria);
        selector.add(lbPaciente, java.awt.BorderLayout.WEST);
        selector.add(buscarPaciente, java.awt.BorderLayout.CENTER);
        selector.add(acciones, java.awt.BorderLayout.EAST);
        jPanel1.add(selector, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel ficha = new javax.swing.JPanel(new java.awt.GridLayout(2, 3, 12, 6));
        resumenPaciente = ficha;
        ficha.setVisible(false);
        ficha.putClientProperty("FlatLaf.styleClass", "tarjeta");
        ficha.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12));
        ficha.add(campoFicha(lbDueño, txtDueño));
        ficha.add(campoFicha(lbEspecie, txtEspecie));
        ficha.add(campoFicha(lbRaza, txtRaza));
        ficha.add(campoFicha(lbRaza1, txtSexo));
        ficha.add(campoFicha(lbEdad, txtEdad));
        ficha.add(campoFicha(lbPeso, txtPeso));
        jPanel1.add(ficha, java.awt.BorderLayout.SOUTH);
    }

    private void configurarEstructuraHistoria() {
        // El GroupLayout de la versión anterior producía un ancho mínimo excesivo
        // y una barra vertical que escondía la navegación y el título.
        setLayout(new java.awt.BorderLayout(0, 6));
        add(jPanel1, java.awt.BorderLayout.NORTH);
        add(jPanel2, java.awt.BorderLayout.CENTER);
        add(jPanel3, java.awt.BorderLayout.SOUTH);
        setMinimumSize(new java.awt.Dimension(0, 0));
        jPanel1.setMinimumSize(new java.awt.Dimension(0, 0));
        jPanel2.setMinimumSize(new java.awt.Dimension(0, 0));
        scroll1.setMinimumSize(new java.awt.Dimension(0, 0));
        tableHistoriaClinica.setMinimumSize(new java.awt.Dimension(0, 0));
        tableHistoriaClinica.setPreferredSize(null);
        tableHistoriaClinica.setPreferredScrollableViewportSize(new java.awt.Dimension(780, 300));
        revalidate();
        repaint();
    }

    private void configurarListaHistoria() {
        jPanel2.removeAll();
        jPanel2.setLayout(new java.awt.BorderLayout(0, 8));
        jPanel2.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 16, 0, 16));
        javax.swing.JPanel cabecera = new javax.swing.JPanel(new java.awt.BorderLayout(12, 0));
        cabecera.setOpaque(false);
        JPanel botones = new JPanel(new net.miginfocom.swing.MigLayout("insets 0", "[]8[]8[]8[]", "[]"));
        botones.setOpaque(false);
        EstiloHibrido.botonesSecundarios(btnVerRegistros, btnImprimirEvento, btnImprimirListaHistorias, btnImprimirHistoria);
        EstiloHibrido.iconosBoton("ver_recibo.svg", btnVerRegistros);
        EstiloHibrido.iconosBoton("imprimir_recibo.svg", btnImprimirEvento, btnImprimirListaHistorias, btnImprimirHistoria);
        botones.add(btnVerRegistros, "h 34px!");
        botones.add(btnImprimirEvento, "h 34px!");
        botones.add(btnImprimirListaHistorias, "h 34px!");
        botones.add(btnImprimirHistoria, "h 34px!");
        cabecera.add(botones, java.awt.BorderLayout.EAST);

        javax.swing.JPanel buscador = new javax.swing.JPanel(new java.awt.BorderLayout(8, 0));
        buscador.setOpaque(false);
        buscador.add(new javax.swing.JLabel("Buscar registros:"), java.awt.BorderLayout.WEST);
        buscarRegistros.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT,
                "Tipo, profesional o contenido");
        buscador.add(buscarRegistros, java.awt.BorderLayout.CENTER);
        cabecera.add(buscador, java.awt.BorderLayout.CENTER);

        javax.swing.JPanel contenido = new javax.swing.JPanel(new java.awt.BorderLayout(0, 6));
        contenido.setOpaque(false);
        javax.swing.JPanel encabezadoLista = new javax.swing.JPanel(new java.awt.BorderLayout(0, 6));
        encabezadoLista.setOpaque(false);
        encabezadoLista.add(lbListaServicios, java.awt.BorderLayout.NORTH);
        encabezadoLista.add(cabecera, java.awt.BorderLayout.CENTER);
        jPanel2.add(encabezadoLista, java.awt.BorderLayout.NORTH);
        javax.swing.JPanel paginada = new javax.swing.JPanel(new java.awt.BorderLayout(0, 8));
        paginada.setOpaque(false);
        scroll1.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        scroll1.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll1.setWheelScrollingEnabled(false);
        paginada.add(EstiloHibrido.tablaRedondeada(scroll1), java.awt.BorderLayout.CENTER);
        paginacionHistoria = new veterinaria.util.PaginacionTablas(
                tableHistoriaClinica, buscarRegistros, 15,
                COLUMNAS_BUSQUEDA, COLUMNAS_BUSQUEDA);
        paginacionHistoria.activarBusquedaPorPrefijo();
        // No permitir que el resaltador de búsqueda reemplace el degradado de selección.
        paginacionHistoria.preservarRenderizadoresPersonalizados();
        // Misma X de limpieza integrada al buscador que en Consultas.
        buscarRegistros.setLayout(new java.awt.BorderLayout());
        buscarRegistros.add(paginacionHistoria.getBotonLimpiar(), java.awt.BorderLayout.EAST);
        paginada.add(paginacionHistoria.getControles(), java.awt.BorderLayout.SOUTH);
        contenido.add(paginada, java.awt.BorderLayout.CENTER);
        jPanel2.add(contenido, java.awt.BorderLayout.CENTER);
        javax.swing.SwingUtilities.invokeLater(() -> paginacionHistoria.activarFilasMultilinea(this::alturaRegistro));

        jPanel3.removeAll();
        jPanel3.setLayout(new java.awt.BorderLayout());
        jPanel3.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 16, 8, 16));
        javax.swing.JPanel contador = new javax.swing.JPanel(
                new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 2));
        contador.setOpaque(false);
        contador.add(lblCantidadReg);
        contador.add(lblCantidad);
        contador.add(estadoHistoria);
        jPanel3.add(contador, java.awt.BorderLayout.WEST);
        jPanel2.revalidate();
    }

    private void inicializarTabla() {
        DefaultTableModel model = new DefaultTableModel(
                new Object[][]{},
                new String[]{"Seleccionar", "ID", "Fecha", "Tipo", "Profesional", "Resumen", "Observaciones"}
        ) {
            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return columnIndex == 0 ? Boolean.class : Object.class;
            }
            @Override
            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return columnIndex == 0;
            }
        };
        tableHistoriaClinica.setModel(model);
        tableHistoriaClinica.getTableHeader().setReorderingAllowed(false);
        tableHistoriaClinica.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_ALL_COLUMNS);
        tableHistoriaClinica.setFillsViewportHeight(true);
        tableHistoriaClinica.setRowHeight(34);
        EstiloHibrido.tablaClientes(tableHistoriaClinica, -1);
        // Proporciones del modelo antes de ocultar el ID. Las columnas cortas
        // conservan un ancho máximo; Resumen y Observaciones absorben el resto.
        int[] widths = {92, 45, 155, 145, 175, 360, 500};
        for (int i = 0; i < widths.length; i++) {
            tableHistoriaClinica.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        // Las filas tienen altura fija para que la paginación coincida con el espacio visible.
        // Conservar el mismo degradado continuo que el módulo Consultas.
        tableHistoriaClinica.getColumnModel().getColumn(0).setCellRenderer(
                new veterinaria.vista.table.TableGradientCheckBoxRenderer());
        for (int columna : new int[]{2, 3, 4, 5, 6}) {
            tableHistoriaClinica.getColumnModel().getColumn(columna).setCellRenderer(
                    new veterinaria.vista.table.TableGradientCell() {
                        @Override public java.awt.Component getTableCellRendererComponent(
                                javax.swing.JTable tabla, Object valor, boolean seleccionado,
                                boolean foco, int fila, int columnaVista) {
                            super.getTableCellRendererComponent(
                                    tabla, valor, seleccionado, foco, fila, columnaVista);
                            String texto = valor == null ? "" : String.valueOf(valor);
                            String html = texto.replace("&", "&amp;").replace("<", "&lt;")
                                    .replace(">", "&gt;").replace("\n", "<br>");
                            // Resaltar solo el prefijo de los campos buscados.
                            String consulta = buscarRegistros.getText().trim();
                            int columnaModelo = tabla.convertColumnIndexToModel(columnaVista);
                            if (!consulta.isEmpty() && columnaModelo >= 2 && columnaModelo <= 5
                                    && veterinaria.util.ManejoTablas.coincideBusqueda(
                                            texto, consulta, true) && texto.length() >= consulta.length()) {
                                String prefijo = texto.substring(0, consulta.length());
                                String resto = texto.substring(consulta.length());
                                html = "<span style='color:#FFA500;font-weight:bold'>"
                                        + escaparHtml(prefijo) + "</span>"
                                        + escaparHtml(resto).replace("\n", "<br>");
                            }
                            setText(textoRegistroMultilinea(html, tabla.getColumnModel().getColumn(columnaVista).getWidth()));
                            setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 9, 6, 9));
                            setToolTipText(texto.isBlank() ? null : "<html><div style='width:420px'>"
                                    + html + "</div></html>");
                            return this;
                        }
                    });
        }
        tableHistoriaClinica.setToolTipText("Seleccione un registro y presione Ver ficha para leerlo completo.");
        ocultarColumnaId();
        configurarAnchosHistoria();
        limpiarTabla();
    }

    private void configurarAnchosHistoria() {
        javax.swing.table.TableColumnModel columnas = tableHistoriaClinica.getColumnModel();
        // Orden visible: Seleccionar, Fecha, Tipo, Profesional, Resumen, Observaciones.
        int[] fijos = {100, 168, 155, 185};
        for (int i = 0; i < fijos.length; i++) {
            javax.swing.table.TableColumn columna = columnas.getColumn(i);
            columna.setMinWidth(i == 0 ? 82 : (i == 1 ? 120 : 78));
            columna.setMaxWidth(fijos[i]);
            columna.setPreferredWidth(fijos[i]);
        }
        columnas.getColumn(4).setMinWidth(100);
        columnas.getColumn(4).setPreferredWidth(330);
        columnas.getColumn(5).setMinWidth(120);
        columnas.getColumn(5).setPreferredWidth(490);
        tableHistoriaClinica.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_ALL_COLUMNS);
    }

    private String importeHistoria(String tipo, String valor) {
        if (tipo == null || !tipo.toUpperCase(java.util.Locale.ROOT).contains("PELUQUER")
                || valor == null || !valor.trim().matches("[0-9]+(?:\\.[0-9]{1,2})?")) {
            return valor;
        }
        try {
            java.text.NumberFormat formato =
                    java.text.NumberFormat.getNumberInstance(new java.util.Locale("es", "AR"));
            formato.setMinimumFractionDigits(2);
            formato.setMaximumFractionDigits(2);
            return "$ " + formato.format(new java.math.BigDecimal(valor.trim()));
        } catch (Exception ex) {
            return valor;
        }
    }

    private String textoRegistroMultilinea(String html, int anchoColumna) {
        return "<html><div style='width:" + Math.max(12, anchoColumna - 24)
                + "px'>" + html + "</div></html>";
    }

    private int alturaRegistro(int filaModelo) {
        int altura = tableHistoriaClinica.getRowHeight();
        javax.swing.JLabel medida = new javax.swing.JLabel();
        medida.setFont(tableHistoriaClinica.getFont());
        for (int vista = 1; vista < tableHistoriaClinica.getColumnCount(); vista++) {
            int columna = tableHistoriaClinica.convertColumnIndexToModel(vista);
            Object valor = tableHistoriaClinica.getModel().getValueAt(filaModelo, columna);
            String html = escaparHtml(valor == null ? "" : valor.toString()).replace("\n", "<br>");
            int ancho = tableHistoriaClinica.getColumnModel().getColumn(vista).getWidth();
            medida.setText(textoRegistroMultilinea(html, ancho));
            altura = Math.max(altura, medida.getPreferredSize().height + 16);
        }
        return altura;
    }

    private String escaparHtml(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void actualizarCantidadRegistros(int cantidad) {

        lblCantidad.setText(String.valueOf(cantidad));

    }

    private void mostrarHistorial(boolean visible) {
        jPanel2.setVisible(visible);
        jPanel3.setVisible(visible);
        revalidate();
        repaint();
    }

    private void abrirSelectorPaciente() {
        JDialog dialogo = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Buscar mascota", Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel contenido = new JPanel(new BorderLayout(0, 10));
        contenido.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 14, 12, 14));
        dialogo.setContentPane(contenido);

        JTextField filtro = new JTextField(buscarPaciente.getText());
        if (mascotaSeleccionada != null && filtro.getText().equals(nombrePaciente(mascotaSeleccionada))) {
            filtro.setText("");
        }
        filtro.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT,
                "Nombre de la mascota, dueño o DNI");
        contenido.add(filtro, BorderLayout.NORTH);

        DefaultTableModel modelo = new DefaultTableModel(
                new String[]{"Mascota", "Especie", "Dueño", "DNI del dueño", "Estado"}, 0) {
            @Override
            public boolean isCellEditable(int fila, int columna) {
                return false;
            }
        };
        JTable tabla = new JTable(modelo);
        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowHeight(32);
        tabla.setFillsViewportHeight(true);
        tabla.getTableHeader().setReorderingAllowed(false);
        tabla.setDefaultRenderer(Object.class, new veterinaria.vista.table.TableGradientCell());
        EstiloHibrido.tablaClientes(tabla, -1);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(180);
        tabla.setPreferredScrollableViewportSize(new java.awt.Dimension(720, 330));
        JScrollPane vistaResultados = new JScrollPane(tabla,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        vistaResultados.setWheelScrollingEnabled(false);
        contenido.add(EstiloHibrido.tablaRedondeada(vistaResultados), BorderLayout.CENTER);
        PaginacionTablas paginas = new PaginacionTablas(tabla, filtro, 10,
                new int[]{0, 2, 3}, new int[]{0, 2, 3});
        paginas.activarBusquedaPorPrefijo();
        paginas.preservarRenderizadoresPersonalizados();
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
            dialogo.dispose();
            paginacionHistoria.limpiarBusqueda();
            mascotaSeleccionada = elegida;
            buscarPaciente.setText(nombrePaciente(elegida));
            mostrarDetalleMascota();
            mostrarHistorial(true);
            cargarHistoria();
        });
        tabla.getSelectionModel().addListSelectionListener(e ->
                seleccionar.setEnabled(tabla.getSelectedRow() >= 0));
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
                return mascotaControlador.buscarTodasLasMascotas();
            }

            @Override
            protected void done() {
                if (!dialogo.isDisplayable()) return;
                try {
                    List<Mascota> mascotas = get();
                    if (mascotas != null) resultados.addAll(mascotas);
                    for (Mascota mascota : resultados) {
                        Cliente cliente = mascota.getCliente();
                        var persona = cliente == null ? null : cliente.getPersona();
                        String duenio = persona == null ? "" :
                                (nullToEmpty(persona.getNombre()) + " " + nullToEmpty(persona.getApellido())).trim();
                        modelo.addRow(new Object[]{mascota.getNombre() + " (#" + mascota.getIdMascota() + ")",
                            mascota.getEspecie(), duenio, persona == null ? "" : persona.getDni(),
                            mascota.isActivo() ? "Activa" : "Inactiva"});
                    }
                    estado.setText(resultados.isEmpty() ? "No hay mascotas registradas." : "");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    estado.setText("Se interrumpió la búsqueda.");
                } catch (java.util.concurrent.ExecutionException ex) {
                    veterinaria.util.AppLog.warn(FormHistoriaClinica.class, "No se pudieron cargar las mascotas", ex);
                    estado.setText("No se pudieron cargar las mascotas.");
                }
            }
        }.execute();
        dialogo.pack();
        paginas.activarTamanoAdaptable();
        dialogo.setLocationRelativeTo(this);
        SwingUtilities.invokeLater(filtro::requestFocusInWindow);
        dialogo.setVisible(true);
    }

    private String nombrePaciente(Mascota mascota) {
        return mascota.getNombre() + (mascota.isActivo() ? "" : " · Inactiva");
    }

    private void mostrarDetalleMascota() {
        if (mascotaSeleccionada == null) {
            limpiarDetalleMascota();
            return;
        }

        Cliente c = mascotaSeleccionada.getCliente();
        String duenio = "";
        if (c != null && c.getPersona() != null) {
            String a = c.getPersona().getApellido() != null ? c.getPersona().getApellido() : "";
            String n = c.getPersona().getNombre() != null ? c.getPersona().getNombre() : "";
            duenio = (a + " " + n).trim();
        }

        txtDueño.setText(duenio);
        txtEspecie.setText(nullToEmpty(mascotaSeleccionada.getEspecie()));
        txtRaza.setText(nullToEmpty(mascotaSeleccionada.getRaza()));
        txtSexo.setText(nullToEmpty(mascotaSeleccionada.getSexo()));
        txtPeso.setText(nullToEmpty(mascotaSeleccionada.getPeso()));
        txtEdad.setText(calcularEdadTexto(mascotaSeleccionada.getFechaNacimiento()));
        resumenPaciente.setVisible(true);
    }

    private void limpiarDetalleMascota() {
        resumenPaciente.setVisible(false);
        mascotaSeleccionada = null;
        txtDueño.setText("");
        txtEspecie.setText("");
        txtRaza.setText("");
        txtSexo.setText("");
        txtEdad.setText("");
        txtPeso.setText("");
    }

    private String calcularEdadTexto(LocalDate fechaNacimiento) {
        if (fechaNacimiento == null) {
            return "";
        }
        try {
            Period p = Period.between(fechaNacimiento, LocalDate.now());
            if (p.getYears() > 0) {
                return p.getYears() + " años";
            }
            if (p.getMonths() > 0) {
                return p.getMonths() + " meses";
            }
            return p.getDays() + " días";
        } catch (Exception e) {
            return "";
        }
    }

    private void cargarHistoria() {

        if (cargaHistoria != null) {
            cargaHistoria.cancel(true);
            cargaHistoria = null;
        }
        estadoHistoria.setText("");
        limpiarTabla();

        if (mascotaSeleccionada == null || mascotaSeleccionada.getIdMascota() == null) {
            return;
        }

        Integer idMascota = mascotaSeleccionada.getIdMascota();
        estadoHistoria.setText("Cargando registros…");
        cargaHistoria = new javax.swing.SwingWorker<>() {
            private boolean tieneRegistros;

            @Override
            protected List<HistoriaEvento> doInBackground() {
                List<HistoriaEvento> registros = historiaEventoControlador.listarPorMascota(idMascota);
                if (registros == null) return null;
                tieneRegistros = !registros.isEmpty();
                return tieneRegistros
                        ? veterinaria.servicio.HistoriaClinicaPreferencias.filtrar(registros)
                        : registros;
            }

            @Override
            protected void done() {
                if (cargaHistoria != this) return;
                cargaHistoria = null;
                try {
                    List<HistoriaEvento> visibles = get();
                    if (visibles == null) {
                        estadoHistoria.setText("No se pudieron cargar los registros.");
                    } else if (visibles.isEmpty()) {
                        estadoHistoria.setText(tieneRegistros
                                ? "La configuración actual no muestra estos registros."
                                : "Este paciente no tiene registros clínicos.");
                    } else {
                        estadoHistoria.setText("");
                        mostrarEventos(visibles);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    estadoHistoria.setText("Se interrumpió la carga de los registros.");
                } catch (java.util.concurrent.ExecutionException ex) {
                    veterinaria.util.AppLog.warn(FormHistoriaClinica.class,
                            "No se pudieron cargar los registros clínicos", ex);
                    estadoHistoria.setText("No se pudieron cargar los registros.");
                }
                actualizarEstadoBotones();
            }
        };
        cargaHistoria.execute();
        actualizarEstadoBotones();
    }

    private void mostrarEventos(List<HistoriaEvento> eventos) {
        actualizarCantidadRegistros(eventos.size());

        DefaultTableModel model = (DefaultTableModel) tableHistoriaClinica.getModel();

        for (HistoriaEvento ev : eventos) {

            String fechaTxt = "";

            if (ev.getFecha() != null) {
                fechaTxt = dtf.format(ev.getFecha());
            }

            model.addRow(new Object[]{
                false,
                ev.getIdEvento(),
                fechaTxt,
                nullToEmpty(ev.getTipo()),
                nullToEmpty(ev.getProfesional()),
                nullToEmpty(ev.getResumen()),
                importeHistoria(ev.getTipo(), nullToEmpty(ev.getObservaciones()))
            });

        }

        ocultarColumnaId();
        actualizarEstadoBotones();

    }

    private void limpiarTabla() {

        DefaultTableModel model = (DefaultTableModel) tableHistoriaClinica.getModel();

        model.setRowCount(0);

        actualizarCantidadRegistros(0);
        actualizarEstadoBotones();

    }

    private void ocultarColumnaId() {

        // Ocultar el ID una sola vez: al recargar se quitaba por error la Fecha.
        javax.swing.table.TableColumn columnaId = null;
        for (java.util.Enumeration<javax.swing.table.TableColumn> cols =
                tableHistoriaClinica.getColumnModel().getColumns(); cols.hasMoreElements();) {
            javax.swing.table.TableColumn col = cols.nextElement();
            if (col.getModelIndex() == 1) {
                columnaId = col;
                break;
            }
        }
        if (columnaId != null) {
            tableHistoriaClinica.removeColumn(columnaId);
        }

    }

    private void abrirDetalleEventoSeleccionado() {

        int row = tableHistoriaClinica.getSelectedRow();

        if (row < 0) {
            JOptionPane.showMessageDialog(this,
                    "Seleccione un evento en la tabla.");
            return;
        }

        // Obtener la fila REAL del modelo
        int modelRow = tableHistoriaClinica.convertRowIndexToModel(row);

        // Obtener el ID desde el modelo (aunque la columna esté oculta)
        Object idObj = tableHistoriaClinica.getModel().getValueAt(modelRow, 1);

        if (idObj == null) {
            JOptionPane.showMessageDialog(this,
                    "No se pudo obtener el identificador del evento.");
            return;
        }

        Integer idEvento;

        try {
            idEvento = Integer.valueOf(idObj.toString());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Error al obtener el identificador del evento.");
            return;
        }

        HistoriaEvento ev = historiaEventoControlador.buscarPorId(idEvento);

        if (ev == null) {
            JOptionPane.showMessageDialog(this,
                    "No se encontró el evento.");
            return;
        }

        javax.swing.JPanel ficha = new javax.swing.JPanel();
        ficha.setLayout(new javax.swing.BoxLayout(ficha, javax.swing.BoxLayout.Y_AXIS));
        javax.swing.JPanel resumen = new javax.swing.JPanel(new java.awt.GridBagLayout());
        resumen.setOpaque(false);
        String[][] campos = {
            {"Fecha", ev.getFecha() == null ? "-" : dtf.format(ev.getFecha())},
            {"Tipo", textoDetalle(ev.getTipo())},
            {"Profesional", textoDetalle(ev.getProfesional())},
            {"Paciente", mascotaSeleccionada == null ? "-" : textoDetalle(mascotaSeleccionada.getNombre())}
        };
        for (int fila = 0; fila < campos.length; fila++) {
            FichaDialog.agregarCampo(resumen, fila, campos[fila][0], campos[fila][1]);
        }
        resumen.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        ficha.add(resumen);
        ficha.add(javax.swing.Box.createVerticalStrut(18));
        javax.swing.JLabel seccion = FichaDialog.tituloSeccion("INFORMACIÓN CLÍNICA");
        seccion.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        ficha.add(seccion);
        ficha.add(javax.swing.Box.createVerticalStrut(12));
        ficha.add(campoDetalle("Resumen", textoDetalle(ev.getResumen())));
        ficha.add(javax.swing.Box.createVerticalStrut(14));
        ficha.add(campoDetalle("Observaciones", textoDetalle(ev.getObservaciones())));
        String nombre = mascotaSeleccionada == null ? "Registro clínico" : textoDetalle(mascotaSeleccionada.getNombre());
        new FichaDialog(javax.swing.SwingUtilities.getWindowAncestor(this),
                "Ficha del registro clínico", nombre, null, null, ficha, 580).setVisible(true);

    }

    private String textoDetalle(String texto) {
        return texto == null || texto.isBlank() ? "No registrado" : texto.trim();
    }

    private javax.swing.JPanel campoDetalle(String etiqueta, String valor) {
        javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.BorderLayout(0, 5));
        panel.setOpaque(false);
        panel.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        javax.swing.JLabel label = new javax.swing.JLabel(etiqueta);
        label.setForeground(javax.swing.UIManager.getColor("Label.disabledForeground"));
        panel.add(label, java.awt.BorderLayout.NORTH);
        int renglones = valor.lines().mapToInt(linea -> Math.max(1, (linea.length() + 54) / 55)).sum();
        javax.swing.JTextArea texto = new javax.swing.JTextArea(valor, Math.max(1, renglones), 42);
        texto.setEditable(false);
        texto.setOpaque(false);
        texto.setFocusable(false);
        texto.setLineWrap(true);
        texto.setWrapStyleWord(true);
        texto.setFont(label.getFont().deriveFont(java.awt.Font.BOLD));
        panel.add(texto, java.awt.BorderLayout.CENTER);
        return panel;
    }

    private void actualizarEstadoBotones() {

        boolean hayMascota = mascotaSeleccionada != null;

        boolean hayRegistros = tableHistoriaClinica.getRowCount() > 0;

        boolean haySeleccion = tableHistoriaClinica.getSelectedRow() >= 0;

        btnVerHistoria.setEnabled(hayMascota);

        // La historia completa se imprime por paciente, sin seleccionar una fila.
        btnImprimirHistoria.setEnabled(hayMascota && cargaHistoria == null && tableHistoriaClinica.getModel().getRowCount() > 0);

        btnImprimirListaHistorias.setEnabled(hayRegistros);
        btnImprimirEvento.setEnabled(haySeleccion && puedeImprimirEvento());

        btnVerRegistros.setEnabled(haySeleccion);

        lblCantidad.setText(String.valueOf(tableHistoriaClinica.getModel().getRowCount()));

    }

    private String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        lbConsumos = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        jcbPaciente = new javax.swing.JComboBox<>();
        lbPaciente = new javax.swing.JLabel();
        lbDueño = new javax.swing.JLabel();
        txtDueño = new javax.swing.JTextField();
        lbEspecie = new javax.swing.JLabel();
        txtEspecie = new javax.swing.JTextField();
        txtRaza = new javax.swing.JTextField();
        lbRaza = new javax.swing.JLabel();
        lbRaza1 = new javax.swing.JLabel();
        txtSexo = new javax.swing.JTextField();
        txtEdad = new javax.swing.JTextField();
        lbEdad = new javax.swing.JLabel();
        lbPeso = new javax.swing.JLabel();
        txtPeso = new javax.swing.JTextField();
        btnImprimirHistoria = new javax.swing.JButton();
        btnVerHistoria = new javax.swing.JButton();
        jPanel2 = new javax.swing.JPanel();
        jSeparator2 = new javax.swing.JSeparator();
        lbListaServicios = new javax.swing.JLabel();
        jSeparator3 = new javax.swing.JSeparator();
        scroll1 = new javax.swing.JScrollPane();
        tableHistoriaClinica = new javax.swing.JTable();
        btnImprimirListaHistorias = new javax.swing.JButton();
        btnVerRegistros = new javax.swing.JButton();
        jPanel3 = new javax.swing.JPanel();
        lblCantidadReg = new javax.swing.JLabel();
        lblCantidad = new javax.swing.JLabel();

        lbConsumos.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbConsumos.setText("Historia Clínica de mascotas");

        jcbPaciente.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Seleccionar Mascota" }));

        lbPaciente.setText("Paciente: *");

        lbDueño.setText("Dueño:");

        txtDueño.setEditable(false);

        lbEspecie.setText("Especie:");

        txtEspecie.setEditable(false);

        txtRaza.setEditable(false);

        lbRaza.setText("Raza:");

        lbRaza1.setText("Sexo:");

        txtSexo.setEditable(false);

        txtEdad.setEditable(false);

        lbEdad.setText("Edad:");

        lbPeso.setText("Peso (KG):");

        txtPeso.setEditable(false);

        btnImprimirHistoria.setText("Imprimir Historia ");
        btnImprimirHistoria.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnImprimirHistoriaActionPerformed(evt);
            }
        });

        btnVerHistoria.setText("Consultar Historia");

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jSeparator1))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGap(23, 23, 23)
                                .addComponent(lbConsumos))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGap(28, 28, 28)
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(jPanel1Layout.createSequentialGroup()
                                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbPaciente)
                                            .addComponent(jcbPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, 178, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(txtDueño, javax.swing.GroupLayout.PREFERRED_SIZE, 168, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addGroup(jPanel1Layout.createSequentialGroup()
                                                .addComponent(lbDueño)
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                                .addComponent(btnVerHistoria)
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addComponent(btnImprimirHistoria))))
                                    .addGroup(jPanel1Layout.createSequentialGroup()
                                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                            .addComponent(lbEspecie)
                                            .addComponent(txtEspecie, javax.swing.GroupLayout.DEFAULT_SIZE, 178, Short.MAX_VALUE))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbRaza)
                                            .addComponent(txtRaza, javax.swing.GroupLayout.PREFERRED_SIZE, 168, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbRaza1)
                                            .addComponent(txtSexo, javax.swing.GroupLayout.PREFERRED_SIZE, 168, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbEdad)
                                            .addComponent(txtEdad, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(lbPeso)
                                            .addComponent(txtPeso, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))))))
                        .addGap(13, 13, 13)))
                .addContainerGap())
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(15, 15, 15)
                .addComponent(lbConsumos)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(btnImprimirHistoria)
                                    .addComponent(btnVerHistoria))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtDueño, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                    .addComponent(lbPaciente)
                                    .addComponent(lbDueño))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jcbPaciente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(lbEspecie)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtEspecie, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(lbRaza)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(txtRaza, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                        .addComponent(lbRaza1)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtSexo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                        .addComponent(lbEdad)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtEdad, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                        .addComponent(lbPeso)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(txtPeso, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(16, Short.MAX_VALUE))
        );

        lbListaServicios.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbListaServicios.setText("Registros de la Historia Clínica");

        scroll1.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableHistoriaClinica.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "ID", "Fecha", "Tipo", "Profesional", "Resumen", "Observaciones"
            }
        ) {
            boolean[] canEdit = new boolean [] {
                false, false, false, false, false, false
            };

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableHistoriaClinica.setMinimumSize(new java.awt.Dimension(848, 220));
        tableHistoriaClinica.setPreferredSize(new java.awt.Dimension(848, 220));
        tableHistoriaClinica.getTableHeader().setReorderingAllowed(false);
        scroll1.setViewportView(tableHistoriaClinica);

        btnImprimirListaHistorias.setText("Imprimir Lista");
        btnImprimirListaHistorias.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnImprimirListaHistoriasActionPerformed(evt);
            }
        });

        btnVerRegistros.setText("Abrir Registro");
        btnVerRegistros.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnVerRegistrosActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel2Layout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addComponent(lbListaServicios)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnVerRegistros)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btnImprimirListaHistorias)
                        .addGap(17, 17, 17))
                    .addComponent(jSeparator3)
                    .addComponent(jSeparator2, javax.swing.GroupLayout.Alignment.TRAILING))
                .addContainerGap())
            .addComponent(scroll1, javax.swing.GroupLayout.DEFAULT_SIZE, 1110, Short.MAX_VALUE)
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbListaServicios)
                    .addComponent(btnImprimirListaHistorias)
                    .addComponent(btnVerRegistros))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator3, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll1, javax.swing.GroupLayout.DEFAULT_SIZE, 338, Short.MAX_VALUE))
        );

        lblCantidadReg.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lblCantidadReg.setText("Cantidad de Registros:");

        lblCantidad.setText("Cantidad");

        javax.swing.GroupLayout jPanel3Layout = new javax.swing.GroupLayout(jPanel3);
        jPanel3.setLayout(jPanel3Layout);
        jPanel3Layout.setHorizontalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel3Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lblCantidadReg)
                .addGap(18, 18, 18)
                .addComponent(lblCantidad)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel3Layout.setVerticalGroup(
            jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel3Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel3Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lblCantidadReg)
                    .addComponent(lblCantidad))
                .addContainerGap())
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jPanel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnImprimirHistoriaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnImprimirHistoriaActionPerformed
        imprimirHistoriaClinicaDetallada();
    }//GEN-LAST:event_btnImprimirHistoriaActionPerformed

    private void btnImprimirListaHistoriasActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnImprimirListaHistoriasActionPerformed
        imprimirResumenHistoria();
    }//GEN-LAST:event_btnImprimirListaHistoriasActionPerformed

    private void btnVerRegistrosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnVerRegistrosActionPerformed
        abrirDetalleEventoSeleccionado();
    }//GEN-LAST:event_btnVerRegistrosActionPerformed

    private boolean puedeImprimirEvento() {
        var sesion = veterinaria.util.SesionUsuario.getInstancia();
        return sesion != null && sesion.getUsuario() != null && sesion.puede("FormHistoriaClinica.IMPRIMIR");
    }

    private void imprimirEventoClinico() {
        int fila = tableHistoriaClinica.getSelectedRow();
        if (!puedeImprimirEvento() || mascotaSeleccionada == null || fila < 0) return;
        try {
            int filaModelo = tableHistoriaClinica.convertRowIndexToModel(fila);
            Object id = tableHistoriaClinica.getModel().getValueAt(filaModelo, 1);
            HistoriaEvento evento = historiaEventoControlador.buscarPorId(Integer.valueOf(id.toString()));
            ReporteRequest req = new ReporteRequest().put("evento", evento).put("mascota", mascotaSeleccionada);
            ReporteEjecutor.configurarPdfYEjecutar(this, "Imprimir evento clínico", ReporteTipo.HISTORIA_EVENTO, req);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error al imprimir", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void imprimirResumenHistoria() {
        try {
            if (mascotaSeleccionada == null) {
                JOptionPane.showMessageDialog(this, "Seleccione una mascota.", "Imprimir", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            var origen = tableHistoriaClinica.getModel();
            DefaultTableModel copia = new DefaultTableModel();
            for (int columna = 0; columna < origen.getColumnCount(); columna++) {
                copia.addColumn(origen.getColumnName(columna));
            }
            String texto = buscarRegistros.getText().trim().toLowerCase(java.util.Locale.ROOT);
            for (int fila = 0; fila < origen.getRowCount(); fila++) {
                if (!coincideInforme(origen, fila, texto)) continue;
                Object[] valores = new Object[origen.getColumnCount()];
                for (int columna = 0; columna < valores.length; columna++) {
                    valores[columna] = origen.getValueAt(fila, columna);
                }
                copia.addRow(valores);
            }
            if (copia.getRowCount() == 0) {
                JOptionPane.showMessageDialog(this, "No hay eventos para imprimir.", "Imprimir", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            ReporteRequest req = new ReporteRequest()
                    .put("tabla", new JTable(copia))
                    .put("mascota", mascotaSeleccionada);
            ReporteEjecutor.configurarPdfYEjecutar(this,
                    "Imprimir listado de historia clínica",
                    ReporteTipo.HISTORIA_CLINICA_LISTADO, req);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error al imprimir", JOptionPane.ERROR_MESSAGE);
        }
    }

    private boolean coincideInforme(javax.swing.table.TableModel modelo, int fila, String texto) {
        if (texto.isEmpty()) return true;
        for (int columna : COLUMNAS_BUSQUEDA) {
            if (veterinaria.util.ManejoTablas.coincideBusqueda(modelo.getValueAt(fila, columna), texto, true)) {
                return true;
            }
        }
        return false;
    }

    private void imprimirHistoriaClinicaDetallada() {
        try {
            if (mascotaSeleccionada == null || mascotaSeleccionada.getIdMascota() == null) {
                JOptionPane.showMessageDialog(this, "Seleccione una mascota.", "Imprimir", JOptionPane.INFORMATION_MESSAGE);
                return;
            }

            List<HistoriaEvento> eventos = veterinaria.servicio.HistoriaClinicaPreferencias.filtrar(
                    historiaEventoControlador.listarPorMascota(mascotaSeleccionada.getIdMascota()));
            if (eventos == null || eventos.isEmpty()) {
                JOptionPane.showMessageDialog(this, "La mascota no tiene eventos para imprimir.", "Imprimir", JOptionPane.INFORMATION_MESSAGE);
                return;
            }

            ReporteRequest req = new ReporteRequest()
                    .put("mascota", mascotaSeleccionada)
                    .put("eventos", eventos);

            ReporteEjecutor.configurarPdfYEjecutar(this,
                "Configurar informe de historia clínica", ReporteTipo.HISTORIA_CLINICA, req);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error al imprimir", JOptionPane.ERROR_MESSAGE);
        }
    }


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnImprimirHistoria;
    private javax.swing.JButton btnImprimirListaHistorias;
    private javax.swing.JButton btnVerHistoria;
    private javax.swing.JButton btnVerRegistros;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator3;
    private javax.swing.JComboBox<String> jcbPaciente;
    private javax.swing.JLabel lbConsumos;
    private javax.swing.JLabel lbDueño;
    private javax.swing.JLabel lbEdad;
    private javax.swing.JLabel lbEspecie;
    private javax.swing.JLabel lbListaServicios;
    private javax.swing.JLabel lbPaciente;
    private javax.swing.JLabel lbPeso;
    private javax.swing.JLabel lbRaza;
    private javax.swing.JLabel lbRaza1;
    private javax.swing.JLabel lblCantidad;
    private javax.swing.JLabel lblCantidadReg;
    private javax.swing.JScrollPane scroll1;
    private javax.swing.JTable tableHistoriaClinica;
    private javax.swing.JTextField txtDueño;
    private javax.swing.JTextField txtEdad;
    private javax.swing.JTextField txtEspecie;
    private javax.swing.JTextField txtPeso;
    private javax.swing.JTextField txtRaza;
    private javax.swing.JTextField txtSexo;
    // End of variables declaration//GEN-END:variables
}
