package veterinaria.reportes.xls;

import org.apache.poi.hssf.usermodel.HSSFPalette;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;

/**
 * Estilos comunes de las exportaciones a Excel, con la misma paleta que los PDF
 * (acento naranja, encabezados sombreados, divisores grises finos).
 */
public final class XlsEstilo {

    // Índices de la paleta HSSF que se redefinen con los colores de VetPRO
    private static final short NARANJA_SUAVE = IndexedColors.LIGHT_ORANGE.getIndex();
    private static final short NARANJA = IndexedColors.ORANGE.getIndex();
    private static final short NARANJA_OSCURO = IndexedColors.BROWN.getIndex();
    private static final short GRIS_LINEA = IndexedColors.GREY_25_PERCENT.getIndex();
    private static final short GRIS_TEXTO = IndexedColors.GREY_50_PERCENT.getIndex();
    private static final short TINTA = IndexedColors.GREY_80_PERCENT.getIndex();

    private XlsEstilo() {}

    private static void prepararPaleta(Workbook wb) {
        if (wb instanceof HSSFWorkbook) {
            HSSFPalette p = ((HSSFWorkbook) wb).getCustomPalette();
            p.setColorAtIndex(NARANJA_SUAVE, (byte) 0xFD, (byte) 0xF1, (byte) 0xE2);
            p.setColorAtIndex(NARANJA, (byte) 0xE8, (byte) 0x89, (byte) 0x0C);
            p.setColorAtIndex(NARANJA_OSCURO, (byte) 0x9A, (byte) 0x55, (byte) 0x00);
            p.setColorAtIndex(GRIS_LINEA, (byte) 0xDA, (byte) 0xDF, (byte) 0xE6);
            p.setColorAtIndex(GRIS_TEXTO, (byte) 0x6B, (byte) 0x72, (byte) 0x80);
            p.setColorAtIndex(TINTA, (byte) 0x1F, (byte) 0x24, (byte) 0x30);
        }
    }

    /** Encabezado de tabla: fondo naranja suave, texto en negrita y borde inferior naranja. */
    public static CellStyle encabezado(Workbook wb) {
        prepararPaleta(wb);
        Font f = wb.createFont();
        f.setBold(true);
        f.setColor(NARANJA_OSCURO);
        CellStyle s = wb.createCellStyle();
        s.setFont(f);
        s.setFillForegroundColor(NARANJA_SUAVE);
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        s.setBorderBottom(BorderStyle.MEDIUM);
        s.setBottomBorderColor(NARANJA);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        return s;
    }

    /** Celda de datos con divisor inferior gris fino. */
    public static CellStyle celda(Workbook wb) {
        prepararPaleta(wb);
        Font f = wb.createFont();
        f.setColor(TINTA);
        CellStyle s = wb.createCellStyle();
        s.setFont(f);
        s.setBorderBottom(BorderStyle.THIN);
        s.setBottomBorderColor(GRIS_LINEA);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        return s;
    }

    /** Celda de importe con separador de miles y dos decimales. */
    public static CellStyle moneda(Workbook wb) {
        CellStyle s = celda(wb);
        s.setDataFormat(wb.createDataFormat().getFormat("#,##0.00"));
        return s;
    }

    /** Título grande de hoja. */
    public static CellStyle titulo(Workbook wb) {
        prepararPaleta(wb);
        Font f = wb.createFont();
        f.setBold(true);
        f.setFontHeightInPoints((short) 14);
        f.setColor(TINTA);
        CellStyle s = wb.createCellStyle();
        s.setFont(f);
        s.setBorderBottom(BorderStyle.MEDIUM);
        s.setBottomBorderColor(NARANJA);
        return s;
    }

    /** Etiqueta de un dato (columna izquierda en fichas y resúmenes). */
    public static CellStyle etiqueta(Workbook wb) {
        prepararPaleta(wb);
        Font f = wb.createFont();
        f.setBold(true);
        f.setColor(GRIS_TEXTO);
        CellStyle s = wb.createCellStyle();
        s.setFont(f);
        s.setBorderBottom(BorderStyle.THIN);
        s.setBottomBorderColor(GRIS_LINEA);
        return s;
    }

    /**
     * Fija la fila de encabezado, agrega filtros y ajusta el ancho de las columnas.
     */
    public static void finalizarTabla(Sheet hoja, int filaEncabezado, int columnas, int ultimaFila) {
        if (columnas <= 0) {
            return;
        }
        hoja.createFreezePane(0, filaEncabezado + 1);
        if (ultimaFila > filaEncabezado) {
            hoja.setAutoFilter(new CellRangeAddress(filaEncabezado, ultimaFila, 0, columnas - 1));
        }
        for (int c = 0; c < columnas; c++) {
            hoja.autoSizeColumn(c);
            int ancho = hoja.getColumnWidth(c) + 768; // margen extra para la flecha del filtro
            hoja.setColumnWidth(c, Math.max(2800, Math.min(ancho, 18000)));
        }
    }
}
