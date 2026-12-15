package veterinaria.util.ui;

import java.util.Locale;
import java.util.Map;
import veterinaria.entidad.Auditoria;

/** Rótulos de presentación: no modifica los códigos ni los registros históricos. */
public final class AuditoriaTextos {
    private AuditoriaTextos() {}
    private static final Map<String,String> ACCIONES = Map.ofEntries(
        Map.entry("MODIFICAR_LIMITE_CC","Modificación del límite de crédito"),
        Map.entry("DESACTIVAR_CC","Desactivación de cuenta corriente"),
        Map.entry("REACTIVAR_CC","Reactivación de cuenta corriente"),
        Map.entry("INGRESO_DERIVACION","Ingreso por derivación"),
        Map.entry("INGRESO_URGENTE","Ingreso urgente"),
        Map.entry("CANCELAR","Cancelación"),
        Map.entry("REGISTRAR_INGRESO","Registro de ingreso"),
        Map.entry("ALTA_MEDICA","Alta médica"),
        Map.entry("CAMBIAR_ESTADO","Cambio de estado"),
        Map.entry("COMPLETAR_INFORME","Finalización de informe"),
        Map.entry("DERIVAR","Derivación"),
        Map.entry("APERTURA_CAJA","Apertura de caja"),
        Map.entry("CIERRE_CAJA","Cierre de caja"),
        Map.entry("DESACTIVAR","Desactivación"),
        Map.entry("REACTIVAR","Reactivación"),
        Map.entry("LOGIN","Inicio de sesión"), Map.entry("LOGIN_FAIL","Inicio de sesión fallido"),
        Map.entry("LOGOUT","Cierre de sesión"), Map.entry("CREATE","Creación"),
        Map.entry("UPDATE","Modificación"), Map.entry("DELETE","Eliminación"),
        Map.entry("PRINT","Impresión"), Map.entry("ACCESS","Acceso"),
        Map.entry("ACCESS_DENIED","Acceso denegado"), Map.entry("EXPORT_PDF","Exportación a PDF"),
        Map.entry("EXPORT_EXCEL","Exportación a Excel"), Map.entry("PASSWORD_RESET","Restablecimiento de contraseña"),
        Map.entry("PASSWORD_RESET_FAIL","Restablecimiento de contraseña fallido"),
        Map.entry("PASSWORD_RESET_REQUEST","Solicitud de restablecimiento de contraseña"),
        Map.entry("RESTORE_BACKUP","Restauración de respaldo"), Map.entry("RESTORE_DENIED","Restauración de respaldo denegada"),
        Map.entry("BACKUP","Creación de respaldo"), Map.entry("CREATE_BACKUP","Creación de respaldo"),
        Map.entry("BACKUP_FAIL","Error de respaldo"), Map.entry("RESTORE_FAIL","Error de restauración"),
        Map.entry("DEACTIVATE","Desactivación"), Map.entry("REACTIVATE","Reactivación"),
        Map.entry("ACTIVATE","Activación"), Map.entry("OPEN_CASH","Apertura de caja"),
        Map.entry("CLOSE_CASH","Cierre de caja"), Map.entry("CANCEL","Cancelación"),
        Map.entry("APPROVE","Aprobación"), Map.entry("REJECT","Rechazo"),
        Map.entry("REFUND","Devolución"), Map.entry("PAYMENT","Pago"),
        Map.entry("CHANGE_PASSWORD","Cambio de contraseña"), Map.entry("LOCK","Bloqueo"),
        Map.entry("UNLOCK","Desbloqueo"), Map.entry("READ","Consulta"),
        Map.entry("DISCHARGE","Alta médica"), Map.entry("ADMISSION","Ingreso"),
        Map.entry("STOCK_ADJUSTMENT","Ajuste de stock"), Map.entry("EXPORT","Exportación")
    );
    public static java.util.Set<String> accionesConocidas() { return ACCIONES.keySet(); }
    public static String accion(String codigo) {
        if (codigo == null || codigo.isBlank()) return "Sin especificar";
        return ACCIONES.getOrDefault(codigo.toUpperCase(Locale.ROOT), legible(codigo));
    }
    public static String entidad(String codigo) {
        if (codigo == null || codigo.isBlank()) return "Sin especificar";
        return switch(codigo.toLowerCase(Locale.ROOT)) {
            case "auditoria" -> "Auditoría";
            case "cuentacorriente", "cuenta_corriente" -> "Cuenta corriente";
            case "sesioncaja", "sesion_caja" -> "Sesión de caja";
            case "configuracion" -> "Configuración";
            case "hospitalizacion" -> "Hospitalización";
            case "peluqueria" -> "Peluquería";
            case "sesión de caja" -> "Sesión de caja";
            case "ordencompra", "orden_compra" -> "Orden de compra";
            default -> legible(codigo);
        };
    }
    public static String modulo(String codigo) {
        if (codigo == null || codigo.isBlank()) return "Sin especificar";
        if ("FormLogin".equalsIgnoreCase(codigo)) return "Inicio de sesión";
        if ("FormAuditoria".equalsIgnoreCase(codigo)) return "Auditoría";
        return legible(codigo.replaceFirst("^Form(?=[A-Z])", "").replaceFirst("Service$", "").replaceFirst("DAO$", ""));
    }
    public static String resultado(String codigo) {
        if ("OK".equalsIgnoreCase(codigo)) return "Correcto";
        if ("ERROR".equalsIgnoreCase(codigo)) return "Error";
        return legible(codigo);
    }
    public static String usuario(Auditoria evento) {
        if (evento.getUsuario() != null) return evento.getUsuario().getNombreUsuario();
        String descripcion = evento.getDescripcion();
        if ("LOGIN_FAIL".equalsIgnoreCase(evento.getAccion()) && descripcion != null) {
            int inicio = descripcion.indexOf("usuario=");
            if (inicio >= 0) {
                String ingresado = descripcion.substring(inicio + 8).trim();
                if (!ingresado.isEmpty() && !"null".equalsIgnoreCase(ingresado)) return ingresado + " (no registrado)";
            }
            return "Usuario no registrado";
        }
        return "Sin usuario autenticado";
    }
    private static String legible(String valor) {
        if (valor == null || valor.isBlank()) return "Sin especificar";
        String s = valor.replace('_',' ').replaceAll("(?<=[a-záéíóú])(?=[A-Z])", " ").trim();
        if (s.equals(s.toUpperCase(Locale.ROOT))) s = s.toLowerCase(Locale.ROOT);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
