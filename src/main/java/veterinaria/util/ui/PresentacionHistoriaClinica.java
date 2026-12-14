package veterinaria.util.ui;

import java.util.function.ToIntFunction;

/** Presentación únicamente: no altera los datos del evento ni los usados para impresión. */
public final class PresentacionHistoriaClinica {
    private PresentacionHistoriaClinica() {}
    public static String normalizar(String texto) {
        return texto == null ? "" : texto.replace(" → ", " - ").replace("→", "-");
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
