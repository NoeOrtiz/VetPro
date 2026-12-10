package veterinaria.vista.componentes;

import java.awt.*;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.miginfocom.swing.MigLayout;
import com.toedter.calendar.JDateChooser;
import veterinaria.entidad.Usuario;
import veterinaria.entidad.util.ProveedorItem;
import veterinaria.servicio.EgresoCajaService;
import veterinaria.util.MoneyUtil;
import veterinaria.util.ui.EstiloHibrido;
import veterinaria.util.ui.DateChooserThemeSupport;

/** Diálogo de captura y revisión de gastos en efectivo. */
public final class EgresoCajaDialog extends JDialog {
    private final EgresoCajaService servicio = new EgresoCajaService();
    private final Usuario usuario;
    private final String clave = "EGRESO-" + UUID.randomUUID();
    private final JTextField concepto = new JTextField();
    private final JTextField monto = new JTextField();
    private final JComboBox<ProveedorItem> proveedor = new JComboBox<>();
    private final JTextField comprobante = new JTextField();
    private final JDateChooser fecha = new JDateChooser();
    private final JTextArea observacion = new JTextArea(3, 24);
    private final JLabel titulo = new JLabel("Registrar gasto / egreso");
    private final JLabel actual = new JLabel("—");
    private final JLabel restante = new JLabel("—");
    private final JLabel aviso = new JLabel(" ");
    private final JButton recargar = new JButton("Actualizar saldo");
    private final JButton volver = new JButton("Volver");
    private final JButton revisar = new JButton("Revisar y confirmar");
    private final JButton confirmar = new JButton("Confirmar egreso");
    private final JButton cancelar = new JButton("Cancelar");
    private final JPanel pasos = new JPanel(new CardLayout());
    private final JPanel revision = new JPanel(new MigLayout("insets 16, fillx, wrap 2, gapy 12", "[grow,fill][right]"));
    private EgresoCajaService.EstadoCaja estado;
    private Long sesionInicial;
    private EgresoCajaService.Datos borrador;
    private boolean ocupado;
    private boolean guardado;
    private boolean proveedoresListos;

    private EgresoCajaDialog(Window owner, Usuario usuario) {
        super(owner, "Registrar gasto / egreso", ModalityType.APPLICATION_MODAL);
        this.usuario = usuario;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        JPanel cuerpo = new JPanel(new BorderLayout(0, 12));
        cuerpo.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        JPanel cabecera = new JPanel(new BorderLayout(0, 8));
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 23f));
        cabecera.add(titulo, BorderLayout.NORTH);
        cabecera.add(new JLabel("Salida de efectivo de la caja actual."), BorderLayout.SOUTH);
        cuerpo.add(cabecera, BorderLayout.NORTH);
        JPanel carga = new JPanel(new MigLayout("insets 8 0, fillx, wrap 2, gapy 12", "[pref]16[0:pref,grow,fill]"));
        campo(carga, "Concepto / descripción: *", concepto);
        monto.setFont(monto.getFont().deriveFont(Font.BOLD, 18f));
        campo(carga, "Importe en efectivo: *", monto);
        proveedor.setSelectedIndex(-1);
        campo(carga, "Proveedor: *", proveedor);
        campo(carga, "Número de comprobante:", comprobante);
        fecha.setDateFormatString("dd/MM/yyyy");
        fecha.setDate(new Date());
        DateChooserThemeSupport.estiloInforme(fecha);
        campo(carga, "Fecha del comprobante (opcional):", fecha);
        observacion.setLineWrap(true);
        observacion.setWrapStyleWord(true);
        carga.add(new JLabel("Observación:"));
        carga.add(new JScrollPane(observacion), "growx, h 70:90");
        pasos.add(carga, "carga");
        pasos.add(revision, "revision");
        JScrollPane scroll = new JScrollPane(pasos);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        cuerpo.add(scroll, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout(0, 12));
        JPanel saldos = new JPanel(new GridLayout(1, 2, 16, 0));
        saldos.add(indicador("Efectivo actual en Caja", actual));
        saldos.add(indicador("Efectivo en Caja después del egreso", restante));
        pie.add(saldos, BorderLayout.NORTH);
        aviso.putClientProperty("html.disable", Boolean.TRUE);
        pie.add(aviso, BorderLayout.CENTER);
        JPanel acciones = EstiloHibrido.filaAcciones();
        EstiloHibrido.botonesSecundarios(recargar, volver, revisar, cancelar);
        EstiloHibrido.botonesPrimarios(confirmar);
        EstiloHibrido.iconosBoton("cancelar_usuario.svg", cancelar);
        EstiloHibrido.alturaAcciones(recargar, volver, revisar, confirmar, cancelar);
        for (JButton b : new JButton[]{recargar, volver, revisar, confirmar, cancelar}) acciones.add(b);
        pie.add(acciones, BorderLayout.SOUTH);
        cuerpo.add(pie, BorderLayout.SOUTH);
        setContentPane(cuerpo);
        recargar.addActionListener(e -> cargarSaldo());
        volver.addActionListener(e -> volver());
        revisar.addActionListener(e -> revisar());
        confirmar.addActionListener(e -> confirmar());
        cancelar.addActionListener(e -> cerrar());
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { cerrar(); }
        });
        getRootPane().registerKeyboardAction(e -> cerrar(),
                KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        monto.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { actualizarRestante(); }
            public void removeUpdate(DocumentEvent e) { actualizarRestante(); }
            public void changedUpdate(DocumentEvent e) { actualizarRestante(); }
        });
        Rectangle pantalla = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setPreferredSize(new Dimension(Math.min(780, pantalla.width - 40), Math.min(650, pantalla.height - 60)));
        pack();
        setLocationRelativeTo(owner);
        acciones();
        cargarProveedores();
        cargarSaldo();
    }

    public static boolean mostrar(Component padre, Usuario usuario) {
        EgresoCajaDialog dialogo = new EgresoCajaDialog(SwingUtilities.getWindowAncestor(padre), usuario);
        dialogo.setVisible(true);
        return dialogo.guardado;
    }

    private static void campo(JPanel panel, String nombre, JComponent campo) {
        JLabel label = new JLabel(nombre);
        label.setLabelFor(campo);
        panel.add(label);
        panel.add(campo, "growx, hmin 34");
    }

    private static JPanel indicador(String etiqueta, JLabel valor) {
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        valor.setFont(valor.getFont().deriveFont(Font.BOLD, 18f));
        panel.add(new JLabel(etiqueta), BorderLayout.NORTH);
        panel.add(valor, BorderLayout.CENTER);
        return panel;
    }

    private BigDecimal importe() {
        String s = monto.getText().strip();
        if (!s.matches("(?:[0-9]+|[0-9]{1,3}(?:\\.[0-9]{3})+)(?:,[0-9]{1,2})?"))
            throw new IllegalArgumentException("Ingresá un importe válido. Ejemplo: 1.250,50.");
        return new BigDecimal(s.replace(".", "").replace(',', '.'));
    }

    private void cargarProveedores() {
        proveedor.setEnabled(false);
        new SwingWorker<java.util.List<ProveedorItem>, Void>() {
            @Override protected java.util.List<ProveedorItem> doInBackground() { return servicio.consultarProveedores(); }
            @Override protected void done() {
                if (!isDisplayable()) return;
                try {
                    for (ProveedorItem p : get()) proveedor.addItem(p);
                    proveedor.setSelectedIndex(-1);
                    proveedoresListos = proveedor.getItemCount() > 0;
                    if (!proveedoresListos) aviso.setText("No hay proveedores activos.");
                } catch (Exception ex) { error(ex); }
                proveedor.setEnabled(proveedoresListos);
                acciones();
            }
        }.execute();
    }

    private void cargarSaldo() {
        if (ocupado) return;
        ocupado = true;
        aviso.setText("Consultando efectivo disponible…");
        acciones();
        new SwingWorker<EgresoCajaService.EstadoCaja, Void>() {
            @Override protected EgresoCajaService.EstadoCaja doInBackground() { return servicio.consultarDisponible(); }
            @Override protected void done() {
                if (!isDisplayable()) return;
                ocupado = false;
                try {
                    var nuevo = get();
                    if (sesionInicial == null) sesionInicial = nuevo.idSesion();
                    if (!sesionInicial.equals(nuevo.idSesion())) throw new IllegalStateException("La sesión cambió. Cerrá este diálogo e iniciá un nuevo egreso.");
                    estado = nuevo;
                    actual.setText(MoneyUtil.formatPesos(estado.disponible()));
                    aviso.setText(proveedor.getItemCount() == 0 && proveedoresListos ? "No hay proveedores activos." : " ");
                } catch (Exception ex) {
                    estado = null;
                    actual.setText("—");
                    error(ex);
                }
                actualizarRestante();
                acciones();
            }
        }.execute();
    }

    private void actualizarRestante() {
        if (estado == null) { restante.setText("—"); return; }
        try {
            BigDecimal valor = monto.getText().isBlank() ? BigDecimal.ZERO : importe();
            BigDecimal saldo = estado.disponible().subtract(valor);
            restante.setText(MoneyUtil.formatPesos(saldo));
            restante.setForeground(saldo.signum() < 0 ? new Color(210, 75, 75) : UIManager.getColor("Label.foreground"));
        } catch (IllegalArgumentException ex) { restante.setText("—"); }
    }

    private void acciones() {
        recargar.setEnabled(!ocupado);
        cancelar.setEnabled(!ocupado);
        volver.setEnabled(!ocupado && borrador != null);
        revisar.setEnabled(!ocupado && borrador == null && estado != null && proveedoresListos);
        confirmar.setEnabled(!ocupado && borrador != null && estado != null
                && borrador.monto().compareTo(estado.disponible()) <= 0);
    }

    private void revisar() {
        if (!revisar.isEnabled()) return;
        try {
            ProveedorItem p = (ProveedorItem) proveedor.getSelectedItem();
            Date f = fecha.getDate();
            var datos = new EgresoCajaService.Datos(importe(), concepto.getText(),
                    p == null ? null : p.getIdProveedor(), comprobante.getText(),
                    f == null ? null : f.toInstant().atZone(ZoneId.systemDefault()).toLocalDate(), observacion.getText());
            datos.descripcion(p.toString());
            if (datos.monto().compareTo(estado.disponible()) > 0) throw new IllegalArgumentException("Efectivo insuficiente en Caja.");
            borrador = datos;
            revision.removeAll();
            JLabel importe = new JLabel(MoneyUtil.formatPesos(datos.monto()));
            importe.setFont(importe.getFont().deriveFont(Font.BOLD, 30f));
            revision.add(importe, "span, wrap");
            JTextArea detalle = new JTextArea(datos.descripcion(p.toString()).replace(" | ", "\n"));
            detalle.setEditable(false);
            detalle.setOpaque(false);
            detalle.setLineWrap(true);
            detalle.setWrapStyleWord(true);
            detalle.setFont(UIManager.getFont("Label.font"));
            revision.add(detalle, "span, growx, wmin 0, wrap");
            revision.add(new JLabel("Al confirmar se descontará efectivo de Caja."), "span, wrap");
            titulo.setText("Revisá el egreso");
            ((CardLayout) pasos.getLayout()).show(pasos, "revision");
            aviso.setText(" ");
            acciones();
            volver.requestFocusInWindow();
        } catch (RuntimeException ex) { error(ex); }
    }

    private void volver() {
        if (ocupado) return;
        borrador = null;
        titulo.setText("Registrar gasto / egreso");
        ((CardLayout) pasos.getLayout()).show(pasos, "carga");
        aviso.setText(" ");
        acciones();
    }

    private void confirmar() {
        if (!confirmar.isEnabled()) return;
        ocupado = true;
        acciones();
        aviso.setText("Registrando egreso…");
        var datos = borrador;
        Long idSesion = estado.idSesion();
        new SwingWorker<Long, Void>() {
            @Override protected Long doInBackground() { return servicio.registrar(datos, usuario, clave, idSesion); }
            @Override protected void done() {
                ocupado = false;
                try { get(); guardado = true; dispose(); }
                catch (Exception ex) { error(ex); acciones(); }
            }
        }.execute();
    }

    private void error(Throwable ex) {
        Throwable causa = ex instanceof ExecutionException && ex.getCause() != null ? ex.getCause() : ex;
        String mensaje = causa.getMessage() == null ? "No se pudo completar la operación." : causa.getMessage();
        aviso.setText(mensaje);
        aviso.setToolTipText(mensaje);
        JOptionPane.showMessageDialog(this, mensaje, "Registrar gasto / egreso", JOptionPane.WARNING_MESSAGE);
    }

    private void cerrar() {
        if (!ocupado) dispose();
    }
}
