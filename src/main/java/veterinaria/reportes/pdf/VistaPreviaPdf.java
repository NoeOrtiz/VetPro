package veterinaria.reportes.pdf;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.io.File;
import java.io.IOException;
import javax.swing.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.printing.PDFPageable;
import org.apache.pdfbox.rendering.PDFRenderer;

public final class VistaPreviaPdf {

    private VistaPreviaPdf() {}

    public static void mostrar(Component padre, File archivo) throws IOException {
        try (PDDocument documento = PDDocument.load(archivo)) {
            JDialog ventana = new JDialog(padre == null ? null : SwingUtilities.getWindowAncestor(padre),
                    archivo.getName(), Dialog.ModalityType.APPLICATION_MODAL);
            ventana.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            try {
                configurar(ventana, archivo, documento);
                var pantalla = ventana.getGraphicsConfiguration().getBounds();
                ventana.setSize(Math.min(980, pantalla.width - 40), Math.min(760, pantalla.height - 80));
                ventana.setLocationRelativeTo(padre);
                ventana.setVisible(true);
            } finally {
                ventana.dispose();
            }
        }
    }

    private static void configurar(JDialog ventana, File archivo, PDDocument documento) throws IOException {
        PDFRenderer renderer = new PDFRenderer(documento);
        JLabel hoja = new JLabel();
        hoja.setHorizontalAlignment(SwingConstants.CENTER);
        hoja.setVerticalAlignment(SwingConstants.TOP);
        JScrollPane visor = new JScrollPane(hoja);
        ventana.add(visor, BorderLayout.CENTER);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.LEADING));
        JButton anterior = new JButton("Anterior");
        JButton siguiente = new JButton("Siguiente");
        JLabel numero = new JLabel();
        int total = documento.getNumberOfPages();
        if (total == 0) throw new IOException("El PDF no tiene páginas.");
        anterior.setEnabled(false);
        siguiente.setEnabled(total > 1);
        numero.setText("1 / " + total);
        hoja.setIcon(new ImageIcon(renderer.renderImageWithDPI(0, 110)));

        anterior.addActionListener(e -> navegar(ventana, renderer, hoja, visor, numero, anterior, siguiente, -1, total));
        siguiente.addActionListener(e -> navegar(ventana, renderer, hoja, visor, numero, anterior, siguiente, 1, total));
        acciones.add(anterior);
        acciones.add(numero);
        acciones.add(siguiente);

        JButton imprimir = new JButton("Imprimir");
        imprimir.addActionListener(e -> imprimir(ventana, documento));
        acciones.add(imprimir);
        JButton guardar = new JButton("Guardar PDF");
        guardar.addActionListener(e -> {
            try {
                ReporteEjecutor.guardarCopiaPdf(ventana, archivo);
            } catch (IOException ex) {
                mostrarError(ventana, ex);
            }
        });
        acciones.add(guardar);
        JButton abrir = new JButton("Abrir en Windows");
        abrir.addActionListener(e -> {
            try {
                ReporteEjecutor.abrirVistaPreviaPdf(archivo);
            } catch (IOException | RuntimeException ex) {
                mostrarError(ventana, ex);
            }
        });
        acciones.add(abrir);
        ventana.add(acciones, BorderLayout.NORTH);
    }

    private static void navegar(JDialog ventana, PDFRenderer renderer, JLabel hoja, JScrollPane visor,
            JLabel numero, JButton anterior, JButton siguiente, int paso, int total) {
        Integer actual = (Integer) hoja.getClientProperty("pagina");
        int pagina = (actual == null ? 0 : actual) + paso;
        try {
            hoja.setIcon(new ImageIcon(renderer.renderImageWithDPI(pagina, 110)));
            hoja.putClientProperty("pagina", pagina);
            numero.setText((pagina + 1) + " / " + total);
            anterior.setEnabled(pagina > 0);
            siguiente.setEnabled(pagina + 1 < total);
            visor.getViewport().setViewPosition(new java.awt.Point());
        } catch (IOException ex) {
            mostrarError(ventana, ex);
        }
    }

    private static void imprimir(JDialog ventana, PDDocument documento) {
        try {
            PrinterJob trabajo = PrinterJob.getPrinterJob();
            trabajo.setPageable(new PDFPageable(documento));
            if (trabajo.printDialog()) trabajo.print();
        } catch (PrinterException | RuntimeException ex) {
            mostrarError(ventana, ex);
        }
    }

    private static void mostrarError(Component padre, Exception ex) {
        JOptionPane.showMessageDialog(padre, ex.getMessage(), "Vista previa del PDF", JOptionPane.ERROR_MESSAGE);
    }
}
