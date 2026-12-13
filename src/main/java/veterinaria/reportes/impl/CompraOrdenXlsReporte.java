package veterinaria.reportes.impl;

import java.io.File;
import java.nio.file.Files;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import veterinaria.reportes.core.*;
import veterinaria.reportes.xls.XlsEstilo;

/** Exportación de órdenes de compra con los estilos comunes de VetPRO. */
public class CompraOrdenXlsReporte implements Reporte {
    private final boolean listado;
    public CompraOrdenXlsReporte(boolean listado) { this.listado = listado; }
    @Override public ReporteTipo tipo() { return listado ? ReporteTipo.COMPRA_ORDEN_LISTADO : ReporteTipo.COMPRA_ORDEN; }

    @Override @SuppressWarnings("unchecked")
    public File generar(ReporteRequest req) throws Exception {
        List<String[]> filas = req.get("filas", List.class);
        if (filas == null || filas.isEmpty()) throw new IllegalArgumentException("No hay datos para exportar.");
        File archivo = File.createTempFile(listado ? "ordenes_compra_" : "orden_compra_", ".xls");
        archivo.deleteOnExit();
        try (var libro = new HSSFWorkbook(); var salida = Files.newOutputStream(archivo.toPath())) {
            Sheet hoja = libro.createSheet(listado ? "Órdenes de compra" : "Orden de compra");
            String[] titulos = listado
                    ? new String[]{"N.º de orden","Proveedor","CUIT","Productos","Unidades","Total","Estado","Fecha del pedido"}
                    : new String[]{"Código","Producto","Cantidad","Costo unitario","Subtotal"};
            var cabecera = XlsEstilo.encabezado(libro);
            var texto = XlsEstilo.celda(libro);
            var moneda = XlsEstilo.moneda(libro);
            moneda.setDataFormat(libro.createDataFormat().getFormat("\"$\" #,##0.00"));
            var total = libro.createCellStyle();
            total.cloneStyleFrom(moneda);
            Font negrita = libro.createFont(); negrita.setBold(true); total.setFont(negrita);
            var etiqueta = XlsEstilo.etiqueta(libro);
            var titulo = XlsEstilo.titulo(libro);
            Row encabezado = hoja.createRow(0);
            for (int i = 0; i < titulos.length; i++) encabezado.createCell(i).setCellStyle(titulo);
            encabezado.getCell(0).setCellValue(listado ? "ÓRDENES DE COMPRA - LISTADO" : "ORDEN DE COMPRA");
            hoja.addMergedRegion(new CellRangeAddress(0, 0, 0, titulos.length - 1));
            String[][] metadatos = listado ? new String[][]{{"Estado",valor(req,"estadoFiltro")},{"Búsqueda",valor(req,"busqueda")},{"Emitido por",valor(req,"emisor")}}
                    : new String[][]{{"Orden",valor(req,"numero")},{"Estado",valor(req,"estado")},{"Fecha",valor(req,"fecha")},
                    {"Proveedor",valor(req,"proveedor")},{"CUIT",valor(req,"cuit")},{"Observaciones",valor(req,"observaciones")},{"Emitido por",valor(req,"emisor")}};
            int r = 2;
            for (String[] par : metadatos) {
                Row fila = hoja.createRow(r++);
                fila.createCell(0).setCellValue(par[0]); fila.getCell(0).setCellStyle(etiqueta);
                fila.createCell(1).setCellValue(par[1]); fila.getCell(1).setCellStyle(texto);
                hoja.addMergedRegion(new CellRangeAddress(r-1, r-1, 1, titulos.length-1));
            }
            int inicio = r + 1;
            Row columnas = hoja.createRow(inicio);
            columnas.setHeightInPoints(23);
            for (int i = 0; i < titulos.length; i++) {
                Cell celda = columnas.createCell(i); celda.setCellValue(titulos[i]); celda.setCellStyle(cabecera);
            }
            r = inicio + 1;
            for (String[] datos : filas) {
                Row fila = hoja.createRow(r++);
                for (int i = 0; i < titulos.length; i++) {
                    Cell celda = fila.createCell(i); celda.setCellStyle(texto);
                    String v = i < datos.length ? Objects.toString(datos[i], "") : "";
                    boolean importe = listado ? i == 5 : i == 3 || i == 4;
                    boolean cantidad = listado ? i == 3 || i == 4 : i == 2;
                    if ((importe || cantidad) && !v.isBlank()) {
                        try {
                            String n = v.replace("$","").replaceAll("[\\s\\u00A0\\u202F]", "");
                            if (n.contains(",")) n = n.replace(".","").replace(",",".");
                            celda.setCellValue(new BigDecimal(n).doubleValue());
                            if (importe) celda.setCellStyle(moneda);
                        } catch (NumberFormatException ex) { celda.setCellValue(v); }
                    } else celda.setCellValue(v);
                }
            }
            int ultimoDato = r - 1;
            if (!listado) {
                Row fila = hoja.createRow(r + 1);
                fila.createCell(3).setCellValue("TOTAL"); fila.getCell(3).setCellStyle(cabecera);
                Cell celda = fila.createCell(4); celda.setCellFormula("SUM(E"+(inicio+2)+":E"+(ultimoDato+1)+")"); celda.setCellStyle(total);
            }
            XlsEstilo.finalizarTabla(hoja, inicio, titulos.length, ultimoDato);
            libro.write(salida);
        }
        return archivo;
    }
    private static String valor(ReporteRequest req, String clave) { return Objects.toString(req.get(clave, String.class), ""); }
}
