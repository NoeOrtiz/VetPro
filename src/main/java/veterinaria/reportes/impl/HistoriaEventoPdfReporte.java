package veterinaria.reportes.impl;

import java.time.format.DateTimeFormatter;
import java.util.List;
import veterinaria.entidad.HistoriaEvento;
import veterinaria.entidad.Mascota;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

public class HistoriaEventoPdfReporte extends AbstractPdfReporte {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    @Override public ReporteTipo tipo() { return ReporteTipo.HISTORIA_EVENTO; }
    @Override protected String titulo() { return "HISTORIA CLÍNICA - REGISTRO"; }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        if (request.get("evento", HistoriaEvento.class) == null) {
            throw new Exception("Seleccione un registro de historia clínica.");
        }
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        HistoriaEvento evento = request.get("evento", HistoriaEvento.class);
        Mascota mascota = request.get("mascota", Mascota.class);
        HistoriaClinicaPdfReporte.datosPropietarioPaciente(pdf, mascota);
        HistoriaClinicaPdfReporte.seccion(pdf, "03  DATOS DEL EVENTO");
        par(pdf, "ID de evento", evento.getIdEvento(), "Fecha y hora",
                evento.getFecha() == null ? null : evento.getFecha().format(FECHA));
        par(pdf, "Tipo", evento.getTipo(), "Profesional", evento.getProfesional());
        par(pdf, "Tabla de origen", evento.getRefTabla(), "ID de origen", evento.getRefId());
        campoLargo(pdf, "Tamaño del paciente", mascota == null ? null : mascota.getTamano());

        HistoriaClinicaPdfReporte.seccion(pdf, "04  DETALLE CLÍNICO");
        campoLargo(pdf, "Resumen", evento.getResumen());
        campoLargo(pdf, "Observaciones", evento.getObservaciones());
    }

    private void par(PdfDocument pdf, String izquierda, Object valorIzq, String derecha, Object valorDer)
            throws Exception {
        HistoriaClinicaPdfReporte.campoPar(pdf, izquierda, seguro(valorIzq), derecha, seguro(valorDer));
    }

    private void campoLargo(PdfDocument pdf, String etiqueta, String valor) throws Exception {
        float x = pdf.getMargin() + 10f;
        pdf.ensureSpace(31f);
        pdf.text(PdfStyle.TXT_BOLD_FONT, 9, x, pdf.getY(), etiqueta);
        pdf.down(15f);
        for (String linea : lineas(pdf, valor, pdf.getUsableWidth() - 20f)) {
            pdf.ensureSpace(15f);
            pdf.text(PdfStyle.TXT_FONT, 10, x, pdf.getY(), linea);
            pdf.down(14f);
        }
        pdf.down(12f);
    }

    private List<String> lineas(PdfDocument pdf, Object valor, float ancho) throws Exception {
        String texto = seguro(valor);
        return pdf.wrapText(PdfStyle.TXT_FONT, 10, texto.isBlank() ? "No registrado" : texto, ancho);
    }

    private static String seguro(Object valor) {
        return valor == null ? "" : valor.toString();
    }
}
