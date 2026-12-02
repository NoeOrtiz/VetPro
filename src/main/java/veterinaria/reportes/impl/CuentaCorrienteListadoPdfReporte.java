package veterinaria.reportes.impl;

import javax.swing.JTable;
import javax.swing.table.TableModel;

import java.util.ArrayList;
import java.util.List;
import veterinaria.util.MoneyUtil;

import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

public class CuentaCorrienteListadoPdfReporte extends AbstractPdfReporte {

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.CC_LISTA_CUENTAS;
    }

    
    @Override
    protected boolean isLandscape() {
        return true;
    }
    @Override
    protected String titulo() {
        return "LISTADO DE CUENTAS CORRIENTES";
    }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        JTable tabla = request.get("tabla", JTable.class);
        if (tabla == null || tabla.getRowCount() == 0) {
            throw new Exception("No hay cuentas corrientes para imprimir.");
        }
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {

        String usuario = request.get("usuario", String.class);
        String rol = request.get("rol", String.class);

        if (usuario != null && !usuario.trim().isEmpty()) {
            pdf.text(PdfStyle.TXT_FONT, 10, pdf.getMargin(), pdf.getY(), "Usuario: " + usuario + ((rol != null && !rol.trim().isEmpty()) ? " (" + rol + ")" : ""));
            pdf.down(14f);
        }

        JTable tabla = request.get("tabla", JTable.class);
        TableModel m = tabla.getModel();

        List<String[]> filas = new ArrayList<>();
        for (int r = 0; r < m.getRowCount(); r++) {
            filas.add(new String[]{safe(m.getValueAt(r, 1)), safe(m.getValueAt(r, 2)),
                importe(m.getValueAt(r, 3)), safe(m.getValueAt(r, 4)), safe(m.getValueAt(r, 5)),
                safe(m.getValueAt(r, 6))});
        }
        UsuarioPdfPresentacion.resumen(pdf, new String[]{"Cuentas", String.valueOf(filas.size())});
        UsuarioPdfPresentacion.tabla(pdf, new String[]{"Cuenta", "Cliente", "Saldo", "Último consumo", "Último pago", "Estado"},
                new float[]{8, 28, 14, 17, 16, 17}, filas, () -> renderHeader(pdf, request));
    }

    static String importe(Object valor) {
        String texto = safe(valor).strip();
        if (texto.isEmpty() || texto.equals("-")) return texto;
        String monto = texto.replace("−", "-").replace("$", "").replaceAll("[\\s\\p{Z}]", "");
        if (monto.contains(",")) monto = monto.replace(".", "").replace(',', '.');
        boolean positivoExplicito = monto.startsWith("+");
        return (positivoExplicito ? "+" : "") + MoneyUtil.formatPesos(new java.math.BigDecimal(monto));
    }

    static String safe(Object valor) {
        if (valor instanceof java.time.LocalDate fecha) {
            return fecha.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        }
        return valor == null ? "" : valor.toString();
    }
}
