package veterinaria.quality;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.text.PDFTextStripper;
import veterinaria.reportes.pdf.PdfDocument;

class PdfSimbolosTest {
    @TempDir Path carpeta;

    @Test
    void permiteFlechasEnObservacionesClinicas() throws Exception {
        String original = "Evolución: observación → alta. Peso ≥ 5 kg.";
        String esperado = "Evolución: observación -> alta. Peso >= 5 kg.";
        Path archivo = carpeta.resolve("historia.pdf");
        try (PdfDocument pdf = new PdfDocument()) {
            var fuente = PDType1Font.HELVETICA;
            assertEquals(pdf.textWidth(fuente, 10, esperado),
                    pdf.textWidth(fuente, 10, original), 0.001f);
            assertEquals(esperado, String.join(" ",
                    pdf.wrapText(fuente, 10, original, 500f)));
            pdf.text(fuente, 10, 50, 700, original);
            pdf.save(archivo.toFile());
        }
        try (PDDocument documento = PDDocument.load(archivo.toFile())) {
            assertTrue(new PDFTextStripper().getText(documento).contains(esperado));
        }
    }
}
