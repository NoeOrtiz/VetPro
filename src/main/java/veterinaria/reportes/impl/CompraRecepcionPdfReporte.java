package veterinaria.reportes.impl;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Objects;
import veterinaria.entidad.*;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;

public class CompraRecepcionPdfReporte extends AbstractPdfReporte {
    @Override public ReporteTipo tipo() { return ReporteTipo.COMPRA_RECEPCION; }
    @Override protected String titulo() { return "COMPROBANTE DE RECEPCIÓN DE COMPRA"; }
    @Override protected void validar(ReporteRequest req) throws Exception {
        CompraRecepcion r = req.get("recepcion", CompraRecepcion.class);
        if (r == null || r.getItems() == null || r.getItems().isEmpty()) throw new Exception("Recepción sin productos.");
    }
    @Override protected void renderBody(PdfDocument pdf, ReporteRequest req) throws Exception {
        CompraRecepcion r = req.get("recepcion", CompraRecepcion.class);
        SimpleDateFormat fecha = new SimpleDateFormat("dd/MM/yyyy HH:mm");
        NumberFormat moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-AR"));
        CompraOrden o = r.getOrden();
        UsuarioPdfPresentacion.resumen(pdf, new String[]{"Recepción N°", String.valueOf(r.getIdCompraRecepcion())},
            new String[]{"Estado", Objects.toString(r.getEstado(), "")});
        UsuarioPdfPresentacion.seccion(pdf, "Datos de la recepción");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Fecha de recepción", r.getFecha() == null ? "" : fecha.format(r.getFecha())},
            {"Recibido por", Objects.toString(req.get("recibidoPor", String.class), "No registrado")},
            {"Orden de compra", o == null ? "" : o.getNumeroOrden()},
            {"Proveedor", o == null || o.getProveedor() == null ? "" : o.getProveedor().getRazonSocial()},
            {"N.º de remito", r.getNumeroRemito()}, {"N.º de factura", r.getNumeroFactura()}
        }, 2);
        if (r.getEstado() == CompraRecepcionEstado.ANULADA) {
            Usuario u = r.getUsuarioAnulacion();
            String anulador = u == null ? "" : u.getPersona() == null ? u.getNombreUsuario()
                    : Objects.toString(u.getPersona().getNombre(), "") + " " + Objects.toString(u.getPersona().getApellido(), "");
            UsuarioPdfPresentacion.campos(pdf, new String[][]{{"Motivo de anulación", r.getMotivoAnulacion()},
                {"Fecha de anulación", r.getFechaAnulacion() == null ? "" : fecha.format(r.getFechaAnulacion())},
                {"Anulada por", anulador}}, 1);
        }
        UsuarioPdfPresentacion.seccion(pdf, "Productos recibidos");
        var filas = new ArrayList<String[]>();
        for (CompraRecepcionItem it : r.getItems()) {
            Producto p = it.getProducto();
            BigDecimal c = it.getPrecioCostoUnitario();
            filas.add(new String[]{p == null ? "" : p.getRubro(), p == null ? "" : p.getNombre(),
                Objects.toString(it.getCantidadRecibida(), ""), c == null ? "No registrado" : moneda.format(c)});
        }
        UsuarioPdfPresentacion.tabla(pdf, new String[]{"Rubro", "Producto", "Cant.", "Costo unitario"},
                new float[]{25, 43, 10, 22}, filas, () -> renderHeader(pdf, req));
    }
}
