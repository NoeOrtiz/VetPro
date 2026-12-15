package veterinaria.util;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RestauracionBackupServiceTest {
    @TempDir Path tmp;
    @Test void destinoNuevoSinComodines(){
        String a=RestauracionBackupService.nuevoNombre(),b=RestauracionBackupService.nuevoNombre();
        assertTrue(a.matches("vetprorestore[0-9a-f]{24}"));
        assertNotEquals(a,b);
    }
    @Test void reconoceRespaldoYRechazaArchivosInvalidos()throws Exception{
        Path sql=Files.writeString(tmp.resolve("copia.sql"),"-- MariaDB dump\nCREATE TABLE prueba (id INT);");
        assertDoesNotThrow(()->BackupUtil.validarArchivoRespaldo(sql));
        Path otro=Files.writeString(tmp.resolve("otro.sql"),"SELECT 1;");
        assertThrows(java.io.IOException.class,()->BackupUtil.validarArchivoRespaldo(otro));
        Path vacio=Files.createFile(tmp.resolve("vacio.sql"));
        assertThrows(java.io.IOException.class,()->BackupUtil.validarArchivoRespaldo(vacio));
    }
}
