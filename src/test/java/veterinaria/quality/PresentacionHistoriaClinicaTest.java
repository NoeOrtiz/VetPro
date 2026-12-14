package veterinaria.quality;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import veterinaria.util.ui.PresentacionHistoriaClinica;
class PresentacionHistoriaClinicaTest {
    @Test void vistaPreviaNoModificaRegistro(){
        String original="En cirugía → En recuperación\nResultado completo";
        assertEquals("En cirugía - En recuperación...",PresentacionHistoriaClinica.abreviar(original,80,String::length));
        assertEquals("En cirugía → En recuperación\nResultado completo",original);
        assertEquals("12345...",PresentacionHistoriaClinica.abreviar("123456789",8,String::length));
        assertEquals("",PresentacionHistoriaClinica.abreviar("Texto",2,String::length));
        assertEquals("Breve",PresentacionHistoriaClinica.abreviar("Breve",20,String::length));
    }
}
