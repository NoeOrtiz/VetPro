package veterinaria.vista;

import java.awt.Component;
import java.awt.Dimension;
import java.text.NumberFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.UUID;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import net.miginfocom.swing.MigLayout;
import veterinaria.entidad.MetodoPago;
import veterinaria.servicio.DevolucionVentaService;
import veterinaria.servicio.DevolucionVentaService.Seleccion;

final class DialogoDevolucionVenta {

    private record Cantidades(JSpinner devolver, JSpinner reponer) {}
    private record Medio(MetodoPago metodo) {
        @Override public String toString() { return metodo.getNombre(); }
    }

    private final Component padre;
    private final String numero;
    private final DevolucionVentaService servicio = new DevolucionVentaService();
    private final NumberFormat moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-AR"));

    DialogoDevolucionVenta(Component padre, String numero) {
        this.padre = padre;
        this.numero = numero;
    }

    boolean mostrar() {
        try {
            return editar(Long.parseLong(numero.substring(3)));
        } catch (RuntimeException ex) {
            veterinaria.util.AppLog.warn(DialogoDevolucionVenta.class, "No se pudo abrir la devolución", ex);
            error("No se pudo consultar la devolución. Verificá que la base tenga aplicada la migración.");
            return false;
        }
    }

    private boolean editar(long recibo) {
        var renglones = servicio.consultar(recibo);
        if (renglones.isEmpty()) {
            JOptionPane.showMessageDialog(padre, "Este recibo no tiene productos pendientes de devolver.",
                    "Registrar devolución", JOptionPane.INFORMATION_MESSAGE);
            return false;
        }
        JPanel lista = new JPanel(new MigLayout("insets 8, wrap 4", "[grow,fill][right][right][right]"));
        lista.add(new JLabel("Producto"));
        lista.add(new JLabel("Disponible"));
        lista.add(new JLabel("Devolver"));
        lista.add(new JLabel("Reponer"));
        var controles = new LinkedHashMap<Long, Cantidades>();
        for (var item : renglones) {
            JSpinner devolver = new JSpinner(new SpinnerNumberModel(0, 0, item.disponible(), 1));
            SpinnerNumberModel modeloReposicion = new SpinnerNumberModel(0, 0, 0, 1);
            JSpinner reponer = new JSpinner(modeloReposicion);
            devolver.addChangeListener(e -> {
                int cantidad = (Integer) devolver.getValue();
                if ((Integer) reponer.getValue() > cantidad) reponer.setValue(cantidad);
                modeloReposicion.setMaximum(cantidad);
            });
            lista.add(new JLabel(item.producto()));
            lista.add(new JLabel(Integer.toString(item.disponible())));
            lista.add(devolver, "w 75!");
            lista.add(reponer, "w 75!");
            controles.put(item.id(), new Cantidades(devolver, reponer));
        }

        JScrollPane scroll = new JScrollPane(lista);
        scroll.setPreferredSize(new Dimension(630, Math.min(310, lista.getPreferredSize().height + 8)));
        JPanel formulario = new JPanel(new MigLayout("insets 0, fillx, wrap", "[grow,fill]"));
        formulario.add(new JLabel("Indicá cuántas unidades vuelven a stock en condiciones de venta."));
        formulario.add(scroll);
        formulario.add(new JLabel("Motivo de la devolución"));
        JTextField motivo = new JTextField(30);
        formulario.add(motivo);
        String clave = UUID.randomUUID().toString();
        while (JOptionPane.showConfirmDialog(padre, formulario, "Devolución del recibo " + numero,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                if (motivo.getText().isBlank() || motivo.getText().strip().length() > 255) {
                    throw new IllegalArgumentException("Ingresá un motivo de hasta 255 caracteres.");
                }
                var seleccion = new LinkedHashMap<Long, Seleccion>();
                for (var entrada : controles.entrySet()) {
                    Cantidades control = entrada.getValue();
                    control.devolver().commitEdit();
                    control.reponer().commitEdit();
                    int cantidad = (Integer) control.devolver().getValue();
                    if (cantidad > 0) seleccion.put(entrada.getKey(),
                            new Seleccion(cantidad, (Integer) control.reponer().getValue()));
                }
                var importes = servicio.calcular(recibo, seleccion);
                JPanel revision = new JPanel(new MigLayout("insets 0, wrap 1", "[grow,fill]"));
                revision.add(new JLabel("Total de la devolución: " + moneda.format(importes.total())));
                revision.add(new JLabel("Crédito en cuenta corriente: " + moneda.format(importes.cuentaCorriente())));
                revision.add(new JLabel("Reintegro al cliente: " + moneda.format(importes.reintegro())));
                JComboBox<Medio> medio = new JComboBox<>();
                JTextField referencia = new JTextField(25);
                if (importes.reintegro().signum() > 0) {
                    for (MetodoPago metodo : servicio.medios()) medio.addItem(new Medio(metodo));
                    medio.setSelectedIndex(-1);
                    revision.add(new JLabel("Medio del reintegro"));
                    revision.add(medio);
                    revision.add(new JLabel("Referencia del reintegro (obligatoria para medios no efectivos)"));
                    revision.add(referencia);
                }
                if (JOptionPane.showConfirmDialog(padre, revision, "Confirmar devolución",
                        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) continue;
                Medio elegido = (Medio) medio.getSelectedItem();
                servicio.registrar(clave, recibo, seleccion, motivo.getText(),
                        elegido == null ? null : elegido.metodo().getIdMetodoPago(), referencia.getText(), importes);
                JOptionPane.showMessageDialog(padre, "Devolución registrada para " + numero + ".");
                return true;
            } catch (java.text.ParseException ex) {
                error("Ingresá cantidades enteras dentro del límite disponible.");
            } catch (IllegalArgumentException | IllegalStateException ex) {
                error(ex.getMessage());
            } catch (RuntimeException ex) {
                veterinaria.util.AppLog.warn(DialogoDevolucionVenta.class, "No se pudo registrar la devolución", ex);
                error("Verificá el estado del recibo antes de volver a registrar la devolución.");
                return false;
            }
        }
        return false;
    }

    private void error(String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Registrar devolución", JOptionPane.ERROR_MESSAGE);
    }
}
