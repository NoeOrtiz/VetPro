package veterinaria.reportes.core;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public class ReportePaths {

    private ReportePaths() {}

    public static File temporal(String nombreArchivo) throws IOException {
        File directorio = Files.createTempDirectory("vetpro-reporte-").toFile();
        directorio.deleteOnExit();
        File archivo = new File(directorio, nombreArchivo);
        archivo.deleteOnExit();
        return archivo;
    }
}
