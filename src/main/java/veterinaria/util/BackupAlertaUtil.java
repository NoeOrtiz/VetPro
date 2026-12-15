package veterinaria.util;

import java.util.prefs.Preferences;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public class BackupAlertaUtil {
    private static final Preferences prefs = Preferences.userNodeForPackage(BackupAlertaUtil.class);
    private static final String PREF_ULTIMO_BACKUP = "ultimo_backup_fecha";
    private static final long DIAS_LIMITE = 30;

    /** Compatibilidad con los llamados anteriores: el aviso se consulta desde la campana. */
    public static void verificarEstadoBackup() { mensajePendiente(); }

    /** Devuelve el aviso vigente, o null si el respaldo está al día. */
    public static String mensajePendiente() {
        String fecha = prefs.get(PREF_ULTIMO_BACKUP, null);
        if (fecha == null || fecha.isBlank()) return "Todavía no se registró una copia de seguridad.";
        try {
            LocalDate ultima = LocalDate.parse(fecha);
            long dias = ChronoUnit.DAYS.between(ultima, LocalDate.now());
            if (dias >= DIAS_LIMITE) {
                return "Hace " + dias + " días que no se genera un respaldo ("
                        + ultima.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ").";
            }
            if (dias >= DIAS_LIMITE - 5) {
                return "Restan " + (DIAS_LIMITE - dias) + " días para el próximo respaldo.";
            }
            return null;
        } catch (DateTimeParseException ex) {
            return "No se pudo determinar la fecha del último respaldo.";
        }
    }

    /** Registrar únicamente después de que la copia se genere correctamente. */
    public static void registrarNuevoBackup() {
        prefs.put(PREF_ULTIMO_BACKUP, LocalDate.now().toString());
    }
}
