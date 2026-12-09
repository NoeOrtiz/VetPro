package veterinaria.reportes.impl;

import java.util.Arrays;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

public class VentasRecibosPdfReporte extends AbstractPdfReporte {

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.VENTAS_RECIBOS;
    }

    @Override
    protected String titulo() {
        return "INFORME - VENTAS Y RECIBOS";
    }

    @Override
    protected boolean isLandscape() {
        return true;
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        String[][] filas = request.get("filas", String[][].class);
        UsuarioPdfPresentacion.tabla(pdf, request.get("columnas", String[].class),
                new float[]{82, 110, 150, 85, 140, 100, 85},
                Arrays.asList(filas), () -> renderHeader(pdf, request));
        pdf.down(16f);
        pdf.ensureSpace(44f);
        UsuarioPdfPresentacion.seccionDestacada(pdf, "Resumen");
        for (String bloque : request.get("resumen", String.class).split("\\R")) {
            if (bloque.isBlank()) continue;
            for (String linea : pdf.wrapText(PdfStyle.TXT_FONT, 9, bloque, pdf.getUsableWidth())) {
                pdf.ensureSpace(15f);
                pdf.text(PdfStyle.TXT_FONT, 9, pdf.getMargin(), pdf.getY(), linea, PdfStyle.MUTED);
                pdf.down(13f);
            }
        }
    }
}
