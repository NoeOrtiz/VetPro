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

/** Historial detallado de peluquería, en A4 horizontal. */
public class HistorialTurnosPdfReporte extends AbstractPdfReporte {
    private static final int FUENTE=9, FUENTE_CABECERA=8;
    private static final float INTERLINEADO=11f, PAD=4f, CABECERA=30f;

    @Override public ReporteTipo tipo(){return ReporteTipo.HISTORIAL_TURNOS;}
    @Override protected boolean isLandscape(){return true;}
    @Override protected String titulo(){return "HISTORIAL DE TURNOS DE PELUQUERÍA";}

    @Override protected void validar(ReporteRequest request)throws Exception{
        JTable tabla=request.get("tabla",JTable.class);
        if(tabla==null||tabla.getRowCount()==0)throw new Exception("No hay turnos para imprimir.");
        if(tabla.getModel().getColumnCount()<11)throw new Exception("El historial no contiene todos los datos del turno.");
    }

    @Override protected void renderBody(PdfDocument pdf,ReporteRequest request)throws Exception{
        TableModel m=request.get("tabla",JTable.class).getModel();
        boolean mostrarMotivo=false;
        for(int r=0;r<m.getRowCount();r++){
            String estado=texto(m.getValueAt(r,8));
            if(!texto(m.getValueAt(r,9)).isBlank()||estado.equalsIgnoreCase("Cancelado")
                    ||estado.equalsIgnoreCase("Desactivado")||estado.equalsIgnoreCase("Eliminado")){
                mostrarMotivo=true;break;
            }
        }
        String[] titulos=mostrarMotivo
                ?new String[]{"N°","FECHA DEL TURNO","PACIENTE","CLIENTE","SERVICIO","ATENDIDO POR","PRECIO","ESTADO","MOTIVO","FECHA DEL EVENTO"}
                :new String[]{"N°","FECHA DEL TURNO","PACIENTE","CLIENTE","SERVICIO","ATENDIDO POR","PRECIO","ESTADO","FECHA DEL EVENTO"};
        int[] columnas=mostrarMotivo?new int[]{1,2,3,4,5,6,7,8,9,10}:new int[]{1,2,3,4,5,6,7,8,10};
        float[] pesos=mostrarMotivo?new float[]{25,83,70,91,86,86,66,65,100,70}
                :new float[]{27,94,86,115,105,103,69,68,75};
        float[] x=new float[pesos.length],ancho=new float[pesos.length];
        float suma=0;for(float p:pesos)suma+=p;
        float pos=pdf.getMargin();
        for(int i=0;i<pesos.length;i++){
            x[i]=pos;ancho[i]=pdf.getUsableWidth()*pesos[i]/suma;pos+=ancho[i];
        }
        resumen(pdf,request,m.getRowCount());
        if(pdf.getY()-CABECERA-24f<pdf.getMargin())nuevaPagina(pdf,request);
        cabecera(pdf,titulos,x,ancho);
        for(int r=0;r<m.getRowCount();r++){
            List<List<String>> celdas=new ArrayList<>();
            int lineas=1;
            for(int i=0;i<columnas.length;i++){
                String valor=texto(m.getValueAt(r,columnas[i]));
                if(valor.isBlank())valor="-";
                List<String> envuelto=pdf.wrapText(PdfStyle.TXT_FONT,FUENTE,valor,ancho[i]-2*PAD);
                celdas.add(envuelto);lineas=Math.max(lineas,envuelto.size());
            }
            int offset=0;
            while(offset<lineas){
                float disponible=pdf.getY()-pdf.getMargin()-3f;
                float altoCompleto=Math.max(24f,(lineas-offset)*INTERLINEADO+8f);
                // Mantener la fila entera cuando sea posible; dividir sólo filas excepcionalmente largas.
                if(altoCompleto>disponible && (offset==0||disponible<24f)){
                    nuevaPagina(pdf,request);cabecera(pdf,titulos,x,ancho);
                    disponible=pdf.getY()-pdf.getMargin()-3f;
                }
                int cantidad=Math.min(lineas-offset,Math.max(1,(int)((disponible-8f)/INTERLINEADO)));
                float alto=Math.max(24f,cantidad*INTERLINEADO+8f);
                float arriba=pdf.getY();
                if(r%2==1)pdf.fillRect(pdf.getMargin(),arriba-alto,pdf.getUsableWidth(),alto,PdfStyle.ZEBRA);
                for(int i=0;i<celdas.size();i++){
                    List<String> celda=celdas.get(i);
                    for(int j=0;j<cantidad&&offset+j<celda.size();j++){
                        String linea=celda.get(offset+j);
                        float tw=pdf.textWidth(PdfStyle.TXT_FONT,FUENTE,linea);
                        float tx=x[i]+PAD;
                        if(columnas[i]==7)tx=x[i]+ancho[i]-PAD-tw;
                        else if(columnas[i]==1)tx=x[i]+(ancho[i]-tw)/2f;
                        pdf.text(PdfStyle.TXT_FONT,FUENTE,tx,arriba-12f-j*INTERLINEADO,linea);
                    }
                }
                pdf.hline(pdf.getMargin(),pdf.getPageW()-pdf.getMargin(),arriba-alto,PdfStyle.HAIR,0.45f);
                pdf.down(alto);offset+=cantidad;
                if(offset<lineas){nuevaPagina(pdf,request);cabecera(pdf,titulos,x,ancho);}
            }
        }
    }

    private void resumen(PdfDocument pdf,ReporteRequest request,int cantidad)throws Exception{
        float m=pdf.getMargin();
        String total="TURNOS: "+cantidad;
        float w=pdf.textWidth(PdfStyle.TXT_BOLD_FONT,10,total)+20f;
        pdf.roundRect(m,pdf.getY()-5f,w,22f,10f,PdfStyle.ACCENT_SOFT,null,0f);
        pdf.text(PdfStyle.TXT_BOLD_FONT,10,m+10f,pdf.getY()+2f,total,PdfStyle.ACCENT_DARK);
        pdf.text(PdfStyle.TXT_BOLD_FONT,10,m+w+15f,pdf.getY()+2f,"Informe detallado",PdfStyle.MUTED);
        pdf.down(23f);
        String filtros=request.get("filtros",String.class);
        if(filtros!=null&&!filtros.isBlank()){
            pdf.text(PdfStyle.TXT_BOLD_FONT,9,m,pdf.getY(),"FILTROS APLICADOS",PdfStyle.MUTED);
            pdf.down(13f);
            for(String linea:pdf.wrapText(PdfStyle.TXT_FONT,9,filtros,pdf.getUsableWidth())){
                if(pdf.getY()-14f<pdf.getMargin())nuevaPagina(pdf,request);
                pdf.text(PdfStyle.TXT_FONT,9,m,pdf.getY(),linea);pdf.down(12f);
            }
        }
        pdf.down(7f);
    }
    private void nuevaPagina(PdfDocument pdf,ReporteRequest request)throws Exception{
        pdf.nuevaPagina();renderHeader(pdf,request);
        pdf.text(PdfStyle.TXT_BOLD_FONT,10,pdf.getMargin(),pdf.getY(),"Historial detallado - continuación",PdfStyle.ACCENT_DARK);
        pdf.down(16f);
    }
    private void cabecera(PdfDocument pdf,String[] titulos,float[] x,float[] ancho)throws Exception{
        float y=pdf.getY();
        pdf.fillRect(pdf.getMargin(),y-CABECERA,pdf.getUsableWidth(),CABECERA,PdfStyle.ACCENT_SOFT);
        for(int i=0;i<titulos.length;i++){
            List<String> lineas=pdf.wrapText(PdfStyle.TXT_BOLD_FONT,FUENTE_CABECERA,titulos[i],ancho[i]-2*PAD);
            float baseline=y-CABECERA/2f+((lineas.size()-1)*10f)/2f-3f;
            for(int j=0;j<lineas.size();j++){
                String t=lineas.get(j);
                float tw=pdf.textWidth(PdfStyle.TXT_BOLD_FONT,FUENTE_CABECERA,t);
                float tx=x[i]+PAD;
                if("PRECIO".equals(titulos[i]))tx=x[i]+ancho[i]-PAD-tw;
                else if(i==0)tx=x[i]+(ancho[i]-tw)/2f;
                pdf.text(PdfStyle.TXT_BOLD_FONT,FUENTE_CABECERA,tx,baseline-j*10f,t,PdfStyle.ACCENT_DARK);
            }
        }
        pdf.hline(pdf.getMargin(),pdf.getPageW()-pdf.getMargin(),y-CABECERA,PdfStyle.ACCENT,0.8f);
        pdf.down(CABECERA);
    }
    private static String texto(Object v){return v==null?"":String.valueOf(v).trim();}
}
