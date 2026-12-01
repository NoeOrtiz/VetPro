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
            var fuente = libro.createFont();
            fuente.setBold(true);
            var estiloEtiqueta = libro.createCellStyle();
            estiloEtiqueta.setFont(fuente);
            for (int i = 0; i < datos.length; i++) {
                Row fila = hoja.createRow(i);
                var etiqueta = fila.createCell(0);
                etiqueta.setCellValue(datos[i][0]);
                etiqueta.setCellStyle(estiloEtiqueta);
                fila.createCell(1).setCellValue(datos[i][1]);
            }
            hoja.autoSizeColumn(0);
            hoja.autoSizeColumn(1);
            libro.write(salida);
        }
        return archivo;
    }
}
