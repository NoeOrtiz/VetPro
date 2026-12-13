package veterinaria.reportes;

import java.awt.Color;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.swing.JTable;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.impl.ClienteListadoPdfReporte;
import veterinaria.reportes.impl.HistoriaClinicaListadoPdfReporte;
import veterinaria.reportes.pdf.PdfStyle;

/** Pruebas de impresión PDF sin acceso a MySQL ni datos de usuarios reales. */
class EsteticaPdfSobriaTest {
    @Test
    void paletaVerdeSinNaranja() {
        assertEquals(new Color(0x42, 0x7D, 0x4B), PdfStyle.ACCENT);
        assertEquals(new Color(0x24, 0x57, 0x34), PdfStyle.ACCENT_DARK);
        assertNotEquals(new Color(0xE8, 0x89, 0x0C), PdfStyle.ACCENT);
    }

    @Test
    void listadoClientesSeGeneraConDatosOriginales() throws Exception {
        Object[][] datos = new Object[][] {
            {false, 1, "Cliente", "Demostración", "30000001",
             "Calle de pruebas 1234 y esquina de las Flores",
             "demo.qa@example.test", "03764000000", "Veterinaria de prueba",
             "20-30000001-0", "ACTIVO", "21/11/2026"},
            {false, 2, "Segundo", "Ejemplo", "30000002",
             "Avenida extensa 999", "segunda.qa@example.test",
             "03764000001", "Comercio de prueba", "20-30000002-1",
             "INACTIVO", "20/11/2026"}
        };
        String[] columnas = {"Seleccionar","ID","Nombre","Apellido","DNI",
            "Dirección","Email","Teléfono","Razón Social","CUIT","Estado","Alta"};
        JTable table = new JTable(datos, columnas);
        ReporteRequest request = new ReporteRequest()
            .put("tabla", table).put("estadoFiltro", "TODOS").put("emisor", "QA VetPRO");
        File generated = new ClienteListadoPdfReporte().generar(request);
        try (PDDocument pdf = PDDocument.load(generated)) {
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("30.000.001"));
            assertTrue(texto.contains("20-30000001-0"));
        }
        validarYGuardarMuestra(generated, "clientes-demo.pdf", "LISTADO DE CLIENTES");
    }

    @Test
    void historiaClinicaSeGeneraConDatosClinicosOriginales() throws Exception {
        Object[][] datos = new Object[][] {
            {false, 1, "21/11/2026 10:00", "VISITA", "Veterinaria de prueba",
             "Consulta de control", "Diagnóstico: Control; tratamiento: seguimiento."},
            {false, 2, "20/11/2026 16:20", "LABORATORIO", "QA VetPRO",
             "Análisis de laboratorio", "Resultados revisados."}
        };
        String[] columnas = {"Seleccionar","ID","Fecha","Tipo","Profesional","Resumen","Observaciones"};
        JTable table = new JTable(datos, columnas);
        ReporteRequest request = new ReporteRequest()
            .put("tabla", table).put("emisor", "QA VetPRO");
        File generated = new HistoriaClinicaListadoPdfReporte().generar(request);
        validarYGuardarMuestra(generated, "historia-clinica-demo.pdf", "ATENCIONES");
    }

    private static void validarYGuardarMuestra(File generated, String name,
            String titulo) throws Exception {
        assertTrue(generated.exists(), "El reporte PDF debe existir");
        Path directorioTemporal = Path.of(System.getProperty("java.io.tmpdir")).toRealPath();
        assertTrue(generated.toPath().toRealPath().startsWith(directorioTemporal),
                "El PDF de vista previa debe generarse en el directorio temporal");
        try (PDDocument pdf = PDDocument.load(generated)) {
            assertTrue(pdf.getNumberOfPages() > 0);
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains(titulo), "El PDF debe conservar su título y texto");
            assertTrue(texto.contains("VetPRO"), "La marca debe estar en el PDF");
        }
        Path destino = Path.of("target", "pdf-preview", name);
        Files.createDirectories(destino.getParent());
        Files.copy(generated.toPath(), destino, StandardCopyOption.REPLACE_EXISTING);
        Files.deleteIfExists(generated.toPath());
    }
}
