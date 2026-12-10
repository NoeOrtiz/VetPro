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

public class UsuarioListadoXlsReporte implements Reporte {
    @Override public ReporteTipo tipo() { return ReporteTipo.USUARIO_LISTADO; }

    @Override public File generar(ReporteRequest request) throws Exception {
        JTable tabla = request.get("tabla", JTable.class);
        if (tabla == null) throw new IllegalArgumentException("No hay datos de usuarios.");
        TableModel modelo = tabla.getModel();
        String filtro = request.get("estadoFiltro", String.class);
        if (filtro == null || filtro.isBlank()) filtro = "TODOS";
        filtro = filtro.trim().toUpperCase(java.util.Locale.ROOT);
        int[] columnas = {1,2,3,4,5,6,7,8,9};
        String[] titulos = {"Nombre","Apellido","DNI","Teléfono","Dirección","Rol","Usuario","E-mail","Estado"};
        File archivo = File.createTempFile("usuarios_", ".xls");
        archivo.deleteOnExit();
        try (Workbook libro = new HSSFWorkbook(); FileOutputStream salida = new FileOutputStream(archivo)) {
            Sheet hoja = libro.createSheet("Usuarios");
            CellStyle encabezado = veterinaria.reportes.xls.XlsEstilo.encabezado(libro);
            CellStyle estiloCelda = veterinaria.reportes.xls.XlsEstilo.celda(libro);
            Row cab = hoja.createRow(0);
            for (int i=0; i<titulos.length; i++) {
                Cell celda=cab.createCell(i); celda.setCellValue(titulos[i]); celda.setCellStyle(encabezado);
            }
            int fila=1;
            for (int r=0; r<modelo.getRowCount(); r++) {
                String estado=String.valueOf(modelo.getValueAt(r,9)).trim().toUpperCase(java.util.Locale.ROOT);
                if (!"TODOS".equals(filtro) && !filtro.equals(estado)) continue;
                Row destino=hoja.createRow(fila++);
                for (int i=0; i<columnas.length; i++) {
                    Object dato=modelo.getValueAt(r,columnas[i]);
                    Cell celda = destino.createCell(i);
                    celda.setCellValue(dato==null ? "" : String.valueOf(dato));
                    celda.setCellStyle(estiloCelda);
                }
            }
            veterinaria.reportes.xls.XlsEstilo.finalizarTabla(hoja, 0, titulos.length, fila - 1);
            libro.write(salida);
        }
        return archivo;
    }
}
