package veterinaria.reportes.impl;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import veterinaria.entidad.Cliente;
import veterinaria.entidad.Laboratorio;
import veterinaria.entidad.Usuario;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

/** Informe clínico con la identidad institucional compartida de VetPRO. */
public class LaboratorioInformePdfReporte extends AbstractPdfReporte {
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HF = DateTimeFormatter.ofPattern("HH:mm");

    @Override public ReporteTipo tipo() { return ReporteTipo.LABORATORIO_INFORME; }
    @Override protected String titulo() { return "INFORME DE LABORATORIO"; }
    @Override protected void validar(ReporteRequest request) throws Exception {
        if (request.get("laboratorio", Laboratorio.class) == null)
            throw new Exception("Laboratorio no proporcionado.");
    }

    @Override protected void renderBody(PdfDocument pdf, ReporteRequest request) throws Exception {
        Laboratorio lab = request.get("laboratorio", Laboratorio.class);
        float x = pdf.getMargin(), y = pdf.getY(), w = pdf.getUsableWidth();
        pdf.roundRect(x, y-18, w, 23, 5, PdfStyle.ACCENT_SOFT, null, 0);
        pdf.text(PdfStyle.TXT_BOLD_FONT, 11, x+9, y-10,
                "Extracción N.º " + dato(lab.getIdLaboratorio()) + "   |   Estado: " + dato(veterinaria.util.enums.EstadoLaboratorio.etiquetaVisible(lab.getEstado())), PdfStyle.ACCENT_DARK);
        pdf.down(33);

        seccion(pdf, "PACIENTE");
        fila(pdf, new String[]{"PACIENTE", "CLIENTE", "VETERINARIO RESPONSABLE"},
                new String[]{dato(lab.getMascota()==null?null:lab.getMascota().getNombre()),
                    cliente(lab.getCliente()), profesional(lab)});
        pdf.down(10);

        seccion(pdf, "MUESTRA Y ANÁLISIS");
        String extraccion = fecha(lab.getFechaExtraccion());
        if(lab.getFechaExtraccion()!=null && lab.getHoraExtraccion()!=null)
            extraccion += " " + lab.getHoraExtraccion().format(HF);
        fila(pdf, new String[]{"FECHA EXTRACCIÓN", "FECHA ENVÍO", "FECHA RECEPCIÓN"},
                new String[]{extraccion, fecha(lab.getFechaEnvio()), fecha(lab.getFechaRecepcion())});
        fila(pdf, new String[]{"ESTADO", "MOTIVO", "TIPO DE ANÁLISIS"},
                new String[]{dato(veterinaria.util.enums.EstadoLaboratorio.etiquetaVisible(lab.getEstado())), dato(lab.getMotivoExtraccion()), dato(lab.getTipoAnalisis())});
        pdf.down(10);

        seccion(pdf, "INFORME / DIAGNÓSTICO");
        List<String> lineas = pdf.wrapText(PdfStyle.TXT_FONT, 11, dato(lab.getDiagnostico()), w-24);
        for (int desde=0; desde<lineas.size(); desde+=26) {
            int hasta=Math.min(lineas.size(),desde+26);
            float alto=16+14*(hasta-desde);
            pdf.ensureSpace(alto+8);
            if(desde>0) seccion(pdf,"INFORME / DIAGNÓSTICO (continuación)");
            y=pdf.getY();
            pdf.fillRect(x,y-alto,w,alto,PdfStyle.PANEL);
            pdf.fillRect(x,y-alto,3,alto,PdfStyle.ACCENT);
            for(int i=desde;i<hasta;i++)
                pdf.text(PdfStyle.TXT_FONT,11,x+10,y-16-14*(i-desde),lineas.get(i),PdfStyle.INK);
            pdf.down(alto+8);
        }
        // El encabezado compartido contiene la fecha de emisión.
        // El pie compartido identifica al emisor y numera todas las páginas.
    }

    private static String dato(Object valor) {
        return valor==null || valor.toString().isBlank() ? "-" : valor.toString();
    }
    private static String fecha(LocalDate fecha) { return fecha==null?"-":fecha.format(DF); }
    private static String cliente(Cliente c) {
        if(c==null)return "-";
        if(c.getPersona()!=null) {
            String n=(java.util.Objects.toString(c.getPersona().getNombre(),"")+" "+java.util.Objects.toString(c.getPersona().getApellido(),"")).trim();
            if(!n.isBlank())return n;
        }
        return dato(c.getRazonSocial());
    }
    private static String profesional(Laboratorio lab) {
        Usuario u=lab.getVeterinario();
        if(u!=null) {
            try {
                if(u.getPersona()!=null) {
                    String n=(java.util.Objects.toString(u.getPersona().getNombre(),"")+" "+java.util.Objects.toString(u.getPersona().getApellido(),"")).trim();
                    if(!n.isBlank())return n;
                }
                if(u.getNombreUsuario()!=null && !u.getNombreUsuario().isBlank())return u.getNombreUsuario();
            } catch(org.hibernate.LazyInitializationException ex) {
                // Informes históricos pueden conservar el nombre en usuarioAtiende.
            }
        }
        return dato(lab.getUsuarioAtiende());
    }

    private static void seccion(PdfDocument pdf,String titulo)throws Exception {
        pdf.ensureSpace(62);
        float x=pdf.getMargin(),y=pdf.getY();
        pdf.fillRect(x,y-3,3,12,PdfStyle.ACCENT);
        pdf.text(PdfStyle.H2_FONT,11,x+9,y,titulo,PdfStyle.ACCENT_DARK);
        pdf.hline(x+18+pdf.textWidth(PdfStyle.H2_FONT,11,titulo),x+pdf.getUsableWidth(),y+3,PdfStyle.HAIR,0.6f);
        pdf.down(16);
    }

    private static void fila(PdfDocument pdf,String[] etiquetas,String[] valores)throws Exception {
        float x=pdf.getMargin(),w=pdf.getUsableWidth(),cw=w/etiquetas.length;
        List<List<String>> celdas=new ArrayList<>();
        int n=1;
        for(String valor:valores) {
            List<String> lineas=pdf.wrapText(PdfStyle.TXT_FONT,10,dato(valor),cw-22);
            celdas.add(lineas);n=Math.max(n,lineas.size());
        }
        for(int desde=0;desde<n;desde+=24) {
            int hasta=Math.min(n,desde+24);
            float alto=23+13*(hasta-desde);
            pdf.ensureSpace(alto+3);
            float y=pdf.getY();
            pdf.fillRect(x,y-alto,w,alto,PdfStyle.PANEL);
            pdf.fillRect(x,y-alto,3,alto,PdfStyle.ACCENT);
            for(int col=0;col<etiquetas.length;col++) {
                float cx=x+10+cw*col;
                pdf.text(PdfStyle.TXT_BOLD_FONT,8,cx,y-12,etiquetas[col],PdfStyle.MUTED);
                List<String> lineas=celdas.get(col);
                for(int i=desde;i<hasta && i<lineas.size();i++)
                    pdf.text(PdfStyle.TXT_FONT,10,cx,y-25-13*(i-desde),lineas.get(i),PdfStyle.INK);
            }
            pdf.down(alto+3);
        }
    }
}
