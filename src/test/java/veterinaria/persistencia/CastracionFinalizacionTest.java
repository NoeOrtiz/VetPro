package veterinaria.persistencia;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static veterinaria.util.enums.EstadoProcedimiento.*;
class CastracionFinalizacionTest {
    @Test void soloCastracionFinalizada(){
        assertTrue(ProcedimientoDAO.esFinalizacionCastracion("Castración",EN_PROCEDIMIENTO_QUIRURGICO,EN_RECUPERACION_POSTQUIRURGICA));
        assertFalse(ProcedimientoDAO.esFinalizacionCastracion("Castración",PENDIENTE,EN_PREPARACION));
        assertFalse(ProcedimientoDAO.esFinalizacionCastracion("Castración",EN_PREPARACION,EN_PROCEDIMIENTO_QUIRURGICO));
        assertFalse(ProcedimientoDAO.esFinalizacionCastracion("Castración",EN_RECUPERACION_POSTQUIRURGICA,DADO_DE_ALTA));
        assertFalse(ProcedimientoDAO.esFinalizacionCastracion("Castración",PENDIENTE,CANCELADO));
        assertFalse(ProcedimientoDAO.esFinalizacionCastracion("Extracción dental",EN_PROCEDIMIENTO_QUIRURGICO,EN_RECUPERACION_POSTQUIRURGICA));
    }
}
