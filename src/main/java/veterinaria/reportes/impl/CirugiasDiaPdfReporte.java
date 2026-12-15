package veterinaria.reportes.impl;

import java.util.ArrayList;
import java.util.List;
import javax.swing.JTable;
import javax.swing.table.TableModel;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

/** Listado diario de procedimientos quirúrgicos. */
public class CirugiasDiaPdfReporte extends AbstractPdfReporte {
    private static final int FUENTE=9;
    private static final float INTERLINEADO=12f, MARGEN_CELDA=5f, ALTO_CABECERA=23f;

    @Override public ReporteTipo tipo(){return ReporteTipo.CIRUGIAS_DIA;}
    @Override protected String titulo(){return "CIRUGÍAS DEL DÍA";}

    @Override protected void validar(ReporteRequest request) throws Exception {
        JTable tabla=request.get("tabla",JTable.class);
        if(tabla==null||tabla.getRowCount()==0)throw new Exception("No hay cirugías para imprimir.");
        if(tabla.getModel().getColumnCount()<5)throw new Exception("El listado no contiene todos los datos de la cirugía.");
    }

    @Override protected void renderBody(PdfDocument pdf,ReporteRequest request) throws Exception {
        TableModel modelo=request.get("tabla",JTable.class).getModel();
        boolean historial=false;
        String[] encabezados={"HORA","PACIENTE","CIRUGÍA","PROFESIONAL","ESTADO"};
        int[] columnas={0,1,2,3,4};
        float[] pesos={52,100,125,130,115};
        float[] anchos=new float[pesos.length], x=new float[pesos.length];
        float suma=0;for(float peso:pesos)suma+=peso;
        float pos=pdf.getMargin();
        for(int i=0;i<pesos.length;i++){
            x[i]=pos;anchos[i]=pdf.getUsableWidth()*pesos[i]/suma;pos+=anchos[i];
        }

        resumen(pdf,request,modelo.getRowCount(),historial);
        cabecera(pdf,encabezados,x,anchos);
        for(int r=0;r<modelo.getRowCount();r++){
            List<List<String>> celdas=new ArrayList<>();
            int lineas=1;
            for(int i=0;i<columnas.length;i++){
                String valor=texto(modelo.getValueAt(r,columnas[i]));
                if(valor.isBlank())valor="-";
                List<String> envuelto=pdf.wrapText(PdfStyle.TXT_FONT,FUENTE,valor,anchos[i]-2*MARGEN_CELDA);
                celdas.add(envuelto);lineas=Math.max(lineas,envuelto.size());
            }
            float alto=Math.max(24f,lineas*INTERLINEADO+10f);
            if(pdf.getY()-alto<pdf.getMargin()+5f){
                pdf.nuevaPagina();renderHeader(pdf,request);
                pdf.text(PdfStyle.TXT_BOLD_FONT,10,pdf.getMargin(),pdf.getY(),
                        "Cirugías del día - continuación",PdfStyle.ACCENT_DARK);
                pdf.down(17f);cabecera(pdf,encabezados,x,anchos);
            }
            float arriba=pdf.getY();
            if(r%2==1)pdf.fillRect(pdf.getMargin(),arriba-alto,pdf.getUsableWidth(),alto,PdfStyle.ZEBRA);
            for(int i=0;i<celdas.size();i++){
                List<String> celda=celdas.get(i);
                for(int j=0;j<celda.size();j++){
                    String linea=celda.get(j);
                    float tx=x[i]+MARGEN_CELDA;
                    float anchoTexto=pdf.textWidth(PdfStyle.TXT_FONT,FUENTE,linea);
                    if(columnas[i]==0)tx=x[i]+(anchos[i]-anchoTexto)/2;
                    pdf.text(PdfStyle.TXT_FONT,FUENTE,tx,arriba-13f-j*INTERLINEADO,linea);
                }
            }
            pdf.hline(pdf.getMargin(),pdf.getPageW()-pdf.getMargin(),arriba-alto,PdfStyle.HAIR,0.45f);
            pdf.down(alto);
        }
    }

    private void resumen(PdfDocument pdf,ReporteRequest request,int cantidad,boolean historial)throws Exception{
        float margen=pdf.getMargin();
        String etiqueta="AGENDA QUIRÚRGICA";
        pdf.text(PdfStyle.TXT_BOLD_FONT,11,margen,pdf.getY(),etiqueta,PdfStyle.ACCENT_DARK);
        pdf.down(23f);
        String total="CIRUGÍAS: "+cantidad;
        float ancho=pdf.textWidth(PdfStyle.TXT_BOLD_FONT,10,total)+20f;
        pdf.roundRect(margen,pdf.getY()-5f,ancho,22f,10f,PdfStyle.ACCENT_SOFT,null,0f);
        pdf.text(PdfStyle.TXT_BOLD_FONT,10,margen+10f,pdf.getY()+2f,total,PdfStyle.ACCENT_DARK);
        pdf.down(22f);
        String filtros=request.get("filtros",String.class);
        if(filtros!=null&&!filtros.isBlank()){
            pdf.text(PdfStyle.TXT_BOLD_FONT,9,margen,pdf.getY(),"FILTROS APLICADOS",PdfStyle.MUTED);
            pdf.down(13f);
            for(String linea:pdf.wrapText(PdfStyle.TXT_FONT,9,filtros,pdf.getUsableWidth())){
                pdf.ensureSpace(14f);pdf.text(PdfStyle.TXT_FONT,9,margen,pdf.getY(),linea);pdf.down(12f);
            }
        }
        pdf.down(8f);
    }

    private void cabecera(PdfDocument pdf,String[] encabezados,float[] x,float[] ancho)throws Exception{
        float y=pdf.getY();
        pdf.fillRect(pdf.getMargin(),y-ALTO_CABECERA,pdf.getUsableWidth(),ALTO_CABECERA,PdfStyle.ACCENT_SOFT);
        for(int i=0;i<encabezados.length;i++){
            String t=encabezados[i];int size=8;
            float tw=pdf.textWidth(PdfStyle.TXT_BOLD_FONT,size,t);
            float tx=x[i]+MARGEN_CELDA;
            if("PRECIO".equals(t))tx=x[i]+ancho[i]-MARGEN_CELDA-tw;
            else if(i==0)tx=x[i]+(ancho[i]-tw)/2;
            pdf.text(PdfStyle.TXT_BOLD_FONT,size,tx,y-14f,t,PdfStyle.ACCENT_DARK);
        }
        pdf.hline(pdf.getMargin(),pdf.getPageW()-pdf.getMargin(),y-ALTO_CABECERA,PdfStyle.ACCENT,0.8f);
        pdf.down(ALTO_CABECERA);
    }

    private static String texto(Object valor){return valor==null?"":String.valueOf(valor).trim();}
}
