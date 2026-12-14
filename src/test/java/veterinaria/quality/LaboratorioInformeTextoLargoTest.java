package veterinaria.quality;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import javax.persistence.Column;
import javax.persistence.Lob;
import veterinaria.entidad.Laboratorio;

class LaboratorioInformeTextoLargoTest {
    @Test void informeClinicoTieneMapeoDeTextoLargo() throws Exception {
        var campo = Laboratorio.class.getDeclaredField("diagnostico");
        assertNotNull(campo.getAnnotation(Lob.class));
        assertEquals("LONGTEXT", campo.getAnnotation(Column.class).columnDefinition());
        String informe = "Resultados e interpretación del estudio. ".repeat(40);
        Laboratorio lab = new Laboratorio();
        lab.setDiagnostico(informe);
        assertEquals(informe, lab.getDiagnostico());
    }
}
