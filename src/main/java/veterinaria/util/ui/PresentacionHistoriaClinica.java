package veterinaria.util.ui;

import java.util.function.ToIntFunction;

/** Presentación únicamente: no altera los datos del evento ni los usados para impresión. */
public final class PresentacionHistoriaClinica {
    private PresentacionHistoriaClinica() {}
    public static String normalizar(String texto) {
        return texto == null ? "" : texto.replace(" → ", " - ").replace("→", "-");
    }
    private static final java.util.regex.Pattern FECHA_MOVIMIENTO=java.util.regex.Pattern.compile(
        "^(\\d{2}/\\d{2}/\\d{4}\\s+\\d{2}:\\d{2}(?::\\d{2})?)\\s*(?:\\|\\s*(.*))?$");
    public record FechaMovimiento(String fecha,String estado) {}
    /** Solo reconoce encabezados completos de movimientos; deja intactas las notas clínicas. */
    public static FechaMovimiento separarFechaMovimiento(String linea){
        if(linea==null)return null;
        var m=FECHA_MOVIMIENTO.matcher(normalizar(linea).strip());
        return m.matches()?new FechaMovimiento(m.group(1),m.group(2)==null?"":m.group(2).strip()):null;
    }
    public static String abreviar(String texto, int ancho, ToIntFunction<String> medir) {
        String normal = normalizar(texto).strip();
        if (normal.isEmpty() || ancho <= 0) return "";
        String primera = normal.lines().findFirst().orElse("").strip();
        boolean mas = !primera.equals(normal);
        if (!mas && medir.applyAsInt(primera) <= ancho) return primera;
        String puntos = "...";
        if (medir.applyAsInt(puntos) > ancho) return "";
        int fin = primera.length();
        while (fin > 0 && medir.applyAsInt(primera.substring(0, fin).stripTrailing() + puntos) > ancho) {
            fin = primera.offsetByCodePoints(fin, -1);
        }
        return primera.substring(0, fin).stripTrailing() + puntos;
    }
}
