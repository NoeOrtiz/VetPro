package veterinaria.util.enums;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static veterinaria.util.enums.EstadoProcedimiento.*;
class EstadoProcedimientoTransicionTest {
    @Test void circuitoQuirurgico(){
        assertTrue(PENDIENTE.permiteTransicion(EN_PREPARACION,true));
        assertTrue(EN_PREPARACION.permiteTransicion(EN_PROCEDIMIENTO_QUIRURGICO,true));
        assertTrue(EN_PROCEDIMIENTO_QUIRURGICO.permiteTransicion(EN_RECUPERACION_POSTQUIRURGICA,true));
        assertTrue(EN_RECUPERACION_POSTQUIRURGICA.permiteTransicion(DADO_DE_ALTA,true));
        assertFalse(PENDIENTE.permiteTransicion(DADO_DE_ALTA,true));
        assertFalse(EN_PROCEDIMIENTO_QUIRURGICO.permiteTransicion(CANCELADO,true));
        assertFalse(DADO_DE_ALTA.permiteTransicion(PENDIENTE,true));
    }
    @Test void ambulatorioYCancelacion(){
        assertTrue(EN_PREPARACION.permiteTransicion(DADO_DE_ALTA,false));
        assertFalse(EN_PREPARACION.permiteTransicion(EN_PROCEDIMIENTO_QUIRURGICO,false));
        assertTrue(PENDIENTE.permiteTransicion(CANCELADO,true));
        assertFalse(CANCELADO.permiteTransicion(EN_PREPARACION,true));
    }
}
