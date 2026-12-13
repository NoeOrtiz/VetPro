package veterinaria.reportes.impl;

import java.util.List;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;

/** Listado de órdenes en A4 horizontal, con todas las coincidencias de la búsqueda. */
public class CompraOrdenListadoPdfReporte extends AbstractPdfReporte {

    @Override public ReporteTipo tipo() { return ReporteTipo.COMPRA_ORDEN_LISTADO; }
    @Override protected String titulo() { return "ÓRDENES DE COMPRA - LISTADO"; }
    @Override protected boolean isLandscape() { return true; }

    @Override protected void validar(ReporteRequest req) throws Exception {
        List<?> filas = req.get("filas", List.class);
        if (filas == null || filas.isEmpty()) throw new Exception("No hay órdenes para imprimir.");
    }

    @Override @SuppressWarnings("unchecked")
    protected void renderBody(PdfDocument pdf, ReporteRequest req) throws Exception {
        List<String[]> filas = req.get("filas", List.class);
        String estado = req.get("estadoFiltro", String.class);
        UsuarioPdfPresentacion.resumen(pdf, new String[]{"Órdenes", String.valueOf(filas.size())},
                new String[]{"Estado", estado == null ? "Todos" : estado});
        String busqueda = req.get("busqueda", String.class);
        if (busqueda != null && !busqueda.isBlank()) {
            UsuarioPdfPresentacion.campos(pdf, new String[][]{{"Búsqueda", busqueda}}, 1);
        }
        UsuarioPdfPresentacion.tabla(pdf,
                new String[]{"N.º de orden", "Proveedor", "CUIT", "Productos", "Unidades",
                    "Total", "Estado", "Fecha del pedido"},
                new float[]{11, 25, 12, 9, 8, 12, 15, 13}, filas, () -> renderHeader(pdf, req));
    }
}
