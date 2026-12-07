package veterinaria.reportes.impl;

import java.util.ArrayList;
import java.util.List;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;

/** Reporte legible para impresión A4 apaisada, independiente de la página visible de la tabla. */
public class VisitaListadoPdfReporte extends AbstractPdfReporte {

    @Override public ReporteTipo tipo() { return ReporteTipo.VISITA_LISTADO; }
    @Override protected String titulo() { return "LISTADO DE CONSULTAS"; }
    @Override protected boolean isLandscape() { return true; }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        List<?> filas = request.get("filas", List.class);
        if (filas == null || filas.isEmpty())
            throw new Exception("No hay consultas para el informe seleccionado.");
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        List<?> fuente = request.get("filas", List.class);
        List<String[]> filas = new ArrayList<>();
        for (Object entrada : fuente) {
            if (!(entrada instanceof String[] fila)) continue;
            String[] copia = java.util.Arrays.copyOf(fila, 9);
            copia[7] = fechaLegible(copia[7]);
            filas.add(copia);
        }
        String filtro = request.get("filtro", String.class);
        UsuarioPdfPresentacion.resumen(pdf,
                new String[]{"Consultas", String.valueOf(filas.size())},
                new String[]{"Filtro", filtro == null ? "Todas" : filtro});
        UsuarioPdfPresentacion.tabla(pdf,
                new String[]{"N.º", "Paciente", "Responsable", "Motivo",
                    "Estado", "Veterinario", "Prioridad", "Fecha", "Tratamiento"},
                new float[]{4, 8, 14, 13, 10, 12, 8, 10, 21}, filas,
                () -> renderHeader(pdf, request));
    }

    private String fechaLegible(String fecha) {
        if (fecha == null || fecha.isBlank()) return "-";
        String limpio = fecha.replace(" a las ", " ");
        try {
            java.time.LocalDateTime valor = java.time.LocalDateTime.parse(
                    limpio.trim().replace(' ', 'T'));
            return valor.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yy HH:mm"));
        } catch (java.time.format.DateTimeParseException ex) {
            return limpio;
        }
    }

}
