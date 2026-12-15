package veterinaria.vista;

import com.toedter.calendar.JDateChooser;
import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeSet;
import javax.persistence.EntityManager;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.CompraProveedorPago;
import veterinaria.entidad.CuentaCorrienteProveedor;
import veterinaria.entidad.Proveedor;
import veterinaria.persistencia.JPAUtil;
import veterinaria.util.PaginacionTablas;
import veterinaria.util.ui.EstiloHibrido;

final class PanelInformePagosProveedores extends JPanel {
    private static final String PAGO_DEUDA = "Pago de deuda a proveedor";
    private static final String CUENTA = PAGO_DEUDA + " - Cuenta N.º ";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final JDateChooser desde = new JDateChooser();
    private final JDateChooser hasta = new JDateChooser();
    private final veterinaria.vista.componentes.SelectorTitularInforme proveedor = veterinaria.vista.componentes.SelectorTitularInforme.proveedores();
    private final JTextField referencia = new JTextField();
    private final JComboBox<String> medio = new JComboBox<>(new String[]{"Todos"});
    private final JButton buscar = new JButton("Buscar");
    private final JButton detalle = new JButton("Ver detalle");
    private final JLabel estado = new JLabel("");
    private final JTextField total = new JTextField("$ 0,00", 12);
    private final DefaultTableModel modelo = new DefaultTableModel(
            new String[]{"Movimiento", "Fecha", "Proveedor", "Origen", "Importe", "Medio", "Referencia", "Estado"}, 0) {
        @Override public boolean isCellEditable(int fila, int columna) { return false; }
    };
    private final JTable tabla = new JTable(modelo);
    private final PaginacionTablas paginas;
    private List<Pago> filas = List.of();

    PanelInformePagosProveedores() {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 8, 12));
        JLabel titulo = new JLabel("Pagos a proveedores");
        EstiloHibrido.tituloPrincipal(titulo);
        EstiloHibrido.botonesPrimarios(buscar);
        EstiloHibrido.iconosBoton("buscar_primario.svg", buscar);
        EstiloHibrido.estilizarAccionOperacion(detalle, "ver_recibo.svg");
        detalle.setEnabled(false);
        EstiloHibrido.alturaAcciones(detalle, buscar);
        EstiloHibrido.dimensionBuscarInforme(buscar);

        JPanel cabecera = new JPanel(new MigLayout("insets 0, fillx, wrap", "[grow,fill]"));
        cabecera.add(titulo);
        JPanel filtros = new JPanel(new MigLayout("insets 8 12, fillx, wrap 3",
                "[grow,fill,sg filtro][grow,fill,sg filtro][grow,fill,sg filtro]"));
        LocalDate hoy = LocalDate.now();
        desde.setDate(inicioDia(hoy));
        hasta.setDate(inicioDia(hoy));
        veterinaria.util.ui.DateChooserThemeSupport.estiloInforme(desde);
        veterinaria.util.ui.DateChooserThemeSupport.estiloInforme(hasta);
        filtros.setBackground(tabla.getBackground());
        filtros.add(new JLabel("Desde:"));
        filtros.add(new JLabel("Hasta:"));
        filtros.add(new JLabel("Medio de pago:"));
        filtros.add(desde, "h 34!");
        filtros.add(hasta, "h 34!");
        filtros.add(medio, "h 34!");
        filtros.add(new JLabel("Proveedor:"));
        filtros.add(new JLabel("Referencia:"), "span 2");
        filtros.add(proveedor, "growx, wmin 0");
        filtros.add(referencia, "h 34!, span 2, growx");
        cabecera.add(filtros, "growx");
        JPanel acciones = new JPanel(new MigLayout("insets 0 0 0 8, fillx", "[0:pref,grow,fill][][]"));
        acciones.add(estado, "wmin 0");
        acciones.add(detalle);
        acciones.add(buscar, "wmin pref");
        cabecera.add(acciones, "growx");
        add(cabecera, BorderLayout.NORTH);

        EstiloHibrido.tablaClientes(tabla, -1);
        tabla.setFillsViewportHeight(true);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getSelectionModel().addListSelectionListener(e -> detalle.setEnabled(tabla.getSelectedRow() >= 0));
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        JScrollPane scrollTabla = new JScrollPane(tabla,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollTabla.setWheelScrollingEnabled(false);
        add(EstiloHibrido.tablaRedondeada(scrollTabla), BorderLayout.CENTER);
        paginas = new PaginacionTablas(tabla, new JTextField(), 15);
        paginas.preservarRenderizadoresPersonalizados();
        paginas.activarTamanoAdaptable();
        JPanel pie = new JPanel(new BorderLayout());
        pie.add(paginas.getControles(), BorderLayout.NORTH);
        JPanel totales = new JPanel(new MigLayout("insets 4 0 8 0", "[][]"));
        total.setEditable(false);
        total.setFocusable(false);
        totales.add(new JLabel("Total pagado:"));
        totales.add(total, "w 105:145");
        pie.add(totales, BorderLayout.SOUTH);
        add(pie, BorderLayout.SOUTH);
        buscar.addActionListener(e -> cargar());
        referencia.addActionListener(e -> cargar());
        detalle.addActionListener(e -> verDetalle());
    }

    private void cargar() {
        if (!buscar.isEnabled()) return;
        Date fechaDesde = desde.getDate();
        Date fechaHasta = hasta.getDate();
        if (fechaDesde == null || fechaHasta == null || dia(fechaDesde).isAfter(dia(fechaHasta))) {
            estado.setText("Ingresá un período válido.");
            return;
        }
        LocalDate primero = dia(fechaDesde);
        LocalDate ultimo = dia(fechaHasta);
        Integer proveedorId = proveedor.idSeleccionado();
        String ref = referencia.getText().strip().toLowerCase(Locale.ROOT);
        String medioElegido = (String) medio.getSelectedItem();
        buscar.setEnabled(false);
        estado.setText("Buscando pagos…");
        new SwingWorker<List<Pago>, Void>() {
            @Override protected List<Pago> doInBackground() {
                return consultar(inicioDia(primero), inicioDia(ultimo.plusDays(1)));
            }

            @Override protected void done() {
                try {
                    List<Pago> pagos = get();
                    TreeSet<String> medios = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                    pagos.stream().map(Pago::medio).filter(m -> !"—".equals(m)).forEach(medios::add);
                    if (medioElegido != null && !"Todos".equals(medioElegido)) medios.add(medioElegido);
                    medio.removeAllItems();
                    medio.addItem("Todos");
                    medios.forEach(medio::addItem);
                    medio.setSelectedItem(medioElegido == null ? "Todos" : medioElegido);
                    filas = pagos.stream()
                            .filter(p -> proveedorId == null || Objects.equals(p.proveedorId(), proveedorId))
                            .filter(p -> p.referencia().toLowerCase(Locale.ROOT).contains(ref))
                            .filter(p -> medioElegido == null || "Todos".equals(medioElegido)
                                    || p.medio().equalsIgnoreCase(medioElegido))
                            .toList();
                    tabla.clearSelection();
                    modelo.setRowCount(0);
                    BigDecimal suma = BigDecimal.ZERO;
                    for (Pago pago : filas) {
                        if (!pago.anulado()) suma = suma.add(pago.monto());
                        modelo.addRow(new Object[]{pago.id(), dia(pago.fecha()).format(FECHA), pago.proveedor(),
                            pago.origen(), moneda(pago.monto()), pago.medio(), pago.referencia(),
                            pago.anulado() ? "Anulado" : "Registrado"});
                    }
                    paginas.actualizar();
                    total.setText(moneda(suma));
                    estado.setText(filas.isEmpty() ? "No se encontraron pagos con los filtros seleccionados."
                            : "");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    estado.setText("Se interrumpió la consulta de pagos.");
                } catch (java.util.concurrent.ExecutionException ex) {
                    veterinaria.util.AppLog.warn(PanelInformePagosProveedores.class,
                            "No se pudieron consultar los pagos a proveedores", ex);
                    estado.setText("No se pudieron consultar los pagos a proveedores.");
                } finally {
                    buscar.setEnabled(true);
                }
            }
        }.execute();
    }

    private static List<Pago> consultar(Date inicio, Date fin) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            List<Pago> resultado = new ArrayList<>();
            List<CompraProveedorPago> compras = em.createQuery(
                    "SELECT p FROM CompraProveedorPago p JOIN p.cajaMovimiento m "
                    + "WHERE m.fecha >= :inicio AND m.fecha < :fin AND m.eliminado = false",
                    CompraProveedorPago.class)
                    .setParameter("inicio", inicio).setParameter("fin", fin).getResultList();
            for (CompraProveedorPago pago : compras) {
                resultado.add(fila(pago.getCajaMovimiento(), pago.getCompra().getProveedor(),
                        pago.getCajaMovimiento().getDescripcion()!=null && pago.getCajaMovimiento().getDescripcion().startsWith("Pago de deuda a proveedor - Factura ")
                                ? "Pago de deuda" : "Pago de compra", pago.getCompra().getNumeroFactura()));
            }
            List<CajaMovimiento> deudas = em.createQuery(
                    "SELECT m FROM CajaMovimiento m WHERE m.fecha >= :inicio AND m.fecha < :fin "
                    + "AND m.eliminado = false AND (m.descripcion = :anterior OR m.descripcion LIKE :actual)",
                    CajaMovimiento.class)
                    .setParameter("inicio", inicio).setParameter("fin", fin)
                    .setParameter("anterior", PAGO_DEUDA).setParameter("actual", CUENTA + "%").getResultList();
            for (CajaMovimiento mov : deudas) {
                Proveedor titular = null;
                String ref = "—";
                String descripcion = mov.getDescripcion();
                if (descripcion.startsWith(CUENTA)) {
                    String id = descripcion.substring(CUENTA.length()).strip();
                    if (id.matches("[0-9]{1,9}")) {
                        CuentaCorrienteProveedor cuenta = em.find(CuentaCorrienteProveedor.class, Integer.valueOf(id));
                        if (cuenta != null) titular = cuenta.getProveedor();
                        ref = "Cuenta N.º " + id;
                    }
                }
                resultado.add(fila(mov, titular, "Pago de deuda", ref));
            }
            resultado.sort(Comparator.comparing(Pago::fecha).thenComparing(Pago::id).reversed());
            return resultado;
        } finally {
            em.close();
        }
    }

    private static Pago fila(CajaMovimiento movimiento, Proveedor titular, String origen, String ref) {
        String nombre = titular == null ? "—" : Objects.toString(titular.getRazonSocial(), "").strip();
        if (nombre.isEmpty() && titular.getPersona() != null) {
            var persona = titular.getPersona();
            nombre = (Objects.toString(persona.getNombre(), "") + " "
                    + Objects.toString(persona.getApellido(), "")).strip();
        }
        return new Pago(movimiento.getIdMovimiento(),
                movimiento.getFechaHora() == null ? movimiento.getFecha() : movimiento.getFechaHora(),
                titular == null ? null : titular.getIdProveedor(), nombre.isEmpty() ? "—" : nombre, origen, movimiento.getMonto(),
                movimiento.getMetodoPago() == null ? "—" : movimiento.getMetodoPago().getNombre(),
                ref == null || ref.isBlank() ? "—" : ref, movimiento.isAnulado(),
                movimiento.getMotivoAnulacion());
    }

    private void verDetalle() {
        int seleccion = tabla.getSelectedRow();
        if (seleccion < 0) return;
        Pago pago = filas.get(tabla.convertRowIndexToModel(seleccion));
        String texto = "Movimiento N.º " + pago.id()
                + "\nFecha: " + dia(pago.fecha()).format(FECHA)
                + "\nProveedor: " + pago.proveedor() + "\nOrigen: " + pago.origen()
                + "\nImporte: " + moneda(pago.monto()) + "\nMedio: " + pago.medio()
                + "\nReferencia: " + pago.referencia()
                + "\nEstado: " + (pago.anulado() ? "Anulado" : "Registrado");
        if (pago.anulado() && pago.motivo() != null) texto += "\nMotivo: " + pago.motivo();
        JOptionPane.showMessageDialog(this, texto, "Detalle del pago", JOptionPane.INFORMATION_MESSAGE);
    }

    private static LocalDate dia(Date fecha) {
        return java.time.Instant.ofEpochMilli(fecha.getTime()).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static Date inicioDia(LocalDate fecha) {
        return Date.from(fecha.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private static String moneda(BigDecimal monto) {
        var formato = java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("es-AR"));
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(2);
        return "$ " + formato.format(monto);
    }

    private record Pago(Long id, Date fecha, Integer proveedorId, String proveedor, String origen, BigDecimal monto,
            String medio, String referencia, boolean anulado, String motivo) {}
}
