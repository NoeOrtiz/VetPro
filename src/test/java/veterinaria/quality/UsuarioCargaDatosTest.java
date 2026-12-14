package veterinaria.quality;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UsuarioCargaDatosTest {
    @Test void consultasDeUsuarioCarganRolYPersonaAntesDeCerrarEntityManager() throws Exception {
        String fuente = Files.readString(Path.of("src/main/java/veterinaria/persistencia/UsuarioDAO.java"));
        assertTrue(fuente.contains("SELECT u FROM Usuario u LEFT JOIN FETCH u.rol LEFT JOIN FETCH u.persona"));
        assertTrue(fuente.contains("USUARIO_CON_DATOS + \" WHERE u.nombreUsuario = :nombreUsuario\""));
        assertTrue(fuente.contains("USUARIO_CON_DATOS + \" WHERE u.idUsuario = :idUsuario\""));
        assertTrue(fuente.contains("USUARIO_CON_DATOS + \" WHERE u.email = :emailUsuario\""));
    }
}
