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
        pdf.down(20f);
        pdf.ensureSpace(70f);
        UsuarioPdfPresentacion.seccionDestacada(pdf, "Métodos de pago");
        if (ajuste.signum() != 0) {
            boolean descuento = ajuste.signum() > 0;
            lineaPago(pdf, descuento ? "Descuento por medio de pago" : "Recargo por medio de pago",
                    (descuento ? "- " : "+ ") + moneda(ajuste.abs()), true);
            pdf.down(5f);
        }

        BigDecimal totalPagado = BigDecimal.ZERO;
        List<ReciboMetodoPago> pagos = recibo.getMetodosPago();
        if (pagos != null) {
            for (ReciboMetodoPago pago : pagos) {
                String medio = pago.getMetodoPago() == null ? "N/D" : safe(pago.getMetodoPago().getNombre());
                BigDecimal monto = bd(pago.getMonto());
                totalPagado = totalPagado.add(monto);
                pdf.ensureSpace(66f);
                lineaPago(pdf, medio, moneda(monto), false);
                if ("Efectivo".equalsIgnoreCase(medio) || "Pago efectivo".equalsIgnoreCase(medio)) {
                    mostrarEntregaEfectivo(pdf, pago.getReferencia(), monto);
                }
                pdf.down(6f);
            }
        }
        BigDecimal financiado = totalVenta.subtract(totalPagado);
        if (financiado.signum() > 0) {
            lineaPago(pdf, "Cuenta corriente (saldo financiado)", moneda(financiado), false);
        }

        pdf.down(15f);
        UsuarioPdfPresentacion.importesDestacados(pdf, "Resumen de la compra",
                new String[][]{{"Total de la compra", moneda(totalVenta)}});
        pdf.ensureSpace(112f);
        pdf.down(16f);
        float centro = pdf.getPageW() / 2f;
        pdf.hline(centro - 95f, centro + 95f, pdf.getY(), PdfStyle.MUTED, 0.55f);
        pdf.down(15f);

        String firma = "Dra. Carolina Paola Boede";
        float anchoFirma = pdf.textWidth(PDType1Font.HELVETICA_BOLD, 10, firma);
        pdf.text(PDType1Font.HELVETICA_BOLD, 10, (pdf.getPageW() - anchoFirma) / 2, pdf.getY(), firma);
        pdf.down(12f);

        String cargo = "Médica Veterinaria";
        float anchoCargo = pdf.textWidth(PDType1Font.HELVETICA, 9, cargo);
        pdf.text(PDType1Font.HELVETICA, 9, (pdf.getPageW() - anchoCargo) / 2, pdf.getY(), cargo, PdfStyle.MUTED);
        pdf.down(25f);

        String avisoFiscal = "NO VÁLIDO COMO FACTURA";
        float anchoAviso = pdf.textWidth(PDType1Font.HELVETICA_BOLD, 11, avisoFiscal);
        float anchoRecuadro = anchoAviso + 32f;
        pdf.roundRect(centro - anchoRecuadro / 2f, pdf.getY() - 7f, anchoRecuadro, 23f,
                11.5f, null, PdfStyle.MUTED, 0.75f);
        pdf.text(PDType1Font.HELVETICA_BOLD, 11, centro - anchoAviso / 2f,
                pdf.getY(), avisoFiscal, PdfStyle.INK);
        pdf.down(27f);

        String mensaje = "Gracias por confiar en Dogtor Cat";
        float anchoMensaje = pdf.textWidth(PDType1Font.HELVETICA, 9, mensaje);
        pdf.text(PDType1Font.HELVETICA, 9, (pdf.getPageW() - anchoMensaje) / 2, pdf.getY(), mensaje, PdfStyle.ACCENT_DARK);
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

    private static void lineaPago(PdfDocument pdf, String etiqueta, String valor, boolean detalle) throws Exception {
        pdf.ensureSpace(22f);
        var fuente = detalle ? PdfStyle.TXT_FONT : PdfStyle.TXT_BOLD_FONT;
        int tamano = detalle ? 9 : 10;
        float x = pdf.getMargin() + (detalle ? 12f : 0f);
        pdf.text(fuente, tamano, x, pdf.getY(), etiqueta, detalle ? PdfStyle.MUTED : PdfStyle.INK);
        pdf.textRight(fuente, tamano, pdf.getPageW() - pdf.getMargin(), valor);
        pdf.down(detalle ? 16f : 20f);
    }

    private static void mostrarEntregaEfectivo(PdfDocument pdf, String referencia, BigDecimal monto)
            throws Exception {
        String detalle = safe(referencia);
        var coincidencia = ENTREGA_EFECTIVO.matcher(detalle);
        if (coincidencia.find()) {
            lineaPago(pdf, "Efectivo recibido", "$ " + coincidencia.group(1), true);
            lineaPago(pdf, "Vuelto", "$ " + coincidencia.group(2), true);
        } else if ("Efectivo exacto".equalsIgnoreCase(detalle.split(" · ", 2)[0])) {
            lineaPago(pdf, "Efectivo recibido", moneda(monto), true);
            lineaPago(pdf, "Vuelto", moneda(BigDecimal.ZERO), true);
        }
    }

    private static String moneda(BigDecimal importe) {
        return "$ " + MONEDA.format(importe);
    }
}
