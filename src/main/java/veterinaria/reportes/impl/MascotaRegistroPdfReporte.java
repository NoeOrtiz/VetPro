package veterinaria.reportes.impl;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;


import veterinaria.entidad.Cliente;
import veterinaria.entidad.Mascota;
import veterinaria.entidad.Persona;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;

public class MascotaRegistroPdfReporte extends AbstractPdfReporte {

    private static final DateTimeFormatter DTF_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.MASCOTA_REGISTRO;
    }

    @Override
    protected String titulo() {
        return "REGISTRO DE MASCOTA";
    }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        Mascota m = request.get("mascota", Mascota.class);
        if (m == null) {
            throw new Exception("Mascota no proporcionada.");
        }
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        Mascota m = request.get("mascota", Mascota.class);
        Cliente cliente = m.getCliente();
        Persona persona = cliente == null ? null : cliente.getPersona();
        String dueno = persona == null ? "Sin especificar"
                : (safe(persona.getNombre()) + " " + safe(persona.getApellido())).trim();
        String estado = m.isActivo() ? "Activo" : "Inactivo";
        LocalDate nacimiento = m.getFechaNacimiento();
        UsuarioPdfPresentacion.resumen(pdf,
                new String[]{"Mascota N.º", safe(m.getIdMascota())},
                new String[]{"Estado", estado});
        UsuarioPdfPresentacion.seccion(pdf, "Datos del paciente");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Nombre", safe(m.getNombre())}, {"Estado", estado},
            {"Especie", safe(m.getEspecie())}, {"Raza", safe(m.getRaza())},
            {"Sexo", safe(m.getSexo())}, {"Castrado", safe(m.getCastrado())},
            {"Fecha de nacimiento", nacimiento == null ? "Sin especificar" : nacimiento.format(DTF_FECHA)},
            {"Edad", calcularEdad(nacimiento)}, {"Tamaño", safe(m.getTamano())},
            {"Peso (kg)", safe(m.getPeso())}
        }, 2);
        UsuarioPdfPresentacion.seccion(pdf, "Responsable");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{{"Dueño", dueno}}, 1);
    }

    private String calcularEdad(LocalDate fechaNacimiento) {
        if (fechaNacimiento == null) return "";
        try {
            Period p = Period.between(fechaNacimiento, LocalDate.now());
            int anios = p.getYears();
            int meses = p.getMonths();
            if (anios > 0 && meses > 0) return anios + " años, " + meses + " meses";
            if (anios > 0) return anios + " años";
            if (meses > 0) return meses + " meses";
            int dias = p.getDays();
            return dias + " días";
        } catch (Exception ignore) {
            return "";
        }
    }

    private String safe(Object o) {
        return (o == null) ? "" : String.valueOf(o);
    }
}
