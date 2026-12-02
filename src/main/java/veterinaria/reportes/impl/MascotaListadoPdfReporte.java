package veterinaria.reportes.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JTable;
import javax.swing.table.TableModel;

import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;

public class MascotaListadoPdfReporte extends AbstractPdfReporte {

    @Override
    public ReporteTipo tipo() {
        return ReporteTipo.MASCOTA_LISTADO;
    }

    @Override
    protected String titulo() {
        return "INFORME - LISTA DE MASCOTAS";
    }

    @Override
    protected boolean isLandscape() {
        return true; // A4 horizontal
    }

    @Override
    protected void validar(ReporteRequest request) throws Exception {
        JTable tabla = request.get("tabla", JTable.class);
        if (tabla == null || tabla.getRowCount() == 0) {
            throw new Exception("No hay mascotas para imprimir.");
        }
    }

    @Override
    protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        TableModel modelo = request.get("tabla", JTable.class).getModel();
        String estadoFiltro = request.get("estadoFiltro", String.class);
        String filtro = estadoFiltro == null || estadoFiltro.isBlank()
                ? "TODOS" : estadoFiltro.trim().toUpperCase(Locale.ROOT);
        int[] columnas = {2, 6, 4, 3, 5, 7, 12};
        List<String[]> filas = new ArrayList<>();
        int activos = 0;
        for (int r = 0; r < modelo.getRowCount(); r++) {
            String estado = String.valueOf(modelo.getValueAt(r, 12));
            if (!"TODOS".equals(filtro) && !filtro.equalsIgnoreCase(estado)) continue;
            if ("ACTIVO".equalsIgnoreCase(estado)) activos++;
            String[] fila = new String[columnas.length];
            for (int i = 0; i < columnas.length; i++) {
                Object valor = modelo.getValueAt(r, columnas[i]);
                fila[i] = valor == null ? "" : valor.toString();
            }
            filas.add(fila);
        }
        UsuarioPdfPresentacion.resumen(pdf,
                new String[]{"Mascotas", String.valueOf(filas.size())},
                new String[]{"Activos", String.valueOf(activos)},
                new String[]{"Inactivos", String.valueOf(filas.size() - activos)},
                new String[]{"Filtro", filtro});
        UsuarioPdfPresentacion.tabla(pdf,
                new String[]{"Nombre", "Especie", "Raza", "Sexo", "Edad", "Dueño", "Estado"},
                new float[]{15, 11, 16, 9, 13, 25, 11}, filas,
                () -> renderHeader(pdf, request));
    }
}
