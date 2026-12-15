package veterinaria.reportes.core;

import java.awt.Desktop;
import java.io.File;
import veterinaria.reportes.pdf.ReporteSelectorUtil;

public class ReporteService {

    // 🌟 REGLA DEL PROFESOR: Única instancia estática y privada
    private static ReporteService instance;
    private final ReporteRegistry registry = new ReporteRegistry();

    // 🌟 Constructor privado para que nadie use "new ReporteService()" fuera de acá
    private ReporteService() {
    }

    // 🌟 Método global para obtener la instancia única
    public static synchronized ReporteService getInstance() {
        if (instance == null) {
            instance = new ReporteService();
        }
        return instance;
    }

    public File generar(ReporteTipo tipo, ReporteRequest request) throws Exception {
        // El emisor es quien genera el informe, no quien registró cada operación.
        String emisor = request.get("emisor", String.class);
        if (emisor == null || emisor.isBlank()) {
            String nombre = veterinaria.util.SesionUsuario.getInstancia().getNombreApellido();
            if (nombre != null && !nombre.isBlank()) {
                request.put("emisor", nombre.trim());
            }
        }
        // 1. Extraemos el formato solicitado por el usuario
        ReporteSelectorUtil.Formato formato = request.get("FORMATO_REPORTE", ReporteSelectorUtil.Formato.class);

        if (formato == null) {
            formato = ReporteSelectorUtil.Formato.PDF; // Por las dudas, un fallback seguro
        }

        try {
            Reporte reporte = registry.get(tipo, formato);
            File archivo = reporte.generar(request);
            if (archivo == null || !archivo.isFile() || archivo.length() == 0) {
                throw new java.io.IOException("El motor no generó un archivo válido.");
            }
            // Excel se audita al guardar la copia elegida, no al crear el temporal.
            if (formato == ReporteSelectorUtil.Formato.PDF) {
                auditar(tipo, request, "EXPORT_PDF", "Generación de PDF",
                        veterinaria.servicio.AuditoriaService.RESULT_OK, null);
            }
            return archivo;
        } catch (Exception ex) {
            auditar(tipo, request,
                    formato == ReporteSelectorUtil.Formato.XLS ? "EXPORT_EXCEL" : "EXPORT_PDF",
                    formato == ReporteSelectorUtil.Formato.XLS ? "Generación de Excel" : "Generación de PDF",
                    veterinaria.servicio.AuditoriaService.RESULT_ERROR, ex);
            throw ex;
        }
    }

    /** Se invoca una sola vez al guardar el Excel en el destino elegido. */
    public static void auditarExcel(ReporteTipo tipo, ReporteRequest request, Exception error) {
        auditar(tipo, request, "EXPORT_EXCEL", "Exportación a Excel",
                error == null ? veterinaria.servicio.AuditoriaService.RESULT_OK
                        : veterinaria.servicio.AuditoriaService.RESULT_ERROR, error);
    }

    /** Registra el envío al sistema de impresión, no la salida física del papel. */
    public static void auditarImpresion(ReporteTipo tipo, ReporteRequest request, Exception error) {
        auditar(tipo, request, "PRINT", "Envío a impresión",
                error == null ? veterinaria.servicio.AuditoriaService.RESULT_OK
                        : veterinaria.servicio.AuditoriaService.RESULT_ERROR, error);
    }

    private static void auditar(ReporteTipo tipo, ReporteRequest request, String accion,
            String operacion, String resultado, Exception error) {
        if (tipo == null) return;
        String modulo = switch (tipo) {
            case RECIBO_VENTA, VENTAS_RECIBOS, CAJA_MOVIMIENTO, CAJA_MOVIMIENTOS_LISTADO -> "Caja";
            case COMPRA_RECEPCION, COMPRA_ORDEN, COMPRA_ORDEN_LISTADO, PROVEEDOR_REGISTRO, PROVEEDOR_LISTADO -> "Proveedores";
            case CC_COBRO, CC_MOVIMIENTOS, CC_LISTA_CUENTAS -> "Cuentas corrientes";
            case LABORATORIO_INFORME -> "Laboratorio";
            case HOSPITALIZACION_REGISTRO -> "Hospitalización";
            case PROCEDIMIENTO_REGISTRO, CIRUGIAS_DIA -> "Procedimientos";
            case HISTORIAL_TURNOS, HISTORIAL_TURNOS_LISTADO -> "Peluquería";
            case USUARIO_REGISTRO, USUARIO_LISTADO -> "Usuarios";
            case MASCOTA_REGISTRO, MASCOTA_LISTADO -> "Mascotas";
            case CLIENTE_REGISTRO, CLIENTE_LISTADO -> "Clientes";
            case PRODUCTO_REGISTRO, PRODUCTO_LISTADO, STOCK_PRODUCTO_REGISTRO, STOCK_PRODUCTO_LISTADO -> "Productos";
            case VISITA_REGISTRO, VISITA_LISTADO -> "Consultas";
            case HISTORIA_CLINICA, HISTORIA_CLINICA_LISTADO, HISTORIA_EVENTO -> "Historia clínica";
            case AUDITORIA_EVENTO, AUDITORIA_LISTADO -> "Auditoría";
        };
        String nombre = switch (tipo) {
            case RECIBO_VENTA -> "Recibo de venta";
            case VENTAS_RECIBOS -> "Listado de ventas y recibos";
            case COMPRA_RECEPCION -> "Recepción de compra";
            case COMPRA_ORDEN -> "Orden de compra";
            case COMPRA_ORDEN_LISTADO -> "Listado de órdenes de compra";
            case CC_COBRO -> "Comprobante de cobro";
            case CC_MOVIMIENTOS -> "Movimientos de cuenta corriente";
            case CC_LISTA_CUENTAS -> "Listado de cuentas corrientes";
            case LABORATORIO_INFORME -> "Informe de laboratorio";
            case HOSPITALIZACION_REGISTRO -> "Registro de hospitalización";
            case PROCEDIMIENTO_REGISTRO -> "Registro de procedimiento";
            case CIRUGIAS_DIA -> "Listado diario de cirugías";
            case HISTORIAL_TURNOS -> "Historial de turnos";
            case HISTORIAL_TURNOS_LISTADO -> "Listado de turnos";
            case USUARIO_REGISTRO -> "Ficha de usuario";
            case USUARIO_LISTADO -> "Listado de usuarios";
            case MASCOTA_REGISTRO -> "Ficha de mascota";
            case MASCOTA_LISTADO -> "Listado de mascotas";
            case CLIENTE_REGISTRO -> "Ficha de cliente";
            case CLIENTE_LISTADO -> "Listado de clientes";
            case PRODUCTO_REGISTRO -> "Ficha de producto";
            case PRODUCTO_LISTADO -> "Listado de productos";
            case STOCK_PRODUCTO_REGISTRO -> "Ficha de stock";
            case STOCK_PRODUCTO_LISTADO -> "Informe de stock";
            case PROVEEDOR_REGISTRO -> "Ficha de proveedor";
            case PROVEEDOR_LISTADO -> "Listado de proveedores";
            case VISITA_REGISTRO -> "Informe de atención veterinaria";
            case VISITA_LISTADO -> "Listado de consultas";
            case HISTORIA_CLINICA -> "Historia clínica";
            case HISTORIA_CLINICA_LISTADO -> "Listado de historia clínica";
            case HISTORIA_EVENTO -> "Evento de historia clínica";
            case CAJA_MOVIMIENTO -> "Movimiento de caja";
            case CAJA_MOVIMIENTOS_LISTADO -> "Informe de movimientos de caja";
            case AUDITORIA_EVENTO -> "Evento de auditoría";
            case AUDITORIA_LISTADO -> "Listado de auditoría";
        };
        Long id = null;
        if (request != null) {
            Object valor = tipo == ReporteTipo.RECIBO_VENTA ? request.raw().get("idRecibo")
                    : tipo == ReporteTipo.CC_COBRO ? request.raw().get("idMovimiento") : null;
            if (valor instanceof Number n) id = n.longValue();
            if (tipo == ReporteTipo.AUDITORIA_EVENTO
                    && request.raw().get("auditoria") instanceof veterinaria.entidad.Auditoria a) {
                id = a.getIdAuditoria();
            }
        }
        // No incluir contenido clínico, rutas locales ni datos sensibles del informe.
        new veterinaria.servicio.AuditoriaService().registrar(accion, "Reporte", id, modulo,
                operacion + " — " + nombre + (id == null ? "" : " N.º " + id), resultado,
                null, null, error == null ? null : error.getClass().getSimpleName());
    }
}
