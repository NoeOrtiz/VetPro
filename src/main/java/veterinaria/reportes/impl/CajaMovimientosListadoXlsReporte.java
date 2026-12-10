package veterinaria.reportes.impl;

import java.io.File;
import java.io.FileOutputStream;
import javax.swing.JTable;
import javax.swing.table.TableModel;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import veterinaria.reportes.core.Reporte;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;

public class CajaMovimientosListadoXlsReporte implements Reporte {
    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.CAJA_MOVIMIENTOS_LISTADO;
    }

    @Override
    public File generar(ReporteRequest request) throws Exception {
        JTable tabla = request.get("tabla", JTable.class);
        if (tabla == null || tabla.getRowCount() == 0) {
            throw new IllegalArgumentException("No hay movimientos para exportar.");
        }
        File archivo = File.createTempFile("vetpro_movimientos_caja_", ".xls");
        archivo.deleteOnExit();
        try (Workbook libro = new HSSFWorkbook(); FileOutputStream salida = new FileOutputStream(archivo)) {
            Sheet informacion = libro.createSheet("Resumen");
            informacion.createRow(0).createCell(0).setCellValue("Movimientos y cobros");
            informacion.getRow(0).getCell(0).setCellStyle(veterinaria.reportes.xls.XlsEstilo.titulo(libro));
            informacion.createRow(1).createCell(0).setCellValue("Filtros: " + java.util.Objects.toString(request.get("filtros", String.class), ""));
            informacion.createRow(2).createCell(0).setCellValue("Generado: " + new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(new java.util.Date()));
            informacion.createRow(3).createCell(0).setCellValue("Cantidad de movimientos: " + tabla.getModel().getRowCount());
            informacion.setColumnWidth(0, 30000);
            Sheet hoja = libro.createSheet("Movimientos 1");
            CellStyle titulo = veterinaria.reportes.xls.XlsEstilo.encabezado(libro);
            CellStyle moneda = veterinaria.reportes.xls.XlsEstilo.moneda(libro);
            CellStyle celdaTexto = veterinaria.reportes.xls.XlsEstilo.celda(libro);
            Row encabezado = hoja.createRow(0);
            TableModel datos = tabla.getModel();
            for (int c = 0; c < datos.getColumnCount(); c++) {
                Cell celda = encabezado.createCell(c);
                celda.setCellValue(datos.getColumnName(c));
                celda.setCellStyle(titulo);
            }
            for (int f = 0; f < datos.getRowCount(); f++) {
                if (f > 0 && f % 60000 == 0) {
                    veterinaria.reportes.xls.XlsEstilo.finalizarTabla(hoja, 0, datos.getColumnCount(), hoja.getLastRowNum());
                    hoja = libro.createSheet("Movimientos " + (f / 60000 + 1));
                    Row cabecera = hoja.createRow(0);
                    for (int c = 0; c < datos.getColumnCount(); c++) {
                        cabecera.createCell(c).setCellValue(datos.getColumnName(c));
                        cabecera.getCell(c).setCellStyle(titulo);
                    }
                }
                Row fila = hoja.createRow(f % 60000 + 1);
                for (int c = 0; c < datos.getColumnCount(); c++) {
                    Object valor = datos.getValueAt(f, c);
                    Cell celda = fila.createCell(c);
                    if (c == 3) {
                        celda.setCellValue(importe(valor).doubleValue());
                        celda.setCellStyle(moneda);
                    } else if (valor instanceof Number) {
                        celda.setCellValue(((Number) valor).doubleValue());
                        celda.setCellStyle(celdaTexto);
                    } else {
                        celda.setCellValue(valor == null ? "" : valor.toString());
                        celda.setCellStyle(celdaTexto);
                    }
                }
            }
            veterinaria.reportes.xls.XlsEstilo.finalizarTabla(hoja, 0, datos.getColumnCount(), hoja.getLastRowNum());
            libro.write(salida);
        }
        return archivo;
    }

    private static java.math.BigDecimal importe(Object valor) {
        if (valor instanceof java.math.BigDecimal decimal) return decimal;
        if (valor instanceof Number numero) return new java.math.BigDecimal(numero.toString());
        String texto = java.util.Objects.toString(valor, "0").replace("$", "").trim();
        if (texto.contains(",")) texto = texto.replace(".", "").replace(',', '.');
        return new java.math.BigDecimal(texto);
    }
}
