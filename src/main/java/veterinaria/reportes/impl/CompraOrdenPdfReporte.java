package veterinaria.reportes.impl;

import java.util.List;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

/** Orden de compra individual, con la identidad verde de los informes VetPRO. */
public class CompraOrdenPdfReporte extends AbstractPdfReporte {

    @Override public ReporteTipo tipo() { return ReporteTipo.COMPRA_ORDEN; }
    @Override protected String titulo() { return "ORDEN DE COMPRA"; }

    @Override protected void validar(ReporteRequest req) throws Exception {
        if (req.get("numero", String.class) == null || req.get("numero", String.class).isBlank())
            throw new Exception("No hay una orden guardada para imprimir.");
        if (req.get("filas", List.class) == null)
            throw new Exception("No se encontraron los productos de la orden.");
    }

    @Override @SuppressWarnings("unchecked")
    protected void renderBody(PdfDocument pdf, ReporteRequest req) throws Exception {
        UsuarioPdfPresentacion.resumen(pdf, new String[]{"Orden N°", valor(req, "numero")},
                new String[]{"Estado", valor(req, "estado")});
        UsuarioPdfPresentacion.seccion(pdf, "Datos de la orden");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
                {"Fecha del pedido", valor(req, "fecha")},
                {"Proveedor", valor(req, "proveedor")},
                {"CUIT", valor(req, "cuit")}
        }, 3);
        String observaciones = valor(req, "observaciones");
        if (!observaciones.isBlank()) {
            UsuarioPdfPresentacion.campos(pdf, new String[][]{{"Observaciones", observaciones}}, 1);
        }
        UsuarioPdfPresentacion.seccion(pdf, "Productos solicitados");
        List<String[]> filas = req.get("filas", List.class);
        UsuarioPdfPresentacion.tabla(pdf,
                new String[]{"Código", "Producto", "Cantidad", "Costo unitario", "Subtotal"},
                new float[]{12, 37, 13, 20, 18}, filas, () -> renderHeader(pdf, req));
        pdf.down(18f);
        if (pdf.getY() < pdf.getMargin() + 125f) {
            pdf.nuevaPagina();
            renderHeader(pdf, req);
        }
        UsuarioPdfPresentacion.campos(pdf, new String[][]{{"Total", valor(req, "total")}},
                1, PdfStyle.TXT_BOLD_FONT);
        pdf.text(PdfStyle.TXT_FONT, 8, pdf.getMargin(), pdf.getY(),
                "Esta orden no acredita pago ni recepción de mercadería.", PdfStyle.MUTED);
        pdf.down(14f);
    }

    private static String valor(ReporteRequest req, String clave) {
        String v = req.get(clave, String.class);
        return v == null ? "" : v;
    }
}
