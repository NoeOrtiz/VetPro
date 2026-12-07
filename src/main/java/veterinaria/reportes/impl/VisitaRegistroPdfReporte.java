package veterinaria.reportes.impl;

import java.time.format.DateTimeFormatter;
import java.util.List;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.Mascota;
import veterinaria.entidad.Persona;
import veterinaria.entidad.Visita;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

/** Ficha clínica de una consulta, preparada para texto largo sin superposiciones. */
public class VisitaRegistroPdfReporte extends AbstractPdfReporte {
    @Override public ReporteTipo tipo() { return ReporteTipo.VISITA_REGISTRO; }
    @Override protected String titulo() { return "REGISTRO DE CONSULTA VETERINARIA"; }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        if (request.get("visita", Visita.class) == null)
            throw new Exception("Seleccione una consulta para imprimir.");
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        Visita v = request.get("visita", Visita.class);
        Mascota mascota = v.getMascota();
        // El titular histórico corresponde a la consulta, no al dueño actual.
        Cliente cliente = v.getCliente();
        Persona persona = cliente == null ? null : cliente.getPersona();
        String responsable = persona == null ? "-"
                : (texto(persona.getNombre()) + " " + texto(persona.getApellido())).trim();
        String fecha = v.getFecha() == null ? "-"
                : v.getFecha().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String hora = v.getHora() == null ? "-"
                : v.getHora().format(DateTimeFormatter.ofPattern("HH:mm"));

        float x = pdf.getMargin();
        UsuarioPdfPresentacion.resumen(pdf,
                new String[]{"Consulta N.º", texto(v.getIdVisita())},
                new String[]{"Estado", texto(v.getEstado())});
        UsuarioPdfPresentacion.seccion(pdf, "Paciente y responsable");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Paciente", mascota == null ? "-" : texto(mascota.getNombre())},
            {"Responsable", responsable},
            {"Especie", texto(v.getEspecieConsulta() == null
                    ? (mascota == null ? null : mascota.getEspecie()) : v.getEspecieConsulta())},
            {"Raza", texto(v.getRazaConsulta() == null
                    ? (mascota == null ? null : mascota.getRaza()) : v.getRazaConsulta())},
            {"Peso de esta consulta", v.getPesoConsulta() == null ? "No registrado"
                    : v.getPesoConsulta().toPlainString().replace('.', ',') + " kg"},
        }, 3);
        UsuarioPdfPresentacion.seccion(pdf, "Datos de la atención");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Fecha y hora", fecha + "  " + hora},
            {"Veterinario", texto(v.getUsuarioAtiende())},
            {"Prioridad", texto(v.getPrioridadAtencion())}
        }, 3);
        if (v.getIdConsultaOrigen() != null || v.getProximoControlRecomendado() != null) {
            UsuarioPdfPresentacion.seccion(pdf, "Seguimiento");
            UsuarioPdfPresentacion.campos(pdf, new String[][]{
                {"Seguimiento de", v.getIdConsultaOrigen() == null
                        ? "Sin vinculación" : "Consulta N.º " + v.getIdConsultaOrigen()},
                {"Próximo control recomendado", v.getProximoControlRecomendado() == null
                        ? "No indicado" : v.getProximoControlRecomendado().format(
                                DateTimeFormatter.ofPattern("dd/MM/yyyy"))}
            }, 2);
        }
        UsuarioPdfPresentacion.seccion(pdf, "Motivo, diagnóstico y tratamiento");
        campo(pdf, request, "Motivo de consulta", texto(v.getMotivoVisita()));
        campo(pdf, request, "Diagnóstico", texto(v.getPatologia()));
        campo(pdf, request, "Evolución y tratamiento", texto(v.getTratamiento()));
        pdf.down(14f);
        pdf.ensureSpace(28f);
        pdf.text(PdfStyle.TXT_FONT, 9, x, pdf.getY(),
                "Registrado por: " + texto(v.getUsuarioGestion()));
        pdf.down(15f);
    }

    private void campo(PdfDocument pdf, ReporteRequest request, String titulo, String valor) throws Exception {
        float x = pdf.getMargin();
        List<String> lineas = pdf.wrapText(PdfStyle.TXT_FONT, 10, valor, pdf.getUsableWidth() - 26f);
        int inicio = 0;
        while (inicio < lineas.size()) {
            if (pdf.getY() < pdf.getMargin() + 50f) {
                pdf.nuevaPagina();
                renderHeader(pdf, request);
            }
            float arriba = pdf.getY();
            int capacidad = Math.max(1, (int) ((arriba - pdf.getMargin() - 34f) / 14f));
            int fin = Math.min(lineas.size(), inicio + capacidad);
            float alto = 25f + (fin - inicio) * 14f;
            pdf.fillRect(x, arriba - alto, pdf.getUsableWidth(), alto, PdfStyle.PANEL);
            pdf.fillRect(x, arriba - alto, 3.2f, alto, PdfStyle.ACCENT);
            pdf.text(PdfStyle.TXT_BOLD_FONT, 8, x + 13f, arriba - 13f,
                    inicio == 0 ? titulo : titulo + " (continuación)", PdfStyle.MUTED);
            for (int i = inicio; i < fin; i++) {
                pdf.text(PdfStyle.TXT_FONT, 10, x + 13f, arriba - 28f - (i - inicio) * 14f,
                        lineas.get(i), PdfStyle.INK);
            }
            pdf.down(alto + 10f);
            inicio = fin;
        }
    }

    private String texto(Object value) {
        String s = value == null ? "" : String.valueOf(value).trim();
        return s.isBlank() ? "-" : s;
    }
}
