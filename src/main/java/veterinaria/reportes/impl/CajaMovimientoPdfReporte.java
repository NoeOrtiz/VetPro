package veterinaria.reportes.impl;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;


import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Persona;
import veterinaria.entidad.Recibo;
import veterinaria.entidad.Usuario;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;

public class CajaMovimientoPdfReporte extends AbstractPdfReporte {

    private static final DateTimeFormatter DTF_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.CAJA_MOVIMIENTO;
    }

    @Override
    protected String titulo() {
        return "MOVIMIENTO DE CAJA - DETALLE";
    }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        CajaMovimiento mov = request.get("movimiento", CajaMovimiento.class);
        if (mov == null) {
            throw new Exception("Movimiento no proporcionado.");
        }
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        CajaMovimiento mov = request.get("movimiento", CajaMovimiento.class);

        String id = mov.getIdMovimiento() != null ? mov.getIdMovimiento().toString() : "-";
        String tipo = mov.getTipoMovimiento() != null ? mov.getTipoMovimiento().name() : "-";
        String fecha = formatFecha(mov.getFecha());

        BigDecimal monto = mov.getMonto() != null ? mov.getMonto() : BigDecimal.ZERO;

        Usuario u = mov.getUsuario();
        String usuario = nombreUsuario(u);

        MetodoPago mp = mov.getMetodoPago();
        String metodo = mp != null ? safe(mp.getNombre()) : "N/A";

        Recibo r = mov.getRecibo();
        String recibo = (r != null && r.getIdRecibo() != null) ? ("#" + r.getIdRecibo()) : "N/A";

        String descripcionInforme = request.get("descripcionMovimiento", String.class);
        String desc = descripcionInforme == null ? safe(mov.getDescripcion()) : descripcionInforme;

        UsuarioPdfPresentacion.resumen(pdf, new String[]{"Movimiento N.º", id}, new String[]{"Tipo", tipo});
        UsuarioPdfPresentacion.seccionDestacada(pdf, "Datos del movimiento");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Fecha", fecha}, {"Tipo", tipo}, {"Usuario", usuario},
            {"Método de pago", metodo}, {"Recibo / fuente", recibo}
        }, 3);

        UsuarioPdfPresentacion.importesDestacados(pdf, "Importe",
                new String[][]{{"Monto", "$ " + formatMoney(monto)}});
        UsuarioPdfPresentacion.seccionDestacada(pdf, "Descripción");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{{"Detalle", desc}}, 1);
    }

    private static String formatFecha(java.util.Date fecha) {
        if (fecha == null) {
            return "-";
        }
        try {
            if (fecha instanceof java.sql.Date) {
                return ((java.sql.Date) fecha).toLocalDate().format(DTF_FECHA);
            }
            if (fecha instanceof java.sql.Timestamp) {
                return ((java.sql.Timestamp) fecha).toInstant()
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                        .format(DTF_FECHA);
            }
            return java.time.Instant.ofEpochMilli(fecha.getTime())
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .format(DTF_FECHA);
        } catch (Exception e) {
            return String.valueOf(fecha);
        }
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }

    private static String nombreUsuario(Usuario u) {
        if (u == null) return "-";
        Persona p = u.getPersona();
        if (p == null) {
            return u.getNombreUsuario() != null ? u.getNombreUsuario() : "-";
        }
        String nombre = (p.getNombre() != null ? p.getNombre() : "") +
                (p.getApellido() != null ? " " + p.getApellido() : "");
        nombre = nombre.trim();
        if (nombre.isEmpty()) {
            return u.getNombreUsuario() != null ? u.getNombreUsuario() : "-";
        }
        return nombre;
    }

    private static String formatMoney(BigDecimal v) {
        try {
            java.text.NumberFormat nf = java.text.NumberFormat.getNumberInstance(new java.util.Locale("es", "AR"));
            nf.setMinimumFractionDigits(2);
            nf.setMaximumFractionDigits(2);
            return nf.format(v != null ? v : BigDecimal.ZERO);
        } catch (Exception e) {
            return String.valueOf(v != null ? v : BigDecimal.ZERO);
        }
    }
}
