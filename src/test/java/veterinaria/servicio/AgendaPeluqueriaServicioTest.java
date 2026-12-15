package veterinaria.servicio;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AgendaPeluqueriaServicioTest {
    @Test void horariosConsecutivosNoSeSuperponen(){
        assertFalse(AgendaPeluqueriaService.solapan(LocalTime.of(9,0),LocalTime.of(10,0),LocalTime.of(10,0),LocalTime.of(11,0)));
        assertTrue(AgendaPeluqueriaService.solapan(LocalTime.of(9,0),LocalTime.of(10,0),LocalTime.of(9,30),LocalTime.of(10,30)));
    }

    @org.junit.jupiter.api.Test
    void rechazaHorariosPasadosAunqueSeaElDiaActual(){
        var ahora=java.time.LocalDateTime.of(2026,12,14,22,23);
        org.junit.jupiter.api.Assertions.assertFalse(AgendaPeluqueriaService.horarioVigente(ahora.toLocalDate(),java.time.LocalTime.of(19,0),ahora));
        org.junit.jupiter.api.Assertions.assertFalse(AgendaPeluqueriaService.horarioVigente(ahora.toLocalDate().minusDays(1),java.time.LocalTime.of(23,0),ahora));
        org.junit.jupiter.api.Assertions.assertTrue(AgendaPeluqueriaService.horarioVigente(ahora.toLocalDate().plusDays(1),java.time.LocalTime.of(9,0),ahora));
    }
}
