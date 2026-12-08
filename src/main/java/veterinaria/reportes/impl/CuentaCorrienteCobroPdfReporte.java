package veterinaria.reportes.impl;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import veterinaria.entidad.Cliente;
import veterinaria.entidad.CuentaCorriente;
import veterinaria.entidad.CuentaCorrienteMovimiento;
import veterinaria.persistencia.CuentaCorrienteMovimientoDAO;
import veterinaria.reportes.core.ReportePaths;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;

public class CuentaCorrienteCobroPdfReporte extends AbstractPdfReporte {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TS_LOCAL = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final CuentaCorrienteMovimientoDAO movimientoDAO = new CuentaCorrienteMovimientoDAO();

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.CC_COBRO;
    }

    @Override
    protected String titulo() {
        return "COMPROBANTE DE COBRO";
    }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        Integer idMovimiento = resolveIdMovimiento(request);
        if (idMovimiento == null || idMovimiento <= 0) {
            throw new Exception("No se proporcionó un idMovimiento válido.");
        }
    }

    @Override
    protected File buildOutputFile(ReporteRequest request) throws java.io.IOException {
        Integer idMovimiento = resolveIdMovimiento(request);
        if (idMovimiento == null || idMovimiento <= 0) {
            return ReportePaths.temporal("CC_COBRO_" + LocalDateTime.now().format(TS_LOCAL) + ".pdf");
        }
        return ReportePaths.temporal("Comprobante_Cobro_CC_" + idMovimiento + ".pdf");
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        CuentaCorrienteMovimiento mov = getMovimiento(request);
        CuentaCorriente cc = mov.getCuentaCorriente();
        Cliente cli = cc != null ? cc.getCliente() : null;

        UsuarioPdfPresentacion.seccionDestacada(pdf, "Cuenta corriente");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Cliente", cli == null ? "" : nombreCliente(cli)},
            {"Cuenta N.º", cc == null ? "" : safe(cc.getIdCuentaCorriente())}
        }, 2);

        UsuarioPdfPresentacion.seccionDestacada(pdf, "Movimiento");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Movimiento N.º", safe(mov.getIdMovimiento())},
            {"Fecha del pago", mov.getFechaMovimiento() == null ? "" : mov.getFechaMovimiento().format(FECHA)}
        }, 2);

        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Concepto", safe(mov.getDescripcion())}
        }, 1);

        String monto = CuentaCorrienteListadoPdfReporte.importe(mov.getMonto());
        String[][] importes;
        if (mov.getSaldoResultante() != null) {
            importes = new String[][]{{"Importe pagado", monto},
                {"Saldo después del pago", CuentaCorrienteListadoPdfReporte.importe(mov.getSaldoResultante())}};
        } else if (cc != null && cc.getSaldoActual() != null) {
            importes = new String[][]{{"Importe pagado", monto},
                {"Saldo actual", CuentaCorrienteListadoPdfReporte.importe(cc.getSaldoActual())}};
        } else {
            importes = new String[][]{{"Importe pagado", monto}};
        }
        UsuarioPdfPresentacion.importesDestacados(pdf, "Importes del cobro", importes);
    }

    private CuentaCorrienteMovimiento getMovimiento(ReporteRequest request) throws Exception {
        CuentaCorrienteMovimiento mov = request.get("movimiento", CuentaCorrienteMovimiento.class);
        if (mov != null) {
            return mov;
        }

        Integer idMovimiento = resolveIdMovimiento(request);
        if (idMovimiento == null) {
            throw new Exception("No se encontró el idMovimiento para generar el comprobante.");
        }

        mov = movimientoDAO.buscarPorId(idMovimiento);
        if (mov == null) {
            throw new Exception("No se encontró el movimiento id=" + idMovimiento);
        }
        request.put("movimiento", mov);
        return mov;
    }

    private Integer resolveIdMovimiento(ReporteRequest request) {
        Object value = request.raw().get("idMovimiento");
        if (value instanceof Integer) {
            return (Integer) value;
        }
        if (value instanceof Long) {
            return ((Long) value).intValue();
        }
        if (value instanceof String && !((String) value).isBlank()) {
            try {
                return Integer.parseInt(((String) value).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        CuentaCorrienteMovimiento mov = request.get("movimiento", CuentaCorrienteMovimiento.class);
        return mov != null ? mov.getIdMovimiento() : null;
    }

    private static String nombreCliente(Cliente cli) {
        if (cli == null || cli.getPersona() == null) {
            return "";
        }
        return (safe(cli.getPersona().getNombre()) + " " + safe(cli.getPersona().getApellido())).trim();
    }

    private static String safe(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

}
