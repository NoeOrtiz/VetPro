package veterinaria.servicio;

import javax.persistence.EntityManager;
import veterinaria.entidad.Mascota;

public final class ValidacionPaciente {
    private ValidacionPaciente() {}

    public static void noFallecido(EntityManager em, Integer id) {
        if (id == null) throw new IllegalArgumentException("Seleccione un paciente.");
        Mascota mascota = em.find(Mascota.class, id);
        if (mascota == null) throw new IllegalArgumentException("No se encontró el paciente.");
        if ("Fallecimiento".equalsIgnoreCase(java.util.Objects.toString(mascota.getMotivoBaja(), "").strip()))
            throw new IllegalStateException("El paciente figura como fallecido. Debe rectificar la baja antes de registrar una atención.");
    }
}
