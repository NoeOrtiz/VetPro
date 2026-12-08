
package veterinaria.reportes.impl;

import javax.swing.JTable;
import javax.swing.table.TableModel;

import java.util.ArrayList;
import java.util.List;

import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import static veterinaria.reportes.impl.CuentaCorrienteListadoPdfReporte.importe;
import static veterinaria.reportes.impl.CuentaCorrienteListadoPdfReporte.safe;

public class CuentaCorrienteMovimientosPdfReporte extends AbstractPdfReporte {

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.CC_MOVIMIENTOS;
    }

    @Override
    protected String titulo() {
        return "MOVIMIENTOS DE CUENTA CORRIENTE";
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
        String cliente = request.get("cliente", String.class);
        String cuenta = request.get("cuenta", String.class);
        String filtros = request.get("filtros", String.class);
        String saldo = request.get("saldo", String.class);
        String limite = request.get("limite", String.class);
        UsuarioPdfPresentacion.seccionDestacada(pdf, "Cuenta corriente");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Cliente", cliente}, {"Cuenta", cuenta}
        }, 2);

        if (filtros != null && !filtros.isBlank()) {
            for (String linea : pdf.wrapText(veterinaria.reportes.pdf.PdfStyle.TXT_FONT, 9,
                    "Filtros: " + filtros, pdf.getUsableWidth())) {
                pdf.ensureSpace(15f);
                pdf.text(veterinaria.reportes.pdf.PdfStyle.TXT_FONT, 9, pdf.getMargin(), pdf.getY(), linea);
                pdf.down(14f);
            }
        }

        TableModel modelo = request.get("tabla", JTable.class).getModel();
        List<String[]> filas = new ArrayList<>();
        for (int r = 0; r < modelo.getRowCount(); r++) {
            filas.add(new String[]{safe(modelo.getValueAt(r, 3)), safe(modelo.getValueAt(r, 4)),
                importe(modelo.getValueAt(r, 5)), safe(modelo.getValueAt(r, 2))});
        }
        UsuarioPdfPresentacion.seccionDestacada(pdf, "Movimientos");
        UsuarioPdfPresentacion.tabla(pdf, new String[]{"Fecha", "Tipo", "Monto", "Descripción"},
                new float[]{14, 14, 17, 55}, filas, () -> renderHeader(pdf, request));
        pdf.down(8f);
        UsuarioPdfPresentacion.importesDestacados(pdf, "Resumen de la cuenta", new String[][]{
            {"Límite", importe(limite)}, {"Saldo", importe(saldo)}
        });
    }
}
