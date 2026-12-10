package veterinaria.reportes.impl;

import java.io.File;
import java.io.FileOutputStream;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import veterinaria.entidad.Mascota;
import veterinaria.reportes.core.Reporte;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;

public class MascotaRegistroXlsReporte implements Reporte {
    @Override public ReporteTipo tipo() { return ReporteTipo.MASCOTA_REGISTRO; }
    @Override public File generar(ReporteRequest request) throws Exception {
        Mascota m = request.get("mascota", Mascota.class);
        if (m == null) throw new IllegalArgumentException("No se proporcionó la mascota.");
        String dueno = m.getCliente() == null || m.getCliente().getPersona() == null ? ""
                : m.getCliente().getPersona().getNombre() + " " + m.getCliente().getPersona().getApellido();
        String[][] datos = {
            {"Nombre", m.getNombre()}, {"Estado", m.isActivo() ? "Activo" : "Inactivo"},
            {"Especie", m.getEspecie()}, {"Raza", m.getRaza()}, {"Sexo", m.getSexo()},
            {"Nacimiento", m.getFechaNacimiento() == null ? "" : m.getFechaNacimiento().toString()},
            {"Castrado", m.getCastrado()}, {"Tamaño", m.getTamano()}, {"Peso", m.getPeso()},
            {"Dueño", dueno}
        };
        File archivo = File.createTempFile("registro_mascota_", ".xls");
        archivo.deleteOnExit();
        try (Workbook libro = new HSSFWorkbook(); FileOutputStream out = new FileOutputStream(archivo)) {
            Sheet hoja = libro.createSheet("Ficha de mascota");
            CellStyle etiqueta = veterinaria.reportes.xls.XlsEstilo.etiqueta(libro);
            CellStyle valor = veterinaria.reportes.xls.XlsEstilo.celda(libro);
            CellStyle titulo = veterinaria.reportes.xls.XlsEstilo.titulo(libro);
            Row cabecera = hoja.createRow(0);
            cabecera.createCell(0).setCellValue("FICHA DE MASCOTA");
            cabecera.getCell(0).setCellStyle(titulo);
            cabecera.createCell(1).setCellStyle(titulo);
            for (int i = 0; i < datos.length; i++) {
                Row fila = hoja.createRow(i + 2);
                Cell c = fila.createCell(0); c.setCellValue(datos[i][0]); c.setCellStyle(etiqueta);
                Cell dato = fila.createCell(1);
                dato.setCellValue(datos[i][1] == null ? "" : datos[i][1]);
                dato.setCellStyle(valor);
            }
            hoja.autoSizeColumn(0); hoja.autoSizeColumn(1);
            hoja.setColumnWidth(0, Math.min(65280, Math.max(hoja.getColumnWidth(0) + 512, 5000)));
            hoja.setColumnWidth(1, Math.min(65280, Math.max(hoja.getColumnWidth(1) + 512, 9000)));
            libro.write(out);
        }
        return archivo;
    }
}
