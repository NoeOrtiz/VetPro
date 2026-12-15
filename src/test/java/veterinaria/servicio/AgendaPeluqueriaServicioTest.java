package veterinaria.servicio;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AgendaPeluqueriaServicioTest {
    @Test void horariosConsecutivosNoSeSuperponen(){
        assertFalse(AgendaPeluqueriaService.solapan(LocalTime.of(9,0),LocalTime.of(10,0),LocalTime.of(10,0),LocalTime.of(11,0)));
        assertTrue(AgendaPeluqueriaService.solapan(LocalTime.of(9,0),LocalTime.of(10,0),LocalTime.of(9,30),LocalTime.of(10,30)));
    }
}
