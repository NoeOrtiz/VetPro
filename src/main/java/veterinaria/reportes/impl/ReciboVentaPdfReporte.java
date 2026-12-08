package veterinaria.reportes.impl;

import java.io.File;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import veterinaria.entidad.Cliente;
import veterinaria.entidad.Recibo;
import veterinaria.entidad.ReciboMetodoPago;
import veterinaria.entidad.ReciboProductos;
import veterinaria.persistencia.ReciboDAO;
import veterinaria.reportes.core.ReportePaths;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

public class ReciboVentaPdfReporte extends AbstractPdfReporte {

    private static final DecimalFormat MONEDA = new DecimalFormat("#,##0.00", new DecimalFormatSymbols(new Locale("es", "AR")));
    private static final SimpleDateFormat FECHA_HORA = new SimpleDateFormat("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter TS_LOCAL = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private static final Pattern ENTREGA_EFECTIVO = Pattern.compile(
            "^Recibido[:\\s]+\\$\\s*([\\d.]+,\\d{2})\\s*[·—–-]\\s*Vuelto[:\\s]+\\$\\s*([\\d.]+,\\d{2})(?:\\s|$)",
            Pattern.CASE_INSENSITIVE);

    private final ReciboDAO reciboDAO = new ReciboDAO();

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.RECIBO_VENTA;
    }

    @Override
    protected String titulo() {
        return "COMPROBANTE DE VENTA";
    }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        Long idRecibo = resolveIdRecibo(request);
        if (idRecibo == null || idRecibo <= 0) {
            throw new Exception("No se proporcionó un idRecibo válido.");
        }
    }

    @Override
    protected File buildOutputFile(ReporteRequest request) throws java.io.IOException {
        Long idRecibo = resolveIdRecibo(request);
        if (idRecibo == null || idRecibo <= 0) {
            return ReportePaths.temporal("RECIBO_VENTA_" + LocalDateTime.now().format(TS_LOCAL) + ".pdf");
        }
        String nroVisual = "RC-" + String.format("%06d", idRecibo);
        return ReportePaths.temporal("Recibo_Venta_" + nroVisual + ".pdf");
    }

    @Override
    protected void renderHeader(PdfDocument pdf, ReporteRequest request) throws Exception {
        Recibo recibo = getRecibo(request);
        if (recibo.getUsuario() != null) {
            String emisor = recibo.getUsuario().getNombreUsuario();
            if (recibo.getUsuario().getPersona() != null) {
                String nombre = (safe(recibo.getUsuario().getPersona().getNombre()) + " "
                        + safe(recibo.getUsuario().getPersona().getApellido())).trim();
                if (!nombre.isEmpty()) emisor = nombre;
            }
            request.put("emisor", emisor);
        }
        super.renderHeader(pdf, request);
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        Recibo recibo = getRecibo(request);
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Comprobante", nroVisual(recibo)},
            {"Fecha", recibo.getFecha() == null ? "" : FECHA_HORA.format(recibo.getFecha())},
            {"Cliente", clienteTexto(recibo.getCliente())}
        }, 3);

        List<String[]> filas = new ArrayList<>();
        BigDecimal totalProductos = BigDecimal.ZERO;
        List<ReciboProductos> productos = recibo.getProductos();
        if (productos != null) {
            for (ReciboProductos rp : productos) {
                String codigo = rp.getProducto() == null ? "" : safe(rp.getProducto().getCodigo());
                String nombre = rp.getProducto() == null ? "" : safe(rp.getProducto().getNombre() != null
                        ? rp.getProducto().getNombre() : rp.getProducto().getDescripcion());
                BigDecimal cantidad = bd(rp.getCantidad());
                BigDecimal bruto = bd(rp.getPrecioUnitario()).add(bd(rp.getGananciaUnitario()));
                BigDecimal iva = bd(rp.getIvaUnitario());
                BigDecimal totalLinea = rp.getTotalCantidad() == null
                        ? bruto.add(iva).multiply(cantidad) : bd(rp.getTotalCantidad());
                totalProductos = totalProductos.add(totalLinea);
                filas.add(new String[]{codigo, nombre, MONEDA.format(cantidad), moneda(bruto),
                    moneda(iva), moneda(totalLinea)});
            }
        }
        UsuarioPdfPresentacion.seccionDestacada(pdf, "Detalle de productos");
        UsuarioPdfPresentacion.tabla(pdf,
                new String[]{"Código", "Producto", "Cant.", "P. bruto", "IVA", "Total"},
                new float[]{11, 32, 9, 16, 15, 17}, filas, () -> renderHeader(pdf, request));

        BigDecimal totalVenta = recibo.getTotalRecibo() == null ? totalProductos : recibo.getTotalRecibo();
        BigDecimal ajuste = totalProductos.subtract(totalVenta);
        UsuarioPdfPresentacion.seccionDestacada(pdf, "Métodos de pago");
        if (ajuste.signum() != 0) {
            boolean descuento = ajuste.signum() > 0;
            lineaPago(pdf, descuento ? "Descuento por medio de pago" : "Recargo por medio de pago",
                    (descuento ? "- " : "+ ") + moneda(ajuste.abs()));
        }

        BigDecimal totalPagado = BigDecimal.ZERO;
        List<ReciboMetodoPago> pagos = recibo.getMetodosPago();
        if (pagos != null) {
            for (ReciboMetodoPago pago : pagos) {
                String medio = pago.getMetodoPago() == null ? "N/D" : safe(pago.getMetodoPago().getNombre());
                BigDecimal monto = bd(pago.getMonto());
                totalPagado = totalPagado.add(monto);
                lineaPago(pdf, medio, moneda(monto));
                if ("Efectivo".equalsIgnoreCase(medio) || "Pago efectivo".equalsIgnoreCase(medio)) {
                    mostrarEntregaEfectivo(pdf, pago.getReferencia(), monto);
                }
            }
        }
        BigDecimal financiado = totalVenta.subtract(totalPagado);
        if (financiado.signum() > 0) {
            lineaPago(pdf, "Cuenta corriente (saldo financiado)", moneda(financiado));
        }

        pdf.down(8f);
        UsuarioPdfPresentacion.importesDestacados(pdf, "Resumen de la compra",
                new String[][]{{"Total de la compra", moneda(totalVenta)}});
        pdf.ensureSpace(100f);
        pdf.down(10f);

        String firma = "Dra. Carolina Paola Boede";
        float anchoFirma = pdf.textWidth(PDType1Font.HELVETICA_BOLD, 10, firma);
        pdf.text(PDType1Font.HELVETICA_BOLD, 10, (pdf.getPageW() - anchoFirma) / 2, pdf.getY(), firma);
        pdf.down(12f);

        String cargo = "Médica Veterinaria";
        float anchoCargo = pdf.textWidth(PDType1Font.HELVETICA, 9, cargo);
        pdf.text(PDType1Font.HELVETICA, 9, (pdf.getPageW() - anchoCargo) / 2, pdf.getY(), cargo);
        pdf.down(25f);

        String avisoFiscal = "NO VÁLIDO COMO FACTURA";
        float anchoAviso = pdf.textWidth(PDType1Font.HELVETICA_BOLD, 11, avisoFiscal);
        pdf.text(PDType1Font.HELVETICA_BOLD, 11, (pdf.getPageW() - anchoAviso) / 2,
                pdf.getY(), avisoFiscal);
        pdf.down(20f);

        String mensaje = "Gracias por confiar en Dogtor Cat";
        float anchoMensaje = pdf.textWidth(PDType1Font.HELVETICA, 9, mensaje);
        pdf.text(PDType1Font.HELVETICA, 9, (pdf.getPageW() - anchoMensaje) / 2, pdf.getY(), mensaje);
    }

    private Recibo getRecibo(ReporteRequest request) throws Exception {
        Recibo recibo = request.get("recibo", Recibo.class);
        if (recibo != null) {
            return recibo;
        }
        Long idRecibo = resolveIdRecibo(request);
        if (idRecibo == null) {
            throw new Exception("No se encontró el idRecibo para generar el comprobante.");
        }
        recibo = reciboDAO.obtenerReciboConDetalles(idRecibo);
        if (recibo == null) {
            throw new Exception("No se encontró el recibo id=" + idRecibo);
        }
        request.put("recibo", recibo);
        return recibo;
    }

    private Long resolveIdRecibo(ReporteRequest request) {
        Object value = request.raw().get("idRecibo");
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof Integer) {
            return ((Integer) value).longValue();
        }
        if (value instanceof String && !((String) value).isBlank()) {
            try {
                return Long.parseLong(((String) value).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        Recibo recibo = request.get("recibo", Recibo.class);
        // Retorna de manera segura validando que recibo no sea nulo
        return (recibo != null && recibo.getIdRecibo() != null) ? recibo.getIdRecibo().longValue() : null;
    }

    private static String nroVisual(Recibo recibo) {
        Object id = recibo != null ? recibo.getIdRecibo() : null;
        long idLong = 0L;
        if (id instanceof Long) {
            idLong = (Long) id;
        } else if (id instanceof Integer) {
            idLong = ((Integer) id).longValue();
        }
        return "RC-" + String.format("%06d", idLong);
    }

    // 🌟 MÉTODO CORREGIDO: Acceso seguro a getPersona() respetando el principio de encapsulamiento
    private static String clienteTexto(Cliente cli) {
        if (cli == null) {
            return "Consumidor Final";
        }
        if (cli.getPersona() == null) {
            return "";
        }
        String nombre = cli.getPersona().getNombre();
        String apellido = cli.getPersona().getApellido();
        return (safe(nombre) + " " + safe(apellido)).trim();
    }

    private static String safe(String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("[\\r\\n\\t]", " ").trim();
    }

    private static BigDecimal bd(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    private static void lineaPago(PdfDocument pdf, String etiqueta, String valor) throws Exception {
        pdf.ensureSpace(20f);
        pdf.text(PdfStyle.TXT_FONT, 10, pdf.getMargin(), pdf.getY(), etiqueta, PdfStyle.INK);
        pdf.textRight(PdfStyle.TXT_BOLD_FONT, 10, pdf.getPageW() - pdf.getMargin(), valor);
        pdf.down(16f);
    }

    private static void mostrarEntregaEfectivo(PdfDocument pdf, String referencia, BigDecimal monto)
            throws Exception {
        String detalle = safe(referencia);
        var coincidencia = ENTREGA_EFECTIVO.matcher(detalle);
        if (coincidencia.find()) {
            lineaPago(pdf, "Efectivo recibido", "$ " + coincidencia.group(1));
            lineaPago(pdf, "Vuelto", "$ " + coincidencia.group(2));
        } else if ("Efectivo exacto".equalsIgnoreCase(detalle.split(" · ", 2)[0])) {
            lineaPago(pdf, "Efectivo recibido", moneda(monto));
            lineaPago(pdf, "Vuelto", moneda(BigDecimal.ZERO));
        }
    }

    private static String moneda(BigDecimal importe) {
        return "$ " + MONEDA.format(importe);
    }
}
