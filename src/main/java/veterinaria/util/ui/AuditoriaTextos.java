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
        Map.entry("VENTA","Registro de venta"),
        Map.entry("COBRO_RECIBO","Cobro de recibo"),
        Map.entry("CUENTA_CORRIENTE_COBRO","Cobro de cuenta corriente"),
        Map.entry("PAGO_DEUDA_PROVEEDOR","Pago a proveedor"),
        Map.entry("EGRESO_CAJA","Registro de gasto / egreso"),
        Map.entry("FACTURA_PROVEEDOR","Registro de factura de proveedor"),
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
            case "cajasesion", "sesioncaja", "sesion_caja" -> "Sesión de caja";
            case "cajamovimiento" -> "Movimiento de caja";
            case "compraproveedor" -> "Factura de proveedor";
            case "configuracion" -> "Configuración";
            case "hospitalizacion" -> "Hospitalización";
            case "peluqueria" -> "Peluquería";
            case "sesión de caja" -> "Sesión de caja";
            case "ordencompra", "orden_compra" -> "Orden de compra";
            default -> legible(codigo);
        };
    }
    private static final Map<String, String> NOMBRES = Map.ofEntries(
            Map.entry("FormBienvenida", "Inicio"),
            Map.entry("FormUsuario", "Gestión de usuarios"),
            Map.entry("FormCliente", "Gestión de clientes"),
            Map.entry("FormMascota", "Gestión de mascotas"),
            Map.entry("FormConsulta", "Atención de consultas"),
            Map.entry("FormHistoriaClinica", "Historia clínica"),
            Map.entry("FormGestionCuentasCorrientes", "Gestión de cuentas corrientes"),
            Map.entry("FormCuentaCorrienteMovimientos", "Movimientos de cuenta"),
            Map.entry("FormCajaRegistradora", "Movimientos de caja"),
            Map.entry("FormInformesCajaMovimientos", "Informes de caja"),
            Map.entry("FormProducto", "Gestión de productos"),
            Map.entry("FormStockProducto", "Informe de stock"),
            Map.entry("FormProveedores", "Gestión de proveedores"),
            Map.entry("FormOrdenesCompra", "Órdenes de compra"),
            Map.entry("FormRecibirPedido", "Recepción de pedidos"),
            Map.entry("FormLaboratorio", "Laboratorio — turnos y análisis"),
            Map.entry("FormHospitalizaciones", "Gestión de hospitalizaciones"),
            Map.entry("FormProcedimientos", "Procedimientos"),
            Map.entry("FormTurnosPeluqueria", "Turnos de peluquería"),
            Map.entry("FormHistorialTurnos", "Historial de turnos"),
            Map.entry("FormBackUp", "Respaldo de la base de datos"),
            Map.entry("FormAuditoria", "Auditoría"),
            Map.entry("ClassConfig", "Configuración general"),
            Map.entry("FormAccesoRestringido", "Acceso restringido"),
            Map.entry("FormLogin", "Inicio de sesión"),
            Map.entry("FormConfiguracion", "Configuración general"),
            Map.entry("FormActualizarStock", "Ajuste de stock"),
            Map.entry("FormGestionarPedidos", "Gestión de pedidos"),
            Map.entry("FormConsumos", "Consumos"));

    private static final java.util.regex.Pattern NOMBRE_TECNICO = java.util.regex.Pattern.compile("\\b(Form[A-Z]\\w*|ClassConfig)\\b");
    private static final Map<String, String> MODULOS = Map.ofEntries(
            Map.entry("UI", "Pantallas"),
            Map.entry("CAJA", "Caja"),
            Map.entry("CLIENTESERVICE", "Clientes"),
            Map.entry("MASCOTASERVICE", "Mascotas"),
            Map.entry("PRODUCTODAO", "Productos"),
            Map.entry("PROVEEDORSERVICE", "Proveedores"),
            Map.entry("RECUPERACIONCLAVESERVICE", "Usuarios"),
            Map.entry("RUBRODAO", "Productos"),
            Map.entry("USUARIOSERVICE", "Usuarios"),
            Map.entry("VISITADAO", "Consultas"));
    public static String descripcion(String texto) {
        if (texto == null || texto.isBlank()) return "Sin descripción";
        java.util.regex.Matcher m = NOMBRE_TECNICO.matcher(texto);
        StringBuilder salida = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(salida, java.util.regex.Matcher.quoteReplacement(
                    NOMBRES.getOrDefault(m.group(1), m.group(1))));
        }
        m.appendTail(salida);
        return salida.toString();
    }
    public static String modulo(String codigo) {
        if (codigo == null || codigo.isBlank()) return "Sin especificar";
        String limpio = codigo.strip();
        if ("FormLogin".equalsIgnoreCase(limpio)) return "Inicio de sesión";
        String nombre = MODULOS.get(limpio.toUpperCase(Locale.ROOT));
        if (nombre != null) return nombre;
        nombre = NOMBRES.get(limpio);
        if (nombre != null) return nombre;
        return legible(limpio.replaceFirst("^Form(?=[A-Z])", "").replaceFirst("Service$", "").replaceFirst("DAO$", ""));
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
    /** Presentación de los snapshots de JsonUtil sin alterar lo almacenado. */
    public static String datosLegibles(String datos) {
        if (datos == null || datos.isBlank()) return "—";
        if (!datos.stripLeading().startsWith("{")) return descripcion(datos);
        try {
            java.util.List<String> campos = new java.util.ArrayList<>();
            java.io.StreamTokenizer tokens = new java.io.StreamTokenizer(new java.io.StringReader(datos));
            tokens.resetSyntax();
            tokens.whitespaceChars(0, 32);
            tokens.wordChars('a', 'z');
            tokens.wordChars('A', 'Z');
            tokens.wordChars('0', '9');
            tokens.wordChars('-', '-');
            tokens.wordChars('+', '+');
            tokens.wordChars('.', '.');
            tokens.quoteChar('"');
            if (tokens.nextToken() != '{') return datos;
            leerCampos(tokens, campos, 0);
            if (tokens.nextToken() != java.io.StreamTokenizer.TT_EOF) return datos;
            return campos.isEmpty() ? "Sin datos registrados" : String.join("\n", campos);
        } catch (java.io.IOException | IllegalArgumentException ex) {
            return datos;
        }
    }
    private static void leerCampos(java.io.StreamTokenizer t, java.util.List<String> campos, int nivel)
            throws java.io.IOException {
        if (nivel > 20) throw new IllegalArgumentException("Datos anidados");
        int token = t.nextToken();
        if (token == '}') return;
        while (true) {
            if (token != '"') throw new IllegalArgumentException("Campo no reconocido");
            String clave = t.sval;
            if (t.nextToken() != ':') throw new IllegalArgumentException("Campo incompleto");
            int tipo = t.nextToken();
            if (tipo == '{') {
                leerCampos(t, campos, nivel + 1);
            } else if (tipo == '"' || tipo == java.io.StreamTokenizer.TT_WORD) {
                String valor = t.sval;
                boolean literal = tipo == java.io.StreamTokenizer.TT_WORD;
                String etiqueta = switch (clave) {
                    case "idUsuario" -> "Código de usuario";
                    case "nombreUsuario" -> "Usuario";
                    case "email" -> "Correo electrónico";
                    case "rol", "nombreRol" -> "Rol";
                    case "profesionalVeterinario" -> "Profesional veterinario";
                    case "fotoPerfil" -> "Foto de perfil";
                    case "activo" -> "Estado";
                    case "idPersona" -> "Código de persona";
                    case "idCliente" -> "Código de cliente";
                    case "idRubro" -> "Código de rubro";
                    case "idRol" -> "Código de rol";
                    case "razonSocial" -> "Razón social";
                    case "stockMinimoDefault" -> "Stock mínimo por defecto";
                    case "cuit" -> "CUIT";
                    default -> legible(clave);
                };
                if (literal && "true".equals(valor)) valor = "activo".equals(clave) ? "Activo" : "Sí";
                else if (literal && "false".equals(valor)) valor = "activo".equals(clave) ? "Inactivo" : "No";
                else if (literal && "null".equals(valor)) valor = "Sin informar";
                campos.add(etiqueta + ": " + valor);
            } else {
                throw new IllegalArgumentException("Valor no reconocido");
            }
            token = t.nextToken();
            if (token == '}') return;
            if (token != ',') throw new IllegalArgumentException("Separador no reconocido");
            token = t.nextToken();
        }
    }

    private static String legible(String valor) {
        if (valor == null || valor.isBlank()) return "Sin especificar";
        String s = valor.replace('_',' ').replaceAll("(?<=[a-záéíóú])(?=[A-Z])", " ").trim();
        if (s.equals(s.toUpperCase(Locale.ROOT))) s = s.toLowerCase(Locale.ROOT);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
