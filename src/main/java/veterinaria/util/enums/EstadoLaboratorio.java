package veterinaria.util.enums;

public enum EstadoLaboratorio {

    PENDIENTE("Pendiente"),
    CONFIRMADO("Confirmado"),
    EN_EXTRACCION("En extracción"),
    PROCESADO("Procesado"),
    ENVIADO("Enviado"),
    RECIBIDO("Recibido"),
    COMPLETADO("Completado"),
    CANCELADO("Cancelado");

    private final String etiqueta;

    EstadoLaboratorio(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    /** Etiqueta de presentación; no modifica los estados persistidos. */
    public static String etiquetaVisible(String valor) {
        EstadoLaboratorio estado = fromEtiqueta(valor);
        if (estado == COMPLETADO) return "Finalizado";
        if (estado == PROCESADO) return "Muestra extraída";
        return valor == null ? "" : valor;
    }

    @Override
    public String toString() {
        return etiqueta;
    }

    public static EstadoLaboratorio fromEtiqueta(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        for (EstadoLaboratorio e : values()) {
            if (e.etiqueta.equalsIgnoreCase(v)) {
                return e;
            }
        }
        return null;
    }
}
