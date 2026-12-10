package veterinaria.reportes.impl;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import veterinaria.reportes.xls.XlsEstilo;

/** Exportación de los resultados ya consultados, con el diseño Excel de VetPRO. */
public final class VentasRecibosXlsReporte {
    private VentasRecibosXlsReporte() {}

    public record Venta(String recibo, String fecha, String cliente, BigDecimal total,
            String medios, BigDecimal cobrado, BigDecimal financiado, String detalle) {}

    public static void generar(File archivo, String filtros, List<Venta> ventas,
            BigDecimal vendido, BigDecimal cobrado, BigDecimal financiado,
            Map<String, BigDecimal> distribucionCompleta, boolean consultaLimitada) throws Exception {
        try (Workbook libro = new HSSFWorkbook()) {
            CellStyle moneda = XlsEstilo.moneda(libro);
            CellStyle encabezado = XlsEstilo.encabezado(libro);
            CellStyle texto = XlsEstilo.celda(libro);
            CellStyle etiqueta = XlsEstilo.etiqueta(libro);
            CellStyle titulo = XlsEstilo.titulo(libro);
            CellStyle detalle = libro.createCellStyle();
            detalle.cloneStyleFrom(texto);
            detalle.setWrapText(true);
            Sheet resumen = libro.createSheet("Resumen");
            par(resumen, 0, "Ventas y recibos", "", titulo, titulo);
            resumen.getRow(0).setHeightInPoints(18);
            par(resumen, 1, "Filtros", filtros, etiqueta, texto);
            par(resumen, 2, "Generado", new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date()), etiqueta, texto);
            par(resumen, 3, "Cantidad de ventas", Integer.toString(ventas.size()), etiqueta, texto);
            importe(resumen, 4, "Total de ventas coincidentes", vendido, etiqueta, moneda);
            importe(resumen, 5, "Importe del medio / pagos registrados", cobrado, etiqueta, moneda);
            importe(resumen, 6, "Financiación original", financiado, etiqueta, moneda);
            par(resumen, 8, "Distribución completa de ventas coincidentes", "", encabezado, encabezado);
            int i = 9;
            for (var entrada : distribucionCompleta.entrySet()) {
                importe(resumen, i++, entrada.getKey(), entrada.getValue(), etiqueta, moneda);
            }
            if (financiado.signum() != 0) {
                importe(resumen, i++, "Cuenta Corriente (financiación)", financiado, etiqueta, moneda);
            }
            if (consultaLimitada) {
                par(resumen, i + 1, "Aviso", "La consulta muestra hasta 500 recibos. Acotá el período para consultar más.", etiqueta, detalle);
            }
            resumen.setColumnWidth(0, 13000);
            resumen.setColumnWidth(1, 25000);

            Sheet hoja = libro.createSheet("Ventas 1");
            Row cabecera = hoja.createRow(0);
            String[] columnas = {"Recibo", "Fecha", "Cliente", "Total venta", "Medios",
                "Importe medio / pagos", "Financiado", "Detalle"};
            for (int c = 0; c < columnas.length; c++) {
                celda(cabecera, c, columnas[c], encabezado);
                hoja.setColumnWidth(c, c == 7 ? 22000 : 6500);
            }
            hoja.createFreezePane(0, 1);
            hoja.setAutoFilter(new CellRangeAddress(0, ventas.size(), 0, columnas.length - 1));
            int fila = 1;
            for (Venta v : ventas) {
                Row row = hoja.createRow(fila++);
                celda(row, 0, v.recibo(), texto);
                celda(row, 1, v.fecha(), texto);
                celda(row, 2, v.cliente(), texto);
                numero(row, 3, v.total(), moneda);
                celda(row, 4, v.medios(), texto);
                numero(row, 5, v.cobrado(), moneda);
                numero(row, 6, v.financiado(), moneda);
                String descripcion = v.detalle() == null ? "" : v.detalle().stripTrailing();
                celda(row, 7, descripcion, detalle);
                int lineas = 0;
                for (String linea : descripcion.split("\\R", -1)) {
                    lineas += Math.max(1, (linea.length() + 79) / 80);
                }
                row.setHeightInPoints(Math.min(409, Math.max(15, lineas * 15)));
            }
            libro.setActiveSheet(0);
            try (var salida = Files.newOutputStream(archivo.toPath())) {
                libro.write(salida);
            }
        }
    }

    private static void celda(Row row, int c, String valor, CellStyle estilo) {
        Cell cell = row.createCell(c);
        cell.setCellValue(valor == null ? "" : valor);
        cell.setCellStyle(estilo);
    }

    private static void numero(Row row, int c, BigDecimal valor, CellStyle estilo) {
        Cell cell = row.createCell(c);
        cell.setCellValue(valor.doubleValue());
        cell.setCellStyle(estilo);
    }

    private static void par(Sheet sheet, int i, String nombre, String valor,
            CellStyle etiqueta, CellStyle estilo) {
        Row row = sheet.createRow(i);
        celda(row, 0, nombre, etiqueta);
        celda(row, 1, valor, estilo);
    }

    private static void importe(Sheet sheet, int i, String nombre, BigDecimal valor,
            CellStyle etiqueta, CellStyle moneda) {
        Row row = sheet.createRow(i);
        celda(row, 0, nombre, etiqueta);
        numero(row, 1, valor, moneda);
    }
}
