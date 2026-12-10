package veterinaria.reportes.impl;

import java.io.File;
import java.nio.file.Files;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import veterinaria.entidad.Persona;
import veterinaria.entidad.Usuario;
import veterinaria.reportes.core.Reporte;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;

public class UsuarioRegistroXlsReporte implements Reporte {

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.USUARIO_REGISTRO;
    }

    @Override
    public File generar(ReporteRequest request) throws Exception {
        Usuario usuario = request.get("usuario", Usuario.class);
        if (usuario == null) throw new IllegalArgumentException("Usuario no proporcionado.");
        Persona persona = request.get("persona", Persona.class);
        String[][] datos = {
            {"Nombre", persona == null ? request.get("nombre", String.class) : persona.getNombre()},
            {"Apellido", persona == null ? request.get("apellido", String.class) : persona.getApellido()},
            {"DNI", persona == null ? request.get("dni", String.class) : persona.getDni()},
            {"Teléfono", persona == null ? request.get("telefono", String.class) : persona.getTelefono()},
            {"Dirección", persona == null ? request.get("direccion", String.class) : persona.getDireccion()},
            {"Usuario", usuario.getNombreUsuario()},
            {"E-mail", usuario.getEmail()},
            {"Rol", request.get("rol", String.class)},
            {"Estado", usuario.isActivo() ? "Activo" : "Inactivo"},
            {"Emitido por", request.get("emisor", String.class)}
        };

        File archivo = File.createTempFile("ficha_usuario_", ".xls");
        archivo.deleteOnExit();
        try (var libro = new HSSFWorkbook(); var salida = Files.newOutputStream(archivo.toPath())) {
            Sheet hoja = libro.createSheet("Ficha de usuario");
            var estiloEtiqueta = veterinaria.reportes.xls.XlsEstilo.etiqueta(libro);
            var estiloValor = veterinaria.reportes.xls.XlsEstilo.celda(libro);
            var estiloTitulo = veterinaria.reportes.xls.XlsEstilo.titulo(libro);
            Row cabecera = hoja.createRow(0);
            cabecera.createCell(0).setCellValue("FICHA DE USUARIO");
            cabecera.getCell(0).setCellStyle(estiloTitulo);
            cabecera.createCell(1).setCellStyle(estiloTitulo);
            for (int i = 0; i < datos.length; i++) {
                Row fila = hoja.createRow(i + 2);
                var etiqueta = fila.createCell(0);
                etiqueta.setCellValue(datos[i][0]);
                etiqueta.setCellStyle(estiloEtiqueta);
                var valor = fila.createCell(1);
                valor.setCellValue(datos[i][1] == null ? "" : datos[i][1]);
                valor.setCellStyle(estiloValor);
            }
            hoja.autoSizeColumn(0);
            hoja.autoSizeColumn(1);
            hoja.setColumnWidth(0, Math.min(65280, Math.max(hoja.getColumnWidth(0) + 512, 5000)));
            hoja.setColumnWidth(1, Math.min(65280, Math.max(hoja.getColumnWidth(1) + 512, 9000)));
            libro.write(salida);
        }
        return archivo;
    }
}
