
package veterinaria.util.enums;

public enum EstadoProcedimiento {

    SELECCIONAR_ESTADO("Seleccionar Estado"),
    PENDIENTE("Pendiente"),
    EN_PREPARACION("En Preparación"),
    EN_PROCEDIMIENTO_QUIRURGICO("En Procedimiento Quirúrgico"),
    EN_RECUPERACION_POSTQUIRURGICA("En Recuperación Postquirúrgica"),
    DADO_DE_ALTA("Dado de Alta"),
    CANCELADO("Cancelado");

    private final String etiqueta;

    EstadoProcedimiento(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }

    /** Transiciones explícitas; la edición de programación no cambia estados. */
    public boolean permiteTransicion(EstadoProcedimiento destino, boolean quirurgico) {
        if(destino==null) return false;
        return switch(this) {
            case PENDIENTE -> destino==EN_PREPARACION || destino==CANCELADO;
            case EN_PREPARACION -> destino==CANCELADO || destino==(quirurgico?EN_PROCEDIMIENTO_QUIRURGICO:DADO_DE_ALTA);
            case EN_PROCEDIMIENTO_QUIRURGICO -> quirurgico && destino==EN_RECUPERACION_POSTQUIRURGICA;
            case EN_RECUPERACION_POSTQUIRURGICA -> quirurgico && destino==DADO_DE_ALTA;
            default -> false;
        };
    }
    public String etiquetaBreve() {
        return switch(this) {
            case EN_PREPARACION -> "En preparación";
            case EN_PROCEDIMIENTO_QUIRURGICO -> "En cirugía";
            case EN_RECUPERACION_POSTQUIRURGICA -> "En recuperación";
            case DADO_DE_ALTA -> "Dado de alta";
            default -> etiqueta;
        };
    }
    public static EstadoProcedimiento fromEtiqueta(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        for (EstadoProcedimiento e : values()) {
            if (e.etiqueta.equalsIgnoreCase(v)) {
                return e;
            }
        }
        if ("Procedimiento Cancelado".equalsIgnoreCase(v)) {
            return CANCELADO;
        }
        return null;
    }
}
