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

public class MascotaListadoXlsReporte implements Reporte {
    @Override public ReporteTipo tipo() { return ReporteTipo.MASCOTA_LISTADO; }

    @Override public File generar(ReporteRequest request) throws Exception {
        JTable tabla = request.get("tabla", JTable.class);
        if (tabla == null) throw new IllegalArgumentException("No se proporcionaron mascotas.");
        String filtro = request.get("estadoFiltro", String.class);
        if (filtro == null) filtro = "TODOS";
        filtro = filtro.toUpperCase();
        TableModel modelo = tabla.getModel();
        int[] cols = {2, 6, 4, 3, 5, 7, 8, 10, 11, 12};
        String[] titulos = {"Nombre", "Especie", "Raza", "Sexo", "Edad", "Dueño", "Castrado", "Tamaño", "Peso", "Estado"};
        File archivo = File.createTempFile("mascotas_", ".xls");
        archivo.deleteOnExit();
        try (Workbook libro = new HSSFWorkbook(); FileOutputStream out = new FileOutputStream(archivo)) {
            Sheet hoja = libro.createSheet("Mascotas");
            CellStyle cabecera = veterinaria.reportes.xls.XlsEstilo.encabezado(libro);
            CellStyle estiloCelda = veterinaria.reportes.xls.XlsEstilo.celda(libro);
            Row encabezado = hoja.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                Cell celda = encabezado.createCell(i);
                celda.setCellValue(titulos[i]); celda.setCellStyle(cabecera);
            }
            int salida = 1;
            for (int r = 0; r < modelo.getRowCount(); r++) {
                String estado = String.valueOf(modelo.getValueAt(r, 12));
                if (!"TODOS".equals(filtro) && !filtro.equalsIgnoreCase(estado)) continue;
                Row fila = hoja.createRow(salida++);
                for (int c = 0; c < cols.length; c++) {
                    Object valor = modelo.getValueAt(r, cols[c]);
                    Cell celda = fila.createCell(c);
                    celda.setCellValue(valor == null ? "" : valor.toString());
                    celda.setCellStyle(estiloCelda);
                }
            }
            veterinaria.reportes.xls.XlsEstilo.finalizarTabla(hoja, 0, cols.length, salida - 1);
            libro.write(out);
        }
        return archivo;
    }
}
