package veterinaria.entidad;

public enum CompraOrdenEstado {
    BORRADOR("Borrador"),
    PEND_APROBACION("Pendiente de aprobación"),
    APROBADA("Aprobada"),
    CONFIRMADA("Aprobada"),
    ENVIADA("Enviada"),
    REC_PARCIAL("Recepción parcial"),
    CERRADA("Cerrada"),
    CERRADA_PARCIAL("Cerrada — parcial"),
    ANULADA("Anulada");

    private final String etiqueta;

    CompraOrdenEstado(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public boolean admiteRecepcion() {
        return this == CONFIRMADA || this == ENVIADA || this == REC_PARCIAL;
    }

    public boolean admiteAnulacion() {
        return this == BORRADOR || this == PEND_APROBACION || this == APROBADA
                || this == CONFIRMADA || this == ENVIADA;
    }

    public CompraOrdenEstado siguienteAntesDeRecepcion() {
        return switch (this) {
            case BORRADOR -> PEND_APROBACION;
            case PEND_APROBACION -> APROBADA;
            case APROBADA, CONFIRMADA -> ENVIADA;
            default -> null;
        };
    }
}
