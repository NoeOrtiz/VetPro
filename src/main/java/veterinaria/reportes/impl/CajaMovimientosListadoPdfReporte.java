package veterinaria.reportes.impl;

import java.math.BigDecimal;
import java.util.Locale;

import javax.swing.JTable;
import javax.swing.table.TableModel;

import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

public class CajaMovimientosListadoPdfReporte extends AbstractPdfReporte {

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.CAJA_MOVIMIENTOS_LISTADO;
    }

    @Override
    protected String titulo() {
        return "INFORME - MOVIMIENTOS Y COBROS";
    }

    @Override
    protected boolean isLandscape() {
        return true;
    }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        JTable tabla = request.get("tabla", JTable.class);
        if (tabla == null || tabla.getRowCount() == 0) {
            throw new Exception("No hay movimientos para imprimir.");
        }
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        JTable tabla = request.get("tabla", JTable.class);
        TableModel m = tabla.getModel();

        String filtros = request.get("filtros", String.class);
        UsuarioPdfPresentacion.resumen(pdf, new String[]{"Movimientos", String.valueOf(m.getRowCount())});
        if (filtros != null && !filtros.isBlank()) {
            UsuarioPdfPresentacion.seccionDestacada(pdf, "Filtros aplicados");
            for (String linea : pdf.wrapText(PdfStyle.TXT_FONT, 9, filtros, pdf.getUsableWidth())) {
                pdf.ensureSpace(15f);
                pdf.text(PdfStyle.TXT_FONT, 9, pdf.getMargin(), pdf.getY(), linea, PdfStyle.MUTED);
                pdf.down(13f);
            }
            pdf.down(9f);
        }

        java.util.List<String[]> filas = new java.util.ArrayList<>();
        BigDecimal ingresos = BigDecimal.ZERO;
        BigDecimal egresos = BigDecimal.ZERO;
        for (int r = 0; r < m.getRowCount(); r++) {
            String[] fila = new String[7];
            for (int i = 0; i < fila.length; i++) fila[i] = safe(m.getValueAt(r, i + 1));
            filas.add(fila);
            String tipo = java.text.Normalizer.normalize(fila[1], java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
            if ("CREDITO".equals(tipo)) ingresos = ingresos.add(parseMoneySafe(fila[2]));
            if ("DEBITO".equals(tipo)) egresos = egresos.add(parseMoneySafe(fila[2]));
        }
        UsuarioPdfPresentacion.seccionDestacada(pdf, "Operaciones");
        UsuarioPdfPresentacion.tabla(pdf,
                new String[]{"Fecha", "Tipo", "Monto", "Usuario", "Método", "Recibo", "Descripción"},
                new float[]{75, 85, 85, 95, 100, 75, 215}, filas, () -> renderHeader(pdf, request));
        pdf.down(18f);
        UsuarioPdfPresentacion.importesDestacados(pdf, "Resumen", new String[][]{
            {"Ingresos", "$ " + formatMoney(ingresos)},
            {"Egresos", "$ " + formatMoney(egresos)},
            {"Neto", "$ " + formatMoney(ingresos.subtract(egresos))}
        });
    }

    private static String safe(Object o) {
        return o != null ? o.toString() : "";
    }

    private static String formatMoney(BigDecimal v) {
        try {
            java.text.NumberFormat nf = java.text.NumberFormat.getNumberInstance(new Locale("es", "AR"));
            nf.setMinimumFractionDigits(2);
            nf.setMaximumFractionDigits(2);
            return nf.format(v != null ? v : BigDecimal.ZERO);
        } catch (Exception e) {
            return String.valueOf(v != null ? v : BigDecimal.ZERO);
        }
    }

    private static BigDecimal parseMoneySafe(String s) {
        if (s == null) return BigDecimal.ZERO;
        try {
            String clean = s.replace("$", "").trim();
            if (clean.contains(",") && clean.contains(".")) {
                clean = clean.replace(".", "").replace(",", ".");
            } else if (clean.contains(",")) {
                clean = clean.replace(",", ".");
            }
            return new BigDecimal(clean);
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }
}
