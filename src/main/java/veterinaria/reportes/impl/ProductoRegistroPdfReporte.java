package veterinaria.reportes.impl;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

import veterinaria.entidad.Producto;
import veterinaria.entidad.Proveedor;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;

public class ProductoRegistroPdfReporte extends AbstractPdfReporte {

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.PRODUCTO_REGISTRO;
    }

    @Override
    protected String titulo() {
        return "REGISTRO DE PRODUCTO";
    }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        Producto p = request.get("producto", Producto.class);
        if (p == null) {
            throw new Exception("Producto no proporcionado.");
        }
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        Producto p = request.get("producto", Producto.class);
        Proveedor proveedor = p.getProveedor();
        String nombreProveedor = proveedor == null ? "" : safe(proveedor.getRazonSocial());
        if (proveedor != null && nombreProveedor.isBlank() && proveedor.getPersona() != null) {
            nombreProveedor = (safe(proveedor.getPersona().getNombre()) + " "
                    + safe(proveedor.getPersona().getApellido())).trim();
        }
        DecimalFormat moneda = new DecimalFormat("$ #,##0.00",
                DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-AR")));
        UsuarioPdfPresentacion.resumen(pdf, new String[]{"Código", safe(p.getCodigo())},
                new String[]{"Estado", safe(p.getEstado())});

        UsuarioPdfPresentacion.seccionDestacada(pdf, "Datos del producto");
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"Nombre", safe(p.getNombre())}, {"Rubro", safe(p.getRubro())},
            {"Proveedor", nombreProveedor}, {"Unidad de medida", safe(p.getUmedida())}
        }, 2);
        UsuarioPdfPresentacion.campos(pdf, new String[][]{{"Descripción", safe(p.getDescripcion())}}, 1);

        UsuarioPdfPresentacion.importesDestacados(pdf, "Precios", new String[][]{
            {"Precio de costo", p.getPrecioCosto() == null ? "" : moneda.format(p.getPrecioCosto())},
            {"Precio de venta", p.getPrecio() == null ? "" : moneda.format(p.getPrecio())}
        });
        UsuarioPdfPresentacion.campos(pdf, new String[][]{
            {"IVA", porcentaje(p.getIva())}, {"Descuento", porcentaje(p.getDescuento())},
            {"Stock actual", safe(p.getStock())}, {"Stock mínimo", safe(p.getStockMinimo())}
        }, 2);
    }

    private static String porcentaje(Object valor) {
        String texto = safe(valor).trim().replace('.', ',');
        return texto.isEmpty() || texto.endsWith("%") ? texto : texto + " %";
    }

    private static String safe(Object valor) {
        return valor == null ? "" : valor.toString();
    }
}
