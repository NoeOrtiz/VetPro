package veterinaria.reportes.impl;

import java.time.format.DateTimeFormatter;
import java.util.List;
import veterinaria.entidad.Procedimiento;
import veterinaria.entidad.ProcedimientoTransicion;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;
import veterinaria.util.enums.EstadoProcedimiento;

/** Ficha de procedimiento con la identidad gráfica de los informes clínicos VetPRO. */
public class ProcedimientoRegistroPdfReporte extends AbstractPdfReporte {
    private static final DateTimeFormatter FECHA=DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA=DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter MOMENTO=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final int FUENTE=11;
    private static final float INTERLINEADO=14f;
    private static final int MAX_LINEAS=24;

    @Override public ReporteTipo tipo(){return ReporteTipo.PROCEDIMIENTO_REGISTRO;}
    @Override protected String titulo(){return "REGISTRO DE PROCEDIMIENTO";}
    @Override protected void validar(ReporteRequest r)throws Exception{
        if(r.get("procedimiento",Procedimiento.class)==null)throw new Exception("Procedimiento no proporcionado.");
    }

    @Override protected void renderBody(PdfDocument pdf,ReporteRequest r)throws Exception{
        var p=r.get("procedimiento",Procedimiento.class);
        var m=p.getMascota();var c=p.getCliente();
        String cliente=c==null?null:c.getPersona()==null?c.getRazonSocial():
                dato(c.getPersona().getNombre())+" "+dato(c.getPersona().getApellido());
        List<ProcedimientoTransicion> pasos=new veterinaria.persistencia.ProcedimientoDAO().listarTransiciones(p.getIdProcedimiento());

        resumen(pdf,p);
        seccion(pdf,r,"PACIENTE Y CLIENTE");
        fila(pdf,r,"Paciente",m==null?null:m.getNombre(),"Cliente",cliente);
        fila(pdf,r,"Especie",m==null?null:m.getEspecie(),"Raza",m==null?null:m.getRaza());
        fila(pdf,r,"Sexo",m==null?null:m.getSexo(),"Castrado/a (registro actual)",m==null?null:m.getCastrado());
        pdf.down(5);

        seccion(pdf,r,"DATOS DE LA INTERVENCIÓN");
        fila(pdf,r,"Procedimiento",p.getProcedimiento(),"Tipo de atención",
                p.getHospitalizacion()==null?"Ambulatoria":"Hospitalización N.º "+p.getHospitalizacion().getIdHospitalizacion());
        fila(pdf,r,"Fecha programada",p.getFechaIngreso()==null?null:p.getFechaIngreso().format(FECHA),
                "Hora programada",p.getHora()==null?null:p.getHora().format(HORA));
        if(p.getDuracionEstimadaMin()!=null)bloque(pdf,r,"Duración estimada",p.getDuracionEstimadaMin()+" min");
        bloque(pdf,r,"Motivo",p.getMotivo());
        pdf.down(5);

        seccion(pdf,r,"EQUIPO PROFESIONAL");
        boolean quirurgico=p.esQuirurgico();
        if(quirurgico || p.getAnestesiologo()!=null || p.getAnestesiologoExterno()!=null){
            fila(pdf,r,quirurgico?"Cirujano previsto":"Profesional previsto",p.getUsuarioAtiende(),"Anestesiólogo previsto",p.getAnestesiologo());
            if(p.getAnestesiologoExterno()!=null)
                fila(pdf,r,"Matrícula del anestesiólogo",p.getAnestesiologoExterno().getMatricula(),"Usuario de gestión",p.getUsuarioGestion());
            else bloque(pdf,r,"Usuario de gestión",p.getUsuarioGestion());
        }else fila(pdf,r,"Profesional previsto",p.getUsuarioAtiende(),"Usuario de gestión",p.getUsuarioGestion());
        pdf.down(5);

        seccion(pdf,r,"EVOLUCIÓN CLÍNICA");
        if(pasos==null || pasos.isEmpty()){
            bloque(pdf,r,null,"No hay cambios de estado registrados para este procedimiento.");
        }else{
            for(int i=0;i<pasos.size();i++) movimiento(pdf,r,pasos.get(i),i+1);
        }
        // Las cancelaciones nuevas tienen motivo en su transición; los datos legados
        // se conservan sin repetir información ni reconstruir fechas que no existen.
        if(p.getObservaciones()!=null&&!p.getObservaciones().isBlank()){
            boolean cancelado=EstadoProcedimiento.fromEtiqueta(p.getEstado())==EstadoProcedimiento.CANCELADO;
            boolean yaMostrado=cancelado && pasos!=null && pasos.stream().anyMatch(t->
                    EstadoProcedimiento.fromEtiqueta(t.getEstadoNuevo())==EstadoProcedimiento.CANCELADO
                        && p.getObservaciones().strip().equals(java.util.Objects.toString(t.getDetalle(),"").strip()));
            if(!yaMostrado){
                pdf.down(5);seccion(pdf,r,cancelado?"CANCELACIÓN":"OBSERVACIONES");
                bloque(pdf,r,cancelado?"Motivo de cancelación":null,p.getObservaciones());
            }
        }
    }

    private void resumen(PdfDocument pdf,Procedimiento p)throws Exception{
        float x=pdf.getMargin(),y=pdf.getY(),w=pdf.getUsableWidth();
        pdf.roundRect(x,y-21,w,29,5,PdfStyle.ACCENT_SOFT,null,0);
        pdf.text(PdfStyle.H2_FONT,12,x+10,y-10,"Procedimiento N.º "+p.getIdProcedimiento(),PdfStyle.ACCENT_DARK);
        String estado=estadoVisible(p.getEstado());
        float ancho=pdf.textWidth(PdfStyle.TXT_BOLD_FONT,11,estado);
        if(ancho<w-190)pdf.text(PdfStyle.TXT_BOLD_FONT,11,x+w-10-ancho,y-10,estado,PdfStyle.ACCENT_DARK);
        else pdf.text(PdfStyle.TXT_BOLD_FONT,11,x+200,y-10,"Consultar estado en ficha",PdfStyle.ACCENT_DARK);
        pdf.down(39);
    }

    private void movimiento(PdfDocument pdf,ReporteRequest r,ProcedimientoTransicion t,int numero)throws Exception{
        String estado=estadoVisible(t.getEstadoNuevo());
        reservar(pdf,r,114);
        float x=pdf.getMargin(),y=pdf.getY(),w=pdf.getUsableWidth();
        pdf.fillRect(x,y-19,w,23,PdfStyle.ACCENT_SOFT);
        pdf.text(PdfStyle.TXT_BOLD_FONT,11,x+9,y-11,numero+". "+estado,PdfStyle.ACCENT_DARK);
        pdf.down(29);
        fila(pdf,r,"Fecha y hora real",t.getFechaHora()==null?null:t.getFechaHora().format(MOMENTO),
                "Estado anterior",estadoVisible(t.getEstadoAnterior()));
        fila(pdf,r,"Veterinario que confirma",t.getProfesional()==null?"No corresponde":t.getProfesional(),"Usuario del sistema",t.getUsuario());
        if(t.getDetalle()!=null&&!t.getDetalle().isBlank()){
            var destino=EstadoProcedimiento.fromEtiqueta(t.getEstadoNuevo());
            String etiqueta=destino==EstadoProcedimiento.CANCELADO?"Motivo de cancelación":
                    destino==EstadoProcedimiento.DADO_DE_ALTA?"Indicaciones médicas y cuidados":
                    destino==EstadoProcedimiento.EN_RECUPERACION_POSTQUIRURGICA?"Resultado de la intervención":"Observaciones";
            bloque(pdf,r,etiqueta,t.getDetalle());
        }
        pdf.down(8);
    }

    private void reservar(PdfDocument pdf,ReporteRequest r,float alto)throws Exception{
        if(pdf.getY()-alto<pdf.getMargin()){
            pdf.nuevaPagina();renderHeader(pdf,r);
        }
    }
    private void seccion(PdfDocument pdf,ReporteRequest r,String titulo)throws Exception{
        reservar(pdf,r,68);
        float x=pdf.getMargin(),y=pdf.getY();
        pdf.fillRect(x,y-3,3,12,PdfStyle.ACCENT);
        pdf.text(PdfStyle.H2_FONT,11,x+9,y,titulo,PdfStyle.ACCENT_DARK);
        pdf.hline(x+18+pdf.textWidth(PdfStyle.H2_FONT,11,titulo),x+pdf.getUsableWidth(),y+3,PdfStyle.HAIR,0.6f);
        pdf.down(19);
    }
    private void fila(PdfDocument pdf,ReporteRequest r,String a,Object av,String b,Object bv)throws Exception{
        float x=pdf.getMargin(),w=pdf.getUsableWidth(),cw=w/2;
        List<String> izquierda=pdf.wrapText(PdfStyle.TXT_FONT,FUENTE,dato(av),cw-24);
        List<String> derecha=pdf.wrapText(PdfStyle.TXT_FONT,FUENTE,dato(bv),cw-24);
        int n=Math.max(izquierda.size(),derecha.size());
        for(int desde=0;desde<n;desde+=MAX_LINEAS){
            int hasta=Math.min(n,desde+MAX_LINEAS);
            float alto=22+INTERLINEADO*(hasta-desde);
            reservar(pdf,r,alto+4);float y=pdf.getY();
            pdf.fillRect(x,y-alto,w,alto,PdfStyle.PANEL);
            pdf.fillRect(x,y-alto,3,alto,PdfStyle.ACCENT);
            pdf.text(PdfStyle.TXT_BOLD_FONT,9,x+10,y-12,a,PdfStyle.MUTED);
            pdf.text(PdfStyle.TXT_BOLD_FONT,9,x+cw+10,y-12,b,PdfStyle.MUTED);
            for(int i=desde;i<hasta;i++){
                float base=y-26-INTERLINEADO*(i-desde);
                if(i<izquierda.size())pdf.text(PdfStyle.TXT_FONT,FUENTE,x+10,base,izquierda.get(i),PdfStyle.INK);
                if(i<derecha.size())pdf.text(PdfStyle.TXT_FONT,FUENTE,x+cw+10,base,derecha.get(i),PdfStyle.INK);
            }
            pdf.down(alto+4);
        }
    }
    private void bloque(PdfDocument pdf,ReporteRequest r,String etiqueta,Object valor)throws Exception{
        float x=pdf.getMargin(),w=pdf.getUsableWidth();
        List<String> lineas=pdf.wrapText(PdfStyle.TXT_FONT,FUENTE,dato(valor),w-24);
        for(int desde=0;desde<lineas.size();desde+=MAX_LINEAS){
            int hasta=Math.min(lineas.size(),desde+MAX_LINEAS);
            float alto=12+INTERLINEADO*(hasta-desde)+(etiqueta==null?0:14);
            reservar(pdf,r,alto+4);float y=pdf.getY();
            pdf.fillRect(x,y-alto,w,alto,PdfStyle.PANEL);
            pdf.fillRect(x,y-alto,3,alto,PdfStyle.ACCENT);
            float base=y-14;
            if(etiqueta!=null){pdf.text(PdfStyle.TXT_BOLD_FONT,9,x+10,base,etiqueta,PdfStyle.MUTED);base-=14;}
            for(int i=desde;i<hasta;i++)pdf.text(PdfStyle.TXT_FONT,FUENTE,x+10,base-INTERLINEADO*(i-desde),lineas.get(i),PdfStyle.INK);
            pdf.down(alto+4);
        }
    }
    private static String estadoVisible(String valor){
        var estado=EstadoProcedimiento.fromEtiqueta(valor);
        return estado==null?dato(valor):estado.etiquetaBreve();
    }
    private static String dato(Object valor){return valor==null||valor.toString().isBlank()?"-":valor.toString();}
}
