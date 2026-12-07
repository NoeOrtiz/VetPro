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
    private static final java.awt.Color FRANJA = new java.awt.Color(0xF18A12);
    private static final java.awt.Color FONDO = new java.awt.Color(0xF1F2F4);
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
        var cliente = mascota == null ? null : mascota.getCliente();
        var persona = cliente == null ? null : cliente.getPersona();
        String dueño = persona == null ? null
                : (seguro(persona.getNombre()) + " " + seguro(persona.getApellido())).trim();

        seccion(pdf, "DATOS DEL EVENTO");
        par(pdf, "ID DE EVENTO", evento.getIdEvento(), "FECHA Y HORA",
                evento.getFecha() == null ? null : evento.getFecha().format(FECHA));
        par(pdf, "TIPO", evento.getTipo(), "PROFESIONAL", evento.getProfesional());
        par(pdf, "PACIENTE", mascota == null ? null : mascota.getNombre(),
                "ID DE MASCOTA", mascota == null ? null : mascota.getIdMascota());
        par(pdf, "DUEÑO", dueño, "ESPECIE", mascota == null ? null : mascota.getEspecie());
        par(pdf, "RAZA", mascota == null ? null : mascota.getRaza(), "SEXO", mascota == null ? null : mascota.getSexo());
        par(pdf, "FECHA DE NACIMIENTO", mascota == null || mascota.getFechaNacimiento() == null ? null
                : mascota.getFechaNacimiento().format(DateTimeFormatter.ISO_LOCAL_DATE),
                "PESO", mascota == null ? null : mascota.getPeso());
        par(pdf, "TAMAÑO", mascota == null ? null : mascota.getTamano(),
                "CASTRADO", mascota == null ? null : mascota.getCastrado());
        par(pdf, "TABLA DE ORIGEN", evento.getRefTabla(), "ID DE ORIGEN", evento.getRefId());

        seccion(pdf, "DETALLE");
        campoLargo(pdf, "RESUMEN", evento.getResumen());
        campoLargo(pdf, "OBSERVACIONES", evento.getObservaciones());
    }

    private void seccion(PdfDocument pdf, String texto) throws Exception {
        pdf.ensureSpace(55f);
        float x = pdf.getMargin();
        pdf.fillRect(x, pdf.getY() - 12f, 3f, 12f, FRANJA);
        pdf.text(PdfStyle.TXT_BOLD_FONT, 10, x + 10f, pdf.getY() - 9f, texto);
        pdf.down(27f);
    }

    private void par(PdfDocument pdf, String izquierda, Object valorIzq, String derecha, Object valorDer)
            throws Exception {
        float x = pdf.getMargin() + 10f;
        float mitad = pdf.getUsableWidth() / 2f;
        List<String> izq = lineas(pdf, valorIzq, mitad - 22f);
        List<String> der = lineas(pdf, valorDer, mitad - 22f);
        int cantidad = Math.max(izq.size(), der.size());
        float alto = 17f + 13f * cantidad;
        pdf.ensureSpace(alto + 8f);
        float y = pdf.getY();
        fondo(pdf, y, alto);
        pdf.text(PdfStyle.TXT_BOLD_FONT, 9, x, y, izquierda);
        pdf.text(PdfStyle.TXT_BOLD_FONT, 9, x + mitad, y, derecha);
        for (int i = 0; i < Math.max(izq.size(), der.size()); i++) {
            if (i < izq.size()) pdf.text(PdfStyle.TXT_FONT, 10, x, y - 14f - i * 13f, izq.get(i));
            if (i < der.size()) pdf.text(PdfStyle.TXT_FONT, 10, x + mitad, y - 14f - i * 13f, der.get(i));
        }
        pdf.down(alto);
    }

    private void fondo(PdfDocument pdf, float y, float alto) throws Exception {
        float x = pdf.getMargin();
        pdf.fillRect(x, y + 7f - alto, pdf.getUsableWidth(), alto, FONDO);
        pdf.fillRect(x, y + 7f - alto, 3f, alto, FRANJA);
    }

    private void campoLargo(PdfDocument pdf, String etiqueta, String valor) throws Exception {
        float x = pdf.getMargin() + 10f;
        pdf.ensureSpace(31f);
        fondo(pdf, pdf.getY(), 15f);
        pdf.text(PdfStyle.TXT_BOLD_FONT, 9, x, pdf.getY(), etiqueta);
        pdf.down(15f);
        for (String linea : lineas(pdf, valor, pdf.getUsableWidth() - 20f)) {
            pdf.ensureSpace(15f);
            fondo(pdf, pdf.getY(), 14f);
            pdf.text(PdfStyle.TXT_FONT, 10, x, pdf.getY(), linea);
            pdf.down(14f);
        }
        pdf.down(7f);
    }

    private List<String> lineas(PdfDocument pdf, Object valor, float ancho) throws Exception {
        String texto = seguro(valor);
        return pdf.wrapText(PdfStyle.TXT_FONT, 10, texto.isBlank() ? "No registrado" : texto, ancho);
    }

    private static String seguro(Object valor) {
        return valor == null ? "" : valor.toString();
    }
}
