package veterinaria.servicio;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;

import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteService;
import veterinaria.reportes.core.ReporteTipo;

public class ComprobantePdfService {


    public enum HistorialTurnosModo {
        COMPACTO,
        DETALLADO
    }

    public File generarReciboVentaPdf(long idRecibo) throws IOException {
        return generarDelegado(ReporteTipo.RECIBO_VENTA,
                new ReporteRequest().put("idRecibo", idRecibo));
    }

    public File generarComprobanteCobroCuentaCorrientePdf(int idMovimiento) throws IOException {
        try {
            return veterinaria.reportes.core.ReporteService.getInstance().generar(ReporteTipo.CC_COBRO,
                    new ReporteRequest().put("idMovimiento", idMovimiento));
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException(ex.getMessage(), ex);
        }
    }

    public File generarHistorialTurnosPdf(
            javax.swing.JTable table,
            java.util.Map<String, String> params,
            HistorialTurnosModo modo
    ) throws IOException {

        ReporteTipo tipo = (modo == HistorialTurnosModo.COMPACTO)
                ? ReporteTipo.HISTORIAL_TURNOS_LISTADO
                : ReporteTipo.HISTORIAL_TURNOS;

        ReporteRequest request = new ReporteRequest().put("tabla", table);
        if (params != null) {
            request.put("params", params)
                    .put("pTitulo", params.get("pTitulo"))
                    .put("pUsuario", params.get("pUsuario"))
                    .put("pRol", params.get("pRol"))
                    .put("pFechaEmision", params.get("pFechaEmision"))
                    .put("pFiltros", params.get("pFiltros"))
                    .put("pTotalRegistros", params.get("pTotalRegistros"))
                    .put("filtros", params.get("pFiltros"));
        }

        return generarDelegado(tipo, request);
    }

    private File generarDelegado(ReporteTipo tipo, ReporteRequest request) throws IOException {
        try {
            return ReporteService.getInstance().generar(tipo, request);

        } catch (Exception e) {
            if (e instanceof IOException) {
                throw (IOException) e;
            }
            throw new IOException(e.getMessage(), e);
        }
    }

    public void abrirArchivo(File f) throws IOException {
        if (f == null) {
            return;
        }
        veterinaria.reportes.pdf.ReporteEjecutor.abrirVistaPreviaPdf(f);
    }

    public void imprimirArchivo(File f) throws IOException {
        if (f == null) {
            return;
        }
        imprimirArchivo(f, ReporteTipo.RECIBO_VENTA, new ReporteRequest());
    }

    public void imprimirArchivo(File f, ReporteTipo tipo, ReporteRequest request) throws IOException {
        if (f == null) return;
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.PRINT)) {
                throw new IOException("No hay un servicio de impresión disponible.");
            }
            Desktop.getDesktop().print(f);
        } catch (IOException | RuntimeException ex) {
            ReporteService.auditarImpresion(tipo, request, ex);
            if (ex instanceof IOException io) throw io;
            throw new IOException("No se pudo enviar el comprobante a impresión.", ex);
        }
        ReporteService.auditarImpresion(tipo, request, null);
    }
}
