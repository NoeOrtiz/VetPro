package veterinaria.vista;

import java.awt.Color;
import java.awt.BorderLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import net.miginfocom.swing.MigLayout;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import veterinaria.controlador.ClienteControlador;
import veterinaria.controlador.CuentaCorrienteControlador;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.CuentaCorriente;
import veterinaria.entidad.CuentaCorrienteMovimiento;
import veterinaria.persistencia.CuentaCorrienteMovimientoDAO;
import veterinaria.util.ManejoTablas;
import veterinaria.util.SesionUsuario;
import veterinaria.vista.application.Application;
import veterinaria.util.PermisoUI;
import java.awt.Component;
import java.awt.Font;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import java.util.Date;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;

import veterinaria.servicio.MoraCuentaCorrienteService;

public class FormCuentaCorrienteMovimientos extends javax.swing.JPanel {

    private final CuentaCorrienteControlador operarCuentaCorriente = new CuentaCorrienteControlador();
    private final ClienteControlador operarClientes = new ClienteControlador();
    private final CuentaCorrienteMovimientoDAO operarCCMovimientos = new CuentaCorrienteMovimientoDAO();
    private final ManejoTablas operarTabla = new ManejoTablas();
    private SesionUsuario sesion = Application.getSesionUsuario();

    // --- Reportes (PDF por código) ---
    // 🚀 REEMPLAZÁ TU LÍNEA POR ESTA:

    // --- Control de alertas de límite (evita spam) ---
    private final JButton btnVerUltimoPago = new JButton("Ver último pago");
    private final JButton btnVerMovimiento = new JButton("Ver movimiento");
    private int versionCargaMovimientos;
    private Integer ultimaCuentaAlertada = null;
    private boolean ultimoEstadoExcedeLimite = false;

    public FormCuentaCorrienteMovimientos() {
        initComponents();
        // Lectura directa de saldos y filtros, sin alterar el modelo contable.
        lbSaldoCC.setText("Saldo:");
        lbLimiteCC.setText("Límite de crédito:");
        jdcDesde.setPreferredSize(new java.awt.Dimension(145, 28));
        jdcHasta.setPreferredSize(new java.awt.Dimension(145, 28));
        tableMovimientosCC.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_ALL_COLUMNS);
        tableMovimientosCC.setFillsViewportHeight(true);
        configurarRendererMonto();
        configurarRendererSaldoCuentas();
        veterinaria.util.ui.EstiloHibrido.tablaClientes(tableCCClientes, 6);
        veterinaria.util.ui.EstiloHibrido.tablaClientes(tableMovimientosCC, -1);
        PermisoUI.aplicar(this);
        configurarCampoSaldo();
        configurarCampoLimite();
        ocultarColumnaSaldoResultante();
        configurarPresentacion();
        jpMovimientos.setVisible(true);
        jpCuentaCorriente.setVisible(true);
        btnFiltrar.setEnabled(false);
        // Evitar congelamientos: carga inicial y recalculado masivo fuera del EDT.
        cargarInicialAsync();
        inicializarEventos();
    }

    private void configurarPresentacion() {
        removeAll();
        setLayout(new BorderLayout(0, 8));
        setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 14, 8, 14));

        jpBuscar.removeAll();
        jpBuscar.setOpaque(false);
        jpBuscar.setLayout(new MigLayout("insets 0, fillx, wrap 4", "[][fill][][grow]"));
        lbMovimientoCC.setText("Movimientos de cuenta corriente");
        EstiloHibrido.tituloPrincipal(lbMovimientoCC);
        jpBuscar.add(lbMovimientoCC, "span, gapbottom 4");
        lbUsuarioBusqueda.setText("Buscar cuenta:");
        lbUsuarioBusqueda.setLabelFor(txtBusqueda);
        txtBusqueda.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT,
                "Número de cuenta o datos del titular");
        JButton limpiar = new JButton("Limpiar");
        EstiloHibrido.botonesSutiles(limpiar);
        EstiloHibrido.iconosBoton("limpiar_usuario.svg", limpiar);
        jpBuscar.add(lbUsuarioBusqueda);
        jpBuscar.add(txtBusqueda, "w 160:415:415, h 34!");
        jpBuscar.add(limpiar, "h 34!");

        btnImprimirCC.setText("Imprimir cuentas");
        btnImprimirMovimientos.setText("Imprimir movimientos");
        EstiloHibrido.botonesSecundarios(btnImprimirCC, btnImprimirMovimientos);
        EstiloHibrido.botonesPrimarios(btnFiltrar);
        EstiloHibrido.iconosBoton("imprimir_recibo.svg", btnImprimirCC, btnImprimirMovimientos);
        EstiloHibrido.iconosBoton("buscar_primario.svg", btnFiltrar);

        int[] anchos = {96, 105, 320, 125, 125, 125, 90};
        for (int i = 0; i < anchos.length; i++) {
            var columna = tableCCClientes.getColumnModel().getColumn(i);
            columna.setPreferredWidth(anchos[i]);
        }
        var seleccionar = tableCCClientes.getColumnModel().getColumn(0);
        seleccionar.setMinWidth(88);
        seleccionar.setMaxWidth(108);
        tableCCClientes.getColumnModel().getColumn(1).setHeaderValue("N.º de cuenta");
        tableCCClientes.getColumnModel().getColumn(4).setHeaderValue("Último consumo");
        tableCCClientes.getColumnModel().getColumn(5).setHeaderValue("Último pago");
        var alturaCliente = EstiloHibrido.envolverColumna(tableCCClientes, 2, txtBusqueda);
        EstiloHibrido.envolverColumna(tableCCClientes, 1, txtBusqueda);
        jLabel2.setText("Cuentas corrientes");
        jpCuentaCorriente.removeAll();
        jpCuentaCorriente.setOpaque(false);
        jpCuentaCorriente.setLayout(new BorderLayout(0, 4));
        jpCuentaCorriente.add(encabezadoTabla(jLabel2, btnVerUltimoPago, btnImprimirCC), BorderLayout.NORTH);
        tableCCClientes.setPreferredScrollableViewportSize(new java.awt.Dimension(
                760, 3 * tableCCClientes.getRowHeight() + 4));
        PaginacionTablas cuentas = new PaginacionTablas(tableCCClientes, txtBusqueda, 3, 1, 2);
        cuentas.activarBusquedaPorPrefijo();
        limpiar.addActionListener(e -> cuentas.limpiarBusqueda());
        instalarTablaPaginada(jpCuentaCorriente, scroll, cuentas);
        SwingUtilities.invokeLater(() -> cuentas.activarFilasMultilinea(alturaCliente));

        jpBotonesInferior.removeAll();
        jpBotonesInferior.setLayout(new MigLayout("insets 7 10, fillx, gapx 10", "[][][110:175:190,fill][][110:175:190,fill][grow]"));
        jpBotonesInferior.putClientProperty("FlatLaf.styleClass", "tarjeta");
        jpBotonesInferior.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        JLabel cuentaSeleccionada = new JLabel("Cuenta seleccionada");
        EstiloHibrido.titulos(cuentaSeleccionada);
        jpBotonesInferior.add(cuentaSeleccionada, "gapright 10");
        jpBotonesInferior.add(lbSaldoCC);
        jpBotonesInferior.add(txtSaldoCC, "h 34!");
        jpBotonesInferior.add(lbLimiteCC);
        jpBotonesInferior.add(txtLimiteCC, "h 34!");

        JPanel superior = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 6", "[grow,fill]"));
        superior.setOpaque(false);
        superior.add(jpBuscar);
        superior.add(jpCuentaCorriente);
        superior.add(jpBotonesInferior);
        add(superior, BorderLayout.NORTH);

        jpMovimientos.removeAll();
        jpMovimientos.setOpaque(false);
        jpMovimientos.setLayout(new BorderLayout(0, 4));
        JPanel controles = new JPanel(new BorderLayout(0, 4));
        controles.setOpaque(false);
        jLabel3.setText("Movimientos");
        controles.add(encabezadoTabla(jLabel3, btnVerMovimiento, btnImprimirMovimientos), BorderLayout.NORTH);
        JPanel filtros = new JPanel(new MigLayout("insets 0", "[][][][][][][]"));
        filtros.setOpaque(false);
        jdcDesde.setDateFormatString("dd/MM/yyyy");
        jdcHasta.setDateFormatString("dd/MM/yyyy");
        btnFiltrar.setText("Buscar");
        filtros.add(lbDesde);
        filtros.add(jdcDesde, "w 140!, h 34!");
        filtros.add(lbHasta);
        filtros.add(jdcHasta, "w 140!, h 34!");
        filtros.add(lbTipoMovimiento);
        filtros.add(jcbTipoMovimiento, "w 135!, h 34!");
        filtros.add(btnFiltrar, "h 34!");
        controles.add(filtros, BorderLayout.CENTER);
        jpMovimientos.add(controles, BorderLayout.NORTH);
        tableMovimientosCC.getColumnModel().getColumn(2).setPreferredWidth(275);
        var columnaTipo = tableMovimientosCC.getColumnModel().getColumn(4);
        var encabezado = tableMovimientosCC.getTableHeader();
        int anchoTituloTipo = encabezado.getDefaultRenderer().getTableCellRendererComponent(
                tableMovimientosCC, columnaTipo.getHeaderValue(), false, false, -1, 4)
                .getPreferredSize().width;
        columnaTipo.setMinWidth(anchoTituloTipo + 16);
        columnaTipo.setPreferredWidth(Math.max(160, columnaTipo.getMinWidth()));
        var columnaAtraso = tableMovimientosCC.getColumnModel().getColumn(7);
        columnaAtraso.setMinWidth(105);
        columnaAtraso.setPreferredWidth(132);
        columnaAtraso.setCellRenderer(new veterinaria.vista.table.TableGradientCell() {
            @Override
            public Component getTableCellRendererComponent(JTable tabla, Object valor,
                    boolean seleccionada, boolean foco, int fila, int columna) {
                super.getTableCellRendererComponent(tabla, valor, seleccionada, foco, fila, columna);
                setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
                setText(valor == null ? "—" : valor.toString());
                return this;
            }
        });
        var alturaDescripcion = EstiloHibrido.envolverColumna(tableMovimientosCC, 2);
        PaginacionTablas movimientos = new PaginacionTablas(tableMovimientosCC, new JTextField(), 12);
        instalarTablaPaginada(jpMovimientos, scroll1, movimientos);
        SwingUtilities.invokeLater(() -> movimientos.activarFilasMultilinea(alturaDescripcion));
        add(jpMovimientos, BorderLayout.CENTER);
    }

    private JPanel encabezadoTabla(JLabel titulo, JButton... acciones) {
        JPanel panel = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][][]"));
        panel.setOpaque(false);
        EstiloHibrido.titulos(titulo);
        panel.add(titulo);
        for (JButton accion : acciones) panel.add(accion, "h 34!");
        return panel;
    }

    private void instalarTablaPaginada(JPanel panel, JScrollPane vista, PaginacionTablas paginas) {
        JTable tabla = (JTable) vista.getViewport().getView();
        tabla.setFillsViewportHeight(true);
        tabla.setMinimumSize(new java.awt.Dimension(0, 0));
        vista.setMinimumSize(new java.awt.Dimension(0, 0));
        vista.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        vista.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        vista.setWheelScrollingEnabled(false);
        paginas.preservarRenderizadoresPersonalizados();
        panel.add(EstiloHibrido.tablaRedondeada(vista), BorderLayout.CENTER);
        panel.add(paginas.getControles(), BorderLayout.SOUTH);
    }

    private void setBusy(boolean busy) {
        try {
            setCursor(busy ? java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR)
                    : java.awt.Cursor.getDefaultCursor());
        } catch (Exception ignored) {
        }
    }

    /**
     * Carga inicial (recalcular saldos + cargar tabla de CC) fuera del hilo UI.
     */
    private void cargarInicialAsync() {
        setBusy(true);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                // OJO: este método puede ser pesado si hay muchas cuentas.
                // Al menos lo sacamos del EDT para que no congele la UI.
                operarCuentaCorriente.actualizarTodosLosSaldosCC();
                return null;
            }

            @Override
            protected void done() {
                try {
                    cargarTodasLasCuentasCorrientesEnTablaAsync();
                } finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    private void cargarTodasLasCuentasCorrientesEnTablaAsync() {
        setBusy(true);
        new SwingWorker<List<Object[]>, Void>() {
            @Override
            protected List<Object[]> doInBackground() {
                List<CuentaCorriente> cuentasDeClientes = operarCuentaCorriente.buscarTodasLasCuentasCorrientes();
                java.util.ArrayList<Object[]> filas = new java.util.ArrayList<>();
                MoraCuentaCorrienteService mora = new MoraCuentaCorrienteService();
                for (CuentaCorriente listada : cuentasDeClientes) {
                    CuentaCorriente cc = mora.revisarCuenta(listada.getIdCuentaCorriente(), java.time.LocalDate.now());
                    if (cc == null) continue;
                    Cliente cliente = operarClientes.buscarPorId(cc.getCliente().getIdCliente());
                    Object nombreCliente = (cliente != null && cliente.getPersona() != null)
                            ? (cliente.getPersona().getNombre() + " " + cliente.getPersona().getApellido())
                            : "";
                    CuentaCorrienteMovimiento ultimoDebito = operarCCMovimientos.obtenerUltimoDebito(cc.getIdCuentaCorriente());
                    CuentaCorrienteMovimiento ultimoCredito = operarCCMovimientos.obtenerUltimoPago(cc.getIdCuentaCorriente());
                    Object fechaUltimoDebito = (ultimoDebito != null) ? ultimoDebito.getFechaMovimiento() : null;
                    Object fechaUltimoCredito = (ultimoCredito != null) ? ultimoCredito.getFechaMovimiento() : null;

                    filas.add(new Object[]{
                        false,
                        cc.getIdCuentaCorriente(),
                        nombreCliente,
                        cc.getSaldoActual(),
                        fechaUltimoDebito,
                        fechaUltimoCredito,
                        estadoVisibleCuenta(cc.getEstado()),});
                }
                return filas;
            }

            @Override
            protected void done() {
                try {
                    List<Object[]> filas;
                    try {
                        filas = get();
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(FormCuentaCorrienteMovimientos.this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    DefaultTableModel modelo = (DefaultTableModel) tableCCClientes.getModel();
                    modelo.setRowCount(0);
                    for (Object[] f : filas) {
                        modelo.addRow(f);
                    }
                    operarTabla.asegurarSeleccionUnica(tableCCClientes);
                } finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    /**
     * Configura el campo de saldo total de la cuenta corriente. Se muestra en
     * verde si está a favor (>= 0) o rojo si está en deuda (< 0).
     */
    /** Usa el color del tema activo (FlatLaf claro/oscuro) para el saldo. */
    private Color colorSaldoTema() {
        Color color = javax.swing.UIManager.getColor("TextField.foreground");
        return color != null ? color : txtSaldoCC.getForeground();
    }

    private void configurarCampoSaldo() {
        txtSaldoCC.setEditable(false);
        txtSaldoCC.setHorizontalAlignment(javax.swing.JTextField.RIGHT);
        txtSaldoCC.setFont(txtSaldoCC.getFont().deriveFont(java.awt.Font.BOLD, 14f));
        txtSaldoCC.setText(formatearMoneda(BigDecimal.ZERO));
        txtSaldoCC.setForeground(colorSaldoTema());
    }

    /**
     * Configura el campo de límite de la cuenta corriente (solo lectura).
     */
    private void configurarCampoLimite() {
        txtLimiteCC.setEditable(false);
        txtLimiteCC.setHorizontalAlignment(javax.swing.JTextField.RIGHT);
        txtLimiteCC.setFont(txtSaldoCC.getFont());
        txtLimiteCC.setText(formatearMoneda(BigDecimal.ZERO));
        txtLimiteCC.setForeground(colorSaldoTema());
    }

    /**
     * Oculta la columna "Saldo Resultante" de la tabla de movimientos. Dejamos
     * de mostrar la evolución por fila para evitar inconsistencias; el saldo
     * total se muestra en txtSaldoCC (fuente de verdad: SUM créditos - SUM
     * débitos).
     */
    private void ocultarColumnaSaldoResultante() {
        // La columna "Saldo Resultante" es la última (índice 6) según el DefaultTableModel.
        try {
            int colIndex = 6;
            if (tableMovimientosCC.getColumnModel().getColumnCount() > colIndex) {
                var col = tableMovimientosCC.getColumnModel().getColumn(colIndex);
                col.setMinWidth(0);
                col.setMaxWidth(0);
                col.setPreferredWidth(0);
            }
        } catch (Exception ignored) {
            // Si por algún motivo cambia el modelo/índices, preferimos no romper la vista.
        }
    }

    /** Historial descendente: primero el movimiento más reciente. */
    private boolean ventaSinDatosDeMora(CuentaCorrienteMovimiento movimiento) {
        return movimiento.getTipoMovimiento() == CuentaCorrienteMovimiento.TipoMovimiento.DEBITO
                && java.util.Objects.toString(movimiento.getDescripcion(), "")
                        .toLowerCase(java.util.Locale.ROOT).startsWith("venta a cuenta corriente")
                && (movimiento.getFechaVencimiento() == null || movimiento.getCapitalFinanciado() == null);
    }

    private void ordenarMovimientosRecientesPrimero(List<CuentaCorrienteMovimiento> movimientos) {
        movimientos.sort(java.util.Comparator
                .comparing(CuentaCorrienteMovimiento::getFechaMovimiento,
                        java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder()))
                .thenComparing(CuentaCorrienteMovimiento::getIdMovimiento,
                        java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())));
    }

    /** Formato argentino para saldos de cuentas: signo, pesos y dos decimales. */
    /** Presentación uniforme del estado, sin modificar su valor en la base. */
    private String estadoVisibleCuenta(String estado) {
        if (estado == null) return "";
        if ("INACTIVO".equalsIgnoreCase(estado) || "INACTIVA".equalsIgnoreCase(estado)) {
            return "Inactiva";
        }
        if ("ACTIVO".equalsIgnoreCase(estado) || "ACTIVA".equalsIgnoreCase(estado)) {
            return "Activa";
        }
        return estado;
    }

    private void configurarRendererSaldoCuentas() {
        javax.swing.table.DefaultTableCellRenderer renderer =
                new veterinaria.vista.table.TableGradientCell() {
            @Override
            public java.awt.Component getTableCellRendererComponent(
                    javax.swing.JTable tabla, Object valor, boolean seleccionada,
                    boolean foco, int fila, int columna) {
                super.getTableCellRendererComponent(tabla, valor, seleccionada, foco, fila, columna);
                setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
                if (valor instanceof BigDecimal) {
                    BigDecimal saldo = (BigDecimal) valor;
                    setText((saldo.signum() > 0 ? "+" : saldo.signum() < 0 ? "−" : "")
                            + formatearMoneda(saldo.abs()));
                } else if (valor == null) {
                    setText("");
                }
                return this;
            }
        };
        tableCCClientes.getColumnModel().getColumn(3).setCellRenderer(renderer);
        tableCCClientes.getColumnModel().getColumn(3).setPreferredWidth(145);
    }

    private String formatearMoneda(BigDecimal valor) {
        return veterinaria.util.MoneyUtil.formatPesos(valor);
    }

    /**
     * Actualiza el campo txtSaldoCC y devuelve el saldo calculado. Fuente de
     * verdad: SUM(CREDITO) - SUM(DEBITO)
     */
    private BigDecimal actualizarSaldoCC(Integer idCuentaCorriente) {
        BigDecimal saldo = operarCuentaCorriente.obtenerSaldoReal(idCuentaCorriente);
        if (saldo == null) {
            saldo = BigDecimal.ZERO;
        }
        txtSaldoCC.setText(formatearMoneda(saldo));
        if (saldo.signum() < 0) {
            txtSaldoCC.setForeground(colorSaldoTema()); // deuda -> rojo
        } else {
            txtSaldoCC.setForeground(colorSaldoTema()); // a favor -> verde
        }
        return saldo;
    }

    private BigDecimal obtenerLimiteCredito(Integer idCuentaCorriente) {
        CuentaCorriente cuenta = operarCuentaCorriente.buscarCuentaCorrientePorId(idCuentaCorriente);
        if (cuenta == null || cuenta.getLimiteCredito() == null) {
            return BigDecimal.ZERO;
        }
        return cuenta.getLimiteCredito();
    }

    private void actualizarLimiteCC(Integer idCuentaCorriente) {
        BigDecimal limite = obtenerLimiteCredito(idCuentaCorriente);
        txtLimiteCC.setText(formatearMoneda(limite));
    }

    /**
     * Muestra alerta si la deuda supera el límite. Regla: si saldo < 0 y abs(saldo)
     * > limiteCredito => excede.
     */
    private void verificarYAlertarLimite(Integer idCuentaCorriente, BigDecimal saldoActual) {
        BigDecimal limite = obtenerLimiteCredito(idCuentaCorriente);
        boolean excede = false;
        if (saldoActual != null && saldoActual.signum() < 0) {
            BigDecimal deuda = saldoActual.abs();
            excede = deuda.compareTo(limite) > 0;
        }

        // Mostrar solo si excede y (cambio de cuenta) o (antes no excedía)
        boolean mismaCuenta = (ultimaCuentaAlertada != null && ultimaCuentaAlertada.equals(idCuentaCorriente));
        if (excede && (!mismaCuenta || !ultimoEstadoExcedeLimite)) {
            JOptionPane.showMessageDialog(
                    this,
                    "⚠ La deuda de la cuenta corriente supera el límite de crédito.\n\n"
                    + "Saldo: " + formatearMoneda(saldoActual) + "\n"
                    + "Límite: " + formatearMoneda(limite),
                    "Límite excedido",
                    JOptionPane.WARNING_MESSAGE
            );
        }

        ultimaCuentaAlertada = idCuentaCorriente;
        ultimoEstadoExcedeLimite = excede;
    }

    /**
     * Renderer para pintar la columna "Monto" según el tipo de movimiento. -
     * Débito: rojo y con signo "-" - Crédito: verde, en negrita y con signo "+"
     * Además formatea el valor como moneda AR.
     */
    private class MontoCCRenderer extends veterinaria.vista.table.TableGradientCell {

        private final int columnaTipoMovimiento;

        public MontoCCRenderer(int columnaTipoMovimiento) {
            this.columnaTipoMovimiento = columnaTipoMovimiento;
            setHorizontalAlignment(RIGHT);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {

            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

            if (value instanceof BigDecimal monto) {
                boolean apertura = "Apertura".equals(table.getValueAt(row, columnaTipoMovimiento));
                setText(formatearMoneda(apertura ? monto : monto.abs()));
            }
            Object tipo = table.getValueAt(row, columnaTipoMovimiento);
            if (tipo != null && tipo.toString().toUpperCase(java.util.Locale.ROOT).contains("CREDIT")) {
                setFont(table.getFont().deriveFont(Font.BOLD));
            }
            return this;
        }
    }

    /**
     * Aplica renderer a la columna "Monto" para colorear/formatear según
     * Débito/Crédito.
     */
    private void configurarRendererMonto() {
        try {
            int colMonto = tableMovimientosCC.getColumnModel().getColumnIndex("Monto");
            int colTipo = tableMovimientosCC.getColumnModel().getColumnIndex("Tipo de Transacción");
            tableMovimientosCC.getColumnModel().getColumn(colMonto).setCellRenderer(new MontoCCRenderer(colTipo));
        } catch (Exception ignored) {
            // Si cambian los nombres/índices de columnas no rompemos la vista.
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jpBuscar = new javax.swing.JPanel();
        lbMovimientoCC = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        lbUsuarioBusqueda = new javax.swing.JLabel();
        lbBuscar = new javax.swing.JLabel();
        txtBusqueda = new javax.swing.JTextField();
        jpCuentaCorriente = new javax.swing.JPanel();
        jSeparator2 = new javax.swing.JSeparator();
        jLabel2 = new javax.swing.JLabel();
        jSeparator3 = new javax.swing.JSeparator();
        scroll = new javax.swing.JScrollPane();
        tableCCClientes = new javax.swing.JTable();
        btnImprimirCC = new javax.swing.JButton();
        jpMovimientos = new javax.swing.JPanel();
        jSeparator4 = new javax.swing.JSeparator();
        jLabel3 = new javax.swing.JLabel();
        jSeparator5 = new javax.swing.JSeparator();
        scroll1 = new javax.swing.JScrollPane();
        tableMovimientosCC = new javax.swing.JTable();
        lbDesde = new javax.swing.JLabel();
        jdcDesde = new com.toedter.calendar.JDateChooser();
        lbHasta = new javax.swing.JLabel();
        jdcHasta = new com.toedter.calendar.JDateChooser();
        btnFiltrar = new javax.swing.JButton();
        jcbTipoMovimiento = new javax.swing.JComboBox<>();
        lbTipoMovimiento = new javax.swing.JLabel();
        btnImprimirMovimientos = new javax.swing.JButton();
        jpBotonesInferior = new javax.swing.JPanel();
        lbSaldoCC = new javax.swing.JLabel();
        txtSaldoCC = new javax.swing.JTextField();
        lbLimiteCC = new javax.swing.JLabel();
        txtLimiteCC = new javax.swing.JTextField();

        lbMovimientoCC.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbMovimientoCC.setText("Movimiento de Cuenta Corriente");

        lbUsuarioBusqueda.setText("Buscar cuenta corriente");

        lbBuscar.setIcon(new javax.swing.ImageIcon(getClass().getResource("/veterinaria/icon/png/search.png"))); // NOI18N

        javax.swing.GroupLayout jpBuscarLayout = new javax.swing.GroupLayout(jpBuscar);
        jpBuscar.setLayout(jpBuscarLayout);
        jpBuscarLayout.setHorizontalGroup(
            jpBuscarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpBuscarLayout.createSequentialGroup()
                .addGroup(jpBuscarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpBuscarLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jSeparator1))
                    .addGroup(jpBuscarLayout.createSequentialGroup()
                        .addGroup(jpBuscarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jpBuscarLayout.createSequentialGroup()
                                .addGap(14, 14, 14)
                                .addComponent(lbMovimientoCC))
                            .addGroup(jpBuscarLayout.createSequentialGroup()
                                .addContainerGap()
                                .addGroup(jpBuscarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(lbUsuarioBusqueda)
                                    .addGroup(jpBuscarLayout.createSequentialGroup()
                                        .addComponent(lbBuscar)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, 239, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        jpBuscarLayout.setVerticalGroup(
            jpBuscarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpBuscarLayout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addComponent(lbMovimientoCC)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 3, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 16, Short.MAX_VALUE)
                .addComponent(lbUsuarioBusqueda)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpBuscarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(txtBusqueda, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbBuscar))
                .addContainerGap())
        );

        jLabel2.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel2.setText("Lista de Cuentas Corrientes");

        scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableCCClientes.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "Núm. de Cuenta", "Cliente", "Saldo", "Ultimo Consumo", "Ultimo Pago", "Estado"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                true, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableCCClientes.setMinimumSize(new java.awt.Dimension(848, 220));
        tableCCClientes.getTableHeader().setReorderingAllowed(false);
        scroll.setViewportView(tableCCClientes);

        btnImprimirCC.setText("Imprimir Cuentas");

        javax.swing.GroupLayout jpCuentaCorrienteLayout = new javax.swing.GroupLayout(jpCuentaCorriente);
        jpCuentaCorriente.setLayout(jpCuentaCorrienteLayout);
        jpCuentaCorrienteLayout.setHorizontalGroup(
            jpCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpCuentaCorrienteLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator2)
                    .addGroup(jpCuentaCorrienteLayout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addComponent(jLabel2)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(btnImprimirCC))
                    .addComponent(jSeparator3)
                    .addComponent(scroll, javax.swing.GroupLayout.Alignment.TRAILING))
                .addContainerGap())
        );
        jpCuentaCorrienteLayout.setVerticalGroup(
            jpCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpCuentaCorrienteLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jpCuentaCorrienteLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel2)
                    .addComponent(btnImprimirCC))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 163, Short.MAX_VALUE))
        );

        jLabel3.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        jLabel3.setText("Lista de Movimientos");

        scroll1.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 0));

        tableMovimientosCC.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {
                "Seleccionar", "Movimiento", "Descripción", "Fecha", "Tipo de Transacción", "Monto", "Saldo Resultante", "Días de atraso"
            }
        ) {
            Class[] types = new Class [] {
                java.lang.Boolean.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class, java.lang.Object.class
            };
            boolean[] canEdit = new boolean [] {
                true, false, false, false, false, false, false, false
            };

            public Class getColumnClass(int columnIndex) {
                return types [columnIndex];
            }

            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return canEdit [columnIndex];
            }
        });
        tableMovimientosCC.setMinimumSize(new java.awt.Dimension(848, 220));
        tableMovimientosCC.getTableHeader().setReorderingAllowed(false);
        scroll1.setViewportView(tableMovimientosCC);

        lbDesde.setText("Desde:");

        lbHasta.setText("Hasta:");

        btnFiltrar.setText("Filtrar");
        btnFiltrar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btnFiltrarActionPerformed(evt);
            }
        });

        jcbTipoMovimiento.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Todos", "Debito", "Credito" }));

        lbTipoMovimiento.setText("Tipo:");

        btnImprimirMovimientos.setText("Imprimir Movimientos");

        javax.swing.GroupLayout jpMovimientosLayout = new javax.swing.GroupLayout(jpMovimientos);
        jpMovimientos.setLayout(jpMovimientosLayout);
        jpMovimientosLayout.setHorizontalGroup(
            jpMovimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpMovimientosLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jpMovimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpMovimientosLayout.createSequentialGroup()
                        .addGroup(jpMovimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(jSeparator5, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator4)
                            .addGroup(javax.swing.GroupLayout.Alignment.LEADING, jpMovimientosLayout.createSequentialGroup()
                                .addGap(6, 6, 6)
                                .addGroup(jpMovimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(jpMovimientosLayout.createSequentialGroup()
                                        .addComponent(jLabel3)
                                        .addGap(0, 0, Short.MAX_VALUE))
                                    .addGroup(jpMovimientosLayout.createSequentialGroup()
                                        .addGap(6, 6, 6)
                                        .addComponent(lbDesde)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(jdcDesde, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(18, 18, 18)
                                        .addComponent(lbHasta)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                        .addComponent(jdcHasta, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(18, 18, 18)
                                        .addComponent(lbTipoMovimiento)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                        .addComponent(jcbTipoMovimiento, javax.swing.GroupLayout.PREFERRED_SIZE, 110, javax.swing.GroupLayout.PREFERRED_SIZE)
                                        .addGap(18, 18, 18)
                                        .addComponent(btnFiltrar)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(btnImprimirMovimientos)))))
                        .addContainerGap())
                    .addComponent(scroll1, javax.swing.GroupLayout.DEFAULT_SIZE, 832, Short.MAX_VALUE)))
        );
        jpMovimientosLayout.setVerticalGroup(
            jpMovimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpMovimientosLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator4, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(9, 9, 9)
                .addComponent(jLabel3)
                .addGap(4, 4, 4)
                .addGroup(jpMovimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jpMovimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                        .addComponent(jdcHasta, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(lbDesde, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jdcDesde, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(lbHasta, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(jpMovimientosLayout.createSequentialGroup()
                        .addGroup(jpMovimientosLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jcbTipoMovimiento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(lbTipoMovimiento, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(btnFiltrar)
                            .addComponent(btnImprimirMovimientos))
                        .addGap(5, 5, 5)))
                .addComponent(jSeparator5, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll1, javax.swing.GroupLayout.DEFAULT_SIZE, 154, Short.MAX_VALUE)
                .addContainerGap())
        );

        lbSaldoCC.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbSaldoCC.setText("SALDO:");

        lbLimiteCC.setFont(new java.awt.Font("Segoe UI", 1, 14)); // NOI18N
        lbLimiteCC.setText("LIMITE:");

        javax.swing.GroupLayout jpBotonesInferiorLayout = new javax.swing.GroupLayout(jpBotonesInferior);
        jpBotonesInferior.setLayout(jpBotonesInferiorLayout);
        jpBotonesInferiorLayout.setHorizontalGroup(
            jpBotonesInferiorLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jpBotonesInferiorLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbSaldoCC)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(txtSaldoCC, javax.swing.GroupLayout.PREFERRED_SIZE, 137, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(lbLimiteCC)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(txtLimiteCC, javax.swing.GroupLayout.PREFERRED_SIZE, 137, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jpBotonesInferiorLayout.setVerticalGroup(
            jpBotonesInferiorLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jpBotonesInferiorLayout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jpBotonesInferiorLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(txtSaldoCC, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbSaldoCC)
                    .addComponent(lbLimiteCC)
                    .addComponent(txtLimiteCC, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jpBuscar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpCuentaCorriente, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpMovimientos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jpBotonesInferior, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jpBuscar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpCuentaCorriente, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpMovimientos, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jpBotonesInferior, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btnFiltrarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btnFiltrarActionPerformed
        // Evitar warnings al intentar seleccionar: validamos solo al ejecutar la acción.
        if (tableCCClientes.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(this,
                    "¡Debe seleccionar una Cuenta Corriente!",
                    "Advertencia",
                    JOptionPane.WARNING_MESSAGE);
            btnFiltrar.setEnabled(false);
            return;
        }
        cargarMovimientosDeClienteAsync();
    }//GEN-LAST:event_btnFiltrarActionPerformed

    private void btnRecalcularSaldoActionPerformed(java.awt.event.ActionEvent evt) {
        recalcularSaldoCuentaSeleccionadaAsync();
    }

    private void inicializarEventos() {
        instalarSeleccionTabla(tableCCClientes);
        instalarSeleccionTabla(tableMovimientosCC);
        EstiloHibrido.botonesSecundarios(btnVerUltimoPago, btnVerMovimiento);
        EstiloHibrido.iconosBoton("ver_recibo.svg", btnVerUltimoPago, btnVerMovimiento);
        btnVerUltimoPago.setEnabled(false);
        btnVerMovimiento.setEnabled(false);
        btnVerUltimoPago.addActionListener(e -> abrirDetalleMovimiento(true));
        btnVerMovimiento.addActionListener(e -> abrirDetalleMovimiento(false));
        tableMovimientosCC.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) btnVerMovimiento.setEnabled(tableMovimientosCC.getSelectedRow() >= 0);
        });
        tableCCClientes.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int fila = tableCCClientes.getSelectedRow();
                btnFiltrar.setEnabled(fila >= 0);
                btnVerUltimoPago.setEnabled(fila >= 0 && tableCCClientes.getValueAt(fila, 5) != null);
                cargarMovimientosDeClienteAsync();
            }
        });

        btnImprimirMovimientos.addActionListener(evt -> {
            imprimirMovimientosCuentaCorrienteSeleccionada();
        });

        btnImprimirCC.addActionListener(evt -> {
            imprimirListadoCuentasCorrientes();
        });
    }

    private void abrirDetalleMovimiento(boolean ultimoPago) {
        int filaCuenta = tableCCClientes.getSelectedRow();
        int filaMovimiento = tableMovimientosCC.getSelectedRow();
        if (filaCuenta < 0 || (!ultimoPago && filaMovimiento < 0)) return;
        Integer cuenta = (Integer) tableCCClientes.getValueAt(filaCuenta, 1);
        String cliente = String.valueOf(tableCCClientes.getValueAt(filaCuenta, 2));
        Object id = ultimoPago ? null : tableMovimientosCC.getValueAt(filaMovimiento, 1);
        if (!ultimoPago && !(id instanceof Integer)) {
            var fecha = tableMovimientosCC.getValueAt(filaMovimiento, 3);
            mostrarDetalle("Ver movimiento", cliente, new MoraCuentaCorrienteService.DetalleMovimiento(
                    null, fecha instanceof java.time.LocalDate dia ? dia : null, "Apertura",
                    String.valueOf(tableMovimientosCC.getValueAt(filaMovimiento, 2)),
                    (BigDecimal) tableMovimientosCC.getValueAt(filaMovimiento, 5), null, null, 0, "", false));
            return;
        }

        new SwingWorker<MoraCuentaCorrienteService.DetalleMovimiento, Void>() {
            @Override protected MoraCuentaCorrienteService.DetalleMovimiento doInBackground() {
                Integer movimientoId = (Integer) id;
                if (ultimoPago) {
                    var pago = operarCCMovimientos.obtenerUltimoPago(cuenta);
                    if (pago == null) return null;
                    movimientoId = pago.getIdMovimiento();
                }
                return new MoraCuentaCorrienteService().consultarMovimiento(
                        movimientoId, cuenta, java.time.LocalDate.now());
            }

            @Override protected void done() {
                int actual = tableCCClientes.getSelectedRow();
                if (!isShowing() || actual < 0 || !cuenta.equals(tableCCClientes.getValueAt(actual, 1))) return;
                if (!ultimoPago) {
                    int movimientoActual = tableMovimientosCC.getSelectedRow();
                    if (movimientoActual < 0 || !java.util.Objects.equals(
                            id, tableMovimientosCC.getValueAt(movimientoActual, 1))) return;
                }
                try {
                    var detalle = get();
                    if (detalle == null) {
                        JOptionPane.showMessageDialog(FormCuentaCorrienteMovimientos.this,
                                "El movimiento no está disponible.");
                    } else {
                        mostrarDetalle(ultimoPago ? "Ver último pago" : "Ver movimiento", cliente, detalle);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException ex) {
                    JOptionPane.showMessageDialog(FormCuentaCorrienteMovimientos.this,
                            "No se pudo consultar el movimiento.", "Cuenta corriente", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void mostrarDetalle(String titulo, String cliente, MoraCuentaCorrienteService.DetalleMovimiento detalle) {
        JPanel campos = new JPanel(new java.awt.GridBagLayout());
        var formato = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        agregarCampoDetalle(campos, 0, "Movimiento", detalle.id() == null ? "Apertura" : "N.º " + detalle.id());
        agregarCampoDetalle(campos, 1, "Fecha", detalle.fecha() == null ? null : detalle.fecha().format(formato));
        agregarCampoDetalle(campos, 2, "Tipo", detalle.tipo());
        agregarCampoDetalle(campos, 3, "Importe", formatearMoneda(detalle.monto()));
        agregarCampoDetalle(campos, 4, "Descripción", detalle.descripcion());
        if (detalle.vencimiento() != null) {
            agregarCampoDetalle(campos, 5, "Vencimiento", detalle.vencimiento().format(formato));
        }
        if (detalle.capitalPendiente() != null) {
            agregarCampoDetalle(campos, 6, "Capital pendiente", formatearMoneda(detalle.capitalPendiente()));
            agregarCampoDetalle(campos, 7, "Días de atraso", Long.toString(detalle.diasAtraso()));
        }
        JButton[] acciones = {};
        if (detalle.comprobante()) {
            agregarCampoDetalle(campos, 8, "Medio de pago",
                    detalle.medioPago().isBlank() ? "No registrado" : detalle.medioPago());
            JButton comprobante = new JButton("Ver comprobante");
            EstiloHibrido.botonesSecundarios(comprobante);
            comprobante.addActionListener(e -> {
                try {
                    var servicio = new veterinaria.servicio.ComprobantePdfService();
                    servicio.abrirArchivo(servicio.generarComprobanteCobroCuentaCorrientePdf(detalle.id()));
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(comprobante, "No se pudo abrir el comprobante.",
                            "Cuenta corriente", JOptionPane.ERROR_MESSAGE);
                }
            });
            acciones = new JButton[]{comprobante};
        }
        new veterinaria.vista.application.form.FichaDialog(SwingUtilities.getWindowAncestor(this),
                titulo, cliente, null, null, campos, 520, acciones).setVisible(true);
    }

    private void agregarCampoDetalle(JPanel campos, int fila, String etiqueta, String valor) {
        veterinaria.vista.application.form.FichaDialog.agregarCampo(campos, fila, etiqueta, valor);
    }

    private void instalarSeleccionTabla(JTable tabla) {
        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        var modelo = tabla.getModel();
        modelo.addTableModelListener(evento -> {
            if (evento.getType() != javax.swing.event.TableModelEvent.UPDATE || evento.getColumn() != 0) return;
            int fila = evento.getFirstRow();
            if (fila < 0 || fila >= modelo.getRowCount()) return;
            if (Boolean.TRUE.equals(modelo.getValueAt(fila, 0))) {
                for (int otra = 0; otra < modelo.getRowCount(); otra++) {
                    if (otra != fila && Boolean.TRUE.equals(modelo.getValueAt(otra, 0))) {
                        modelo.setValueAt(false, otra, 0);
                    }
                }
                int vista = tabla.convertRowIndexToView(fila);
                if (vista >= 0) tabla.setRowSelectionInterval(vista, vista);
            } else {
                int seleccion = tabla.getSelectedRow();
                if (seleccion >= 0 && tabla.convertRowIndexToModel(seleccion) == fila) {
                    tabla.clearSelection();
                }
            }
            tabla.repaint();
        });
        tabla.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent evento) {
                if (!SwingUtilities.isLeftMouseButton(evento)) return;
                int fila = tabla.rowAtPoint(evento.getPoint());
                int columna = tabla.columnAtPoint(evento.getPoint());
                if (fila >= 0 && columna >= 0 && tabla.convertColumnIndexToModel(columna) != 0) {
                    modelo.setValueAt(true, tabla.convertRowIndexToModel(fila), 0);
                }
            }
        });
    }

    private void imprimirListadoCuentasCorrientes() {
        try {
            if (tableCCClientes.getRowCount() == 0) {
                JOptionPane.showMessageDialog(this, "No hay cuentas corrientes para imprimir.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }

            ReporteRequest req = new ReporteRequest()
                    .put("tabla", tableCCClientes)
                    .put("usuario", (sesion != null && sesion.getUsuario() != null) ? sesion.getUsuario().getPersona().getNombre() + " " + sesion.getUsuario().getPersona().getApellido() : "")
                    .put("rol", (sesion != null && sesion.getUsuario() != null && sesion.getUsuario().getRol() != null) ? sesion.getUsuario().getRol().getNombreRol() : "");

            veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(this,
                    "Configurar informe de cuentas corrientes", ReporteTipo.CC_LISTA_CUENTAS, req);

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void imprimirMovimientosCuentaCorrienteSeleccionada() {
        try {
            int filaSeleccionada = tableCCClientes.getSelectedRow();
            if (filaSeleccionada == -1) {
                JOptionPane.showMessageDialog(this, "Seleccione una Cuenta Corriente para imprimir sus movimientos.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }

            Integer idCuentaCorriente = (Integer) tableCCClientes.getValueAt(filaSeleccionada, 1);
            String nombreCliente = String.valueOf(tableCCClientes.getValueAt(filaSeleccionada, 2));

            if (tableMovimientosCC.getRowCount() == 0) {
                JOptionPane.showMessageDialog(this, "La cuenta corriente seleccionada no tiene movimientos para imprimir.", "Advertencia", JOptionPane.WARNING_MESSAGE);
                return;
            }

            Date fechaDesde = jdcDesde.getDate();
            Date fechaHasta = jdcHasta.getDate();
            String tipo = (String) jcbTipoMovimiento.getSelectedItem();

            String filtros = "";
            if (fechaDesde != null) {
                filtros += "Desde: " + fechaDesde + "  ";
            }
            if (fechaHasta != null) {
                filtros += "Hasta: " + fechaHasta + "  ";
            }
            if (tipo != null && !tipo.trim().isEmpty()) {
                filtros += "Tipo: " + tipo;
            }

            ReporteRequest req = new ReporteRequest()
                    .put("idCuentaCorriente", idCuentaCorriente)
                    .put("cliente", nombreCliente)
                    .put("cuenta", "CC #" + idCuentaCorriente)
                    .put("filtros", filtros)
                    .put("tabla", tableMovimientosCC)
                    .put("saldo", (txtSaldoCC != null) ? txtSaldoCC.getText() : "")
                    .put("limite", (txtLimiteCC != null) ? txtLimiteCC.getText() : "")
                    .put("usuario", (sesion != null && sesion.getUsuario() != null) ? sesion.getUsuario().getPersona().getNombre() + " " + sesion.getUsuario().getPersona().getApellido() : "")
                    .put("rol", (sesion != null && sesion.getUsuario() != null && sesion.getUsuario().getRol() != null) ? sesion.getUsuario().getRol().getNombreRol() : "");

            veterinaria.reportes.pdf.ReporteEjecutor.configurarPdfYEjecutar(this,
                    "Configurar informe de movimientos de cuenta corriente", ReporteTipo.CC_MOVIMIENTOS, req);

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void recalcularSaldoCuentaSeleccionada() {
        int filaSeleccionada = tableCCClientes.getSelectedRow();
        if (filaSeleccionada == -1) {
            JOptionPane.showMessageDialog(this, "Seleccione una Cuenta Corriente para recalcular el saldo.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Integer idCuentaCorriente = (Integer) tableCCClientes.getValueAt(filaSeleccionada, 1);
        CuentaCorriente cuenta = operarCuentaCorriente.buscarCuentaCorrientePorId(idCuentaCorriente);
        if (cuenta == null) {
            JOptionPane.showMessageDialog(this, "No se encontró la cuenta corriente seleccionada.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (operarCuentaCorriente.actualizarSaldoActualCC(cuenta)) {
            JOptionPane.showMessageDialog(this, "Saldo recalculado y actualizado.", "OK", JOptionPane.INFORMATION_MESSAGE);
            cargarTodasLasCuentasCorrientesEnTablaAsync();
            cargarMovimientosDeClienteAsync();
        } else {
            JOptionPane.showMessageDialog(this, "No se pudo recalcular el saldo.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void recalcularSaldoCuentaSeleccionadaAsync() {
        int filaSeleccionada = tableCCClientes.getSelectedRow();
        if (filaSeleccionada == -1) {
            JOptionPane.showMessageDialog(this, "Seleccione una Cuenta Corriente para recalcular el saldo.", "Advertencia", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Integer idCuentaCorriente = (Integer) tableCCClientes.getValueAt(filaSeleccionada, 1);
        setBusy(true);
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                CuentaCorriente cuenta = operarCuentaCorriente.buscarCuentaCorrientePorId(idCuentaCorriente);
                if (cuenta == null) {
                    return false;
                }
                return operarCuentaCorriente.actualizarSaldoActualCC(cuenta);
            }

            @Override
            protected void done() {
                try {
                    boolean ok = false;
                    try {
                        ok = get();
                    } catch (Exception ignored) {
                        ok = false;
                    }
                    if (ok) {
                        JOptionPane.showMessageDialog(FormCuentaCorrienteMovimientos.this, "Saldo recalculado y actualizado.", "OK", JOptionPane.INFORMATION_MESSAGE);
                        cargarTodasLasCuentasCorrientesEnTablaAsync();
                        cargarMovimientosDeClienteAsync();
                    } else {
                        JOptionPane.showMessageDialog(FormCuentaCorrienteMovimientos.this, "No se pudo recalcular el saldo.", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                } finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    private void cargarTodasLasCuentasCorrientesEnTabla() {
        DefaultTableModel modelo = (DefaultTableModel) tableCCClientes.getModel();
        modelo.setRowCount(0);

        List<CuentaCorriente> cuentasDeClientes = operarCuentaCorriente.buscarTodasLasCuentasCorrientes();
        Cliente cliente = new Cliente();

        for (CuentaCorriente cuentaCorrienteBucle : cuentasDeClientes) {
            cliente = operarClientes.buscarPorId(cuentaCorrienteBucle.getCliente().getIdCliente());
            Object nombreCliente = cliente.getPersona().getNombre() + " " + cliente.getPersona().getApellido();
            CuentaCorrienteMovimiento ultimoDebito = operarCCMovimientos.obtenerUltimoDebito(cuentaCorrienteBucle.getIdCuentaCorriente());
            CuentaCorrienteMovimiento ultimoCredito = operarCCMovimientos.obtenerUltimoPago(cuentaCorrienteBucle.getIdCuentaCorriente());
            Object fechaUltimoDebito = (ultimoDebito != null) ? ultimoDebito.getFechaMovimiento() : null;
            Object fechaUltimoCredito = (ultimoCredito != null) ? ultimoCredito.getFechaMovimiento() : null;
            Object[] fila = new Object[]{
                false,
                cuentaCorrienteBucle.getIdCuentaCorriente(),
                nombreCliente,
                cuentaCorrienteBucle.getSaldoActual(),
                fechaUltimoDebito,
                fechaUltimoCredito,
                estadoVisibleCuenta(cuentaCorrienteBucle.getEstado()),};
            modelo.addRow(fila);
        }
        operarTabla.asegurarSeleccionUnica(tableCCClientes);
    }

    private void cargarMovimientosDeCliente() {
        int filaSeleccionada = tableCCClientes.getSelectedRow();
        if (filaSeleccionada != -1) {
            Integer idCuentaCorriente = (Integer) tableCCClientes.getValueAt(filaSeleccionada, 1);

            // Obtener las fechas de jdcDesde y jdcHasta
            java.util.Date fechaDesde = jdcDesde.getDate();
            java.util.Date fechaHasta = jdcHasta.getDate();

            // Convertir las fechas a java.sql.Date si es necesario
            java.sql.Date sqlFechaDesde = (fechaDesde != null) ? new java.sql.Date(fechaDesde.getTime()) : null;
            java.sql.Date sqlFechaHasta = (fechaHasta != null) ? new java.sql.Date(fechaHasta.getTime()) : null;

            // Obtener los movimientos del cliente en el rango de fechas
            String tipo = (String) jcbTipoMovimiento.getSelectedItem();
            List<CuentaCorrienteMovimiento> movimientos = operarCCMovimientos.obtenerMovimientosEnRango(idCuentaCorriente, sqlFechaDesde, sqlFechaHasta, tipo);
                ordenarMovimientosRecientesPrimero(movimientos);

            // Actualizar la tabla de movimientos
            DefaultTableModel modeloMovimientos = (DefaultTableModel) tableMovimientosCC.getModel();
            modeloMovimientos.setRowCount(0); // Limpiar las filas existentes

            for (CuentaCorrienteMovimiento movimiento : movimientos) {
                Object[] fila = new Object[]{
                    false,
                    movimiento.getIdMovimiento(),
                    java.util.Objects.toString(movimiento.getDescripcion(), ""),
                    movimiento.getFechaMovimiento(),
                    movimiento.getTipoMovimiento(),
                    movimiento.getMonto(),
                    "", null, // saldo por fila oculto; el saldo total se calcula con SUM(CREDITO) - SUM(DEBITO)
                };
                modeloMovimientos.addRow(fila);
            }

            // Actualizar saldo total + límite y alertar si excede
            BigDecimal saldoTotal = actualizarSaldoCC(idCuentaCorriente);
            actualizarLimiteCC(idCuentaCorriente);
            verificarYAlertarLimite(idCuentaCorriente, saldoTotal);
        } else {
            // Sin selección: dejamos el saldo en cero
            txtSaldoCC.setText(formatearMoneda(BigDecimal.ZERO));
            txtSaldoCC.setForeground(colorSaldoTema());
            txtLimiteCC.setText(formatearMoneda(BigDecimal.ZERO));
            txtLimiteCC.setForeground(colorSaldoTema());

            // Reset del estado de alerta
            ultimaCuentaAlertada = null;
            ultimoEstadoExcedeLimite = false;
        }
    }

    /**
     * Carga movimientos + saldo fuera del EDT para evitar congelamientos.
     */
    private void cargarMovimientosDeClienteAsync() {
        int version = ++versionCargaMovimientos;
        ((DefaultTableModel) tableMovimientosCC.getModel()).setRowCount(0);
        int filaSeleccionada = tableCCClientes.getSelectedRow();
        if (filaSeleccionada == -1) {
            // Sin selección: dejamos el saldo en cero
            txtSaldoCC.setText(formatearMoneda(BigDecimal.ZERO));
            txtSaldoCC.setForeground(colorSaldoTema());
            txtLimiteCC.setText(formatearMoneda(BigDecimal.ZERO));
            txtLimiteCC.setForeground(colorSaldoTema());
            setBusy(false);
            ultimaCuentaAlertada = null;
            ultimoEstadoExcedeLimite = false;
            return;
        }

        Integer idCuentaCorriente = (Integer) tableCCClientes.getValueAt(filaSeleccionada, 1);
        java.util.Date fechaDesde = jdcDesde.getDate();
        java.util.Date fechaHasta = jdcHasta.getDate();
        java.sql.Date sqlFechaDesde = (fechaDesde != null) ? new java.sql.Date(fechaDesde.getTime()) : null;
        java.sql.Date sqlFechaHasta = (fechaHasta != null) ? new java.sql.Date(fechaHasta.getTime()) : null;
        String tipo = (String) jcbTipoMovimiento.getSelectedItem();

        setBusy(true);
        new SwingWorker<Object[], Void>() {
            @Override
            protected Object[] doInBackground() {
                CuentaCorriente cuentaActual = new MoraCuentaCorrienteService()
                        .revisarCuenta(idCuentaCorriente, java.time.LocalDate.now());
                List<CuentaCorrienteMovimiento> movimientos = operarCCMovimientos.obtenerMovimientosEnRango(idCuentaCorriente, sqlFechaDesde, sqlFechaHasta, tipo);
                ordenarMovimientosRecientesPrimero(movimientos);
                BigDecimal saldoTotal = cuentaActual != null ? cuentaActual.getSaldoActual() : BigDecimal.ZERO;
                BigDecimal limite = obtenerLimiteCredito(idCuentaCorriente);
                java.time.LocalDate hoy = java.time.LocalDate.now();
                boolean hayVentasVencidas = movimientos.stream().anyMatch(movimiento ->
                        movimiento.getFechaVencimiento() != null && movimiento.getFechaVencimiento().isBefore(hoy));
                java.util.Map<Integer, Long> atrasos = hayVentasVencidas && cuentaActual != null
                        ? new MoraCuentaCorrienteService().consultarAtrasos(idCuentaCorriente, hoy) : java.util.Map.of();
                return new Object[]{movimientos, saldoTotal, limite,
                        filaSaldoInicial(cuentaActual, sqlFechaDesde, sqlFechaHasta, tipo), atrasos};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                if (version != versionCargaMovimientos) return;
                try {
                    Object[] res;
                    try {
                        res = get();
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(FormCuentaCorrienteMovimientos.this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    List<CuentaCorrienteMovimiento> movimientos = (List<CuentaCorrienteMovimiento>) res[0];
                    BigDecimal saldoTotal = (BigDecimal) res[1];
                    BigDecimal limite = (BigDecimal) res[2];
                    var atrasos = (java.util.Map<Integer, Long>) res[4];

                    DefaultTableModel modeloMovimientos = (DefaultTableModel) tableMovimientosCC.getModel();
                    modeloMovimientos.setRowCount(0);
                    for (CuentaCorrienteMovimiento movimiento : movimientos) {
                        Object atraso = atrasos.get(movimiento.getIdMovimiento());
                        if (atraso == null && ventaSinDatosDeMora(movimiento)) {
                            atraso = "Sin datos de mora";
                        }
                        Object[] fila = new Object[]{
                            false,
                            movimiento.getIdMovimiento(),
                            java.util.Objects.toString(movimiento.getDescripcion(), ""),
                            movimiento.getFechaMovimiento(),
                            movimiento.getTipoMovimiento(),
                            movimiento.getMonto(),
                            "", atraso};
                        modeloMovimientos.addRow(fila);
                    }

                    if (res[3] instanceof Object[] apertura) {
                        modeloMovimientos.addRow(apertura);
                    }

                    // Pintar saldo + límite
                    if (saldoTotal == null) {
                        saldoTotal = BigDecimal.ZERO;
                    }
                    txtSaldoCC.setText(saldoTotal.signum() < 0
                            ? formatearMoneda(saldoTotal)
                            : (saldoTotal.signum() > 0 ? formatearMoneda(saldoTotal)
                                    : formatearMoneda(BigDecimal.ZERO)));
                    txtSaldoCC.setForeground(saldoTotal.signum() < 0 ? colorSaldoTema() : colorSaldoTema());

                    if (limite == null) {
                        limite = BigDecimal.ZERO;
                    }
                    txtLimiteCC.setText(formatearMoneda(limite));
                    txtLimiteCC.setForeground(colorSaldoTema());

                    verificarYAlertarLimite(idCuentaCorriente, saldoTotal);
                    if (modeloMovimientos.getRowCount() == 0) {
                        boolean hayFiltros = sqlFechaDesde != null || sqlFechaHasta != null
                                || (tipo != null && !"Todos".equalsIgnoreCase(tipo));
                        String mensaje = hayFiltros
                                ? "No hay movimientos que coincidan con los filtros aplicados."
                                : "La cuenta corriente no registra movimientos para mostrar";
                        SwingUtilities.invokeLater(() -> {
                            if (version == versionCargaMovimientos && isShowing()) {
                                JOptionPane.showOptionDialog(FormCuentaCorrienteMovimientos.this,
                                        mensaje, "Movimientos de cuenta corriente",
                                        JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,
                                        null, new Object[]{"Cerrar"}, "Cerrar");
                            }
                        });
                    }
                } finally {
                    setBusy(false);
                }
            }
        }.execute();
    }

    private Object[] filaSaldoInicial(CuentaCorriente cuenta, java.sql.Date desde,
            java.sql.Date hasta, String tipo) {
        if (cuenta == null || cuenta.getSaldoInicial() == null || cuenta.getSaldoInicial().signum() == 0
                || !"Todos".equals(tipo)) {
            return null;
        }
        java.time.LocalDate fecha = cuenta.getFechaCreacion();
        if ((desde != null && (fecha == null || fecha.isBefore(desde.toLocalDate())))
                || (hasta != null && (fecha == null || fecha.isAfter(hasta.toLocalDate())))) {
            return null;
        }
        return new Object[]{false, "—", "Saldo inicial de la cuenta", fecha,
            "Apertura", cuenta.getSaldoInicial(), "", null};
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnFiltrar;
    private javax.swing.JButton btnImprimirCC;
    private javax.swing.JButton btnImprimirMovimientos;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JSeparator jSeparator3;
    private javax.swing.JSeparator jSeparator4;
    private javax.swing.JSeparator jSeparator5;
    private javax.swing.JComboBox<String> jcbTipoMovimiento;
    private com.toedter.calendar.JDateChooser jdcDesde;
    private com.toedter.calendar.JDateChooser jdcHasta;
    private javax.swing.JPanel jpBotonesInferior;
    private javax.swing.JPanel jpBuscar;
    private javax.swing.JPanel jpCuentaCorriente;
    private javax.swing.JPanel jpMovimientos;
    private javax.swing.JLabel lbBuscar;
    private javax.swing.JLabel lbDesde;
    private javax.swing.JLabel lbHasta;
    private javax.swing.JLabel lbLimiteCC;
    private javax.swing.JLabel lbMovimientoCC;
    private javax.swing.JLabel lbSaldoCC;
    private javax.swing.JLabel lbTipoMovimiento;
    private javax.swing.JLabel lbUsuarioBusqueda;
    private javax.swing.JScrollPane scroll;
    private javax.swing.JScrollPane scroll1;
    private javax.swing.JTable tableCCClientes;
    private javax.swing.JTable tableMovimientosCC;
    private javax.swing.JTextField txtBusqueda;
    private javax.swing.JTextField txtLimiteCC;
    private javax.swing.JTextField txtSaldoCC;
    // End of variables declaration//GEN-END:variables
}
