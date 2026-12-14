package veterinaria.quality;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import veterinaria.util.ui.PresentacionHistoriaClinica;

class FechaMovimientoHistoriaClinicaTest {
    @Test void distingueEncabezadosDeNotas(){
        var movimiento=PresentacionHistoriaClinica.separarFechaMovimiento("14/12/2026 19:41:54 | En cirugía → En recuperación");
        assertNotNull(movimiento);
        assertEquals("14/12/2026 19:41:54",movimiento.fecha());
        assertEquals("En cirugía - En recuperación",movimiento.estado());
        assertNotNull(PresentacionHistoriaClinica.separarFechaMovimiento("14/12/2026 20:26"));
        assertNull(PresentacionHistoriaClinica.separarFechaMovimiento("Control el 14/12/2026 20:26"));
        assertNull(PresentacionHistoriaClinica.separarFechaMovimiento("14/12/2026 20:26 realizar control"));
    }
}
