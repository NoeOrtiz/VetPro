package veterinaria.reportes.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ArrayList;
import veterinaria.entidad.*;
import veterinaria.reportes.core.ReporteRequest;
import veterinaria.reportes.core.ReporteTipo;
import veterinaria.reportes.pdf.AbstractPdfReporte;
import veterinaria.reportes.pdf.PdfDocument;
import veterinaria.reportes.pdf.PdfStyle;

public class HospitalizacionRegistroPdfReporte extends AbstractPdfReporte {
    private static final DateTimeFormatter FECHA=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    @Override public ReporteTipo tipo(){return ReporteTipo.HOSPITALIZACION_REGISTRO;}
    @Override protected String titulo(){return "REGISTRO DE HOSPITALIZACIÓN";}
    @Override protected void validar(ReporteRequest r)throws Exception{
        if(r.get("hospitalizacion",Hospitalizacion.class)==null)throw new Exception("Hospitalización no proporcionada.");
    }
    @Override protected void renderBody(PdfDocument pdf,ReporteRequest r)throws Exception{
        Hospitalizacion h=r.get("hospitalizacion",Hospitalizacion.class); Mascota m=h.getMascota(); Cliente c=h.getCliente();
        String ingreso=h.getFechaIngreso()==null?"-":h.getFechaIngreso().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" "+(h.getHora()==null?"":h.getHora().format(DateTimeFormatter.ofPattern("HH:mm")));
        String emisor=r.get("usuario",String.class);
        pdf.ensureSpace(36);
        float x=pdf.getMargin(), y=pdf.getY(), w=pdf.getUsableWidth();
        pdf.roundRect(x,y-18,w,23,5,PdfStyle.ACCENT_SOFT,null,0);
        pdf.text(PdfStyle.TXT_BOLD_FONT,11,x+9,y-10,"Hospitalización N.º "+h.getIdHospitalizacion()+"   |   "+dato(h.estadoVisible()),PdfStyle.ACCENT_DARK);
        pdf.down(33);
        seccion(pdf,"PACIENTE Y RESPONSABLES");
        fila(pdf,"Paciente",m==null?null:m.getNombre(),"Cliente",c==null?null:c.getPersona()==null?c.getRazonSocial():c.getPersona().getNombre()+" "+c.getPersona().getApellido());
        fila(pdf,"Especie",m==null?null:m.getEspecie(),"Raza",m==null?null:m.getRaza());
        fila(pdf,"Sexo",m==null?null:m.getSexo(),"Castrado/a",m==null||m.getCastrado()==null||m.getCastrado().isBlank()?"Sin registrar":m.getCastrado());
        fila(pdf,"Veterinario previsto",nombre(h.getVeterinarioPrevisto()),"Veterinario de ingreso",nombre(h.getVeterinarioIngreso()));
        fila(pdf,"Veterinario del alta",nombre(h.getVeterinarioAlta()),"Usuario gestión",nombre(h.getUsuarioGestion()));
        fila(pdf,"Usuario que registró el ingreso",h.getUsuarioIngreso()==null?null:h.getUsuarioIngreso().getNombreUsuario(),
                "Usuario que registró el alta",h.getUsuarioAlta()==null?null:h.getUsuarioAlta().getNombreUsuario());
        pdf.down(6);
        seccion(pdf,"DATOS DE ATENCIÓN");
        fila(pdf,"Tipo de atención",h.getModalidad(),"Estado",h.estadoVisible());
        fila(pdf,"Pendiente".equalsIgnoreCase(h.getEstado())?"Ingreso previsto":"Ingreso",ingreso,"Alta",h.getFechaAlta()==null?null:h.getFechaAlta().format(FECHA));
        bloque(pdf,"Motivo",h.getMotivo());
        if ("Cancelado".equalsIgnoreCase(h.getEstado())) {
            seccion(pdf,"CANCELACIÓN");
            fila(pdf,"Fecha y hora",h.getFechaCancelacion()==null?"Sin registrar":h.getFechaCancelacion().format(FECHA),
                    "Usuario",h.getUsuarioCancelacion()==null?"Sin registrar":h.getUsuarioCancelacion().getNombreUsuario());
            bloque(pdf,"Motivo de cancelación",h.getMotivoCancelacion()==null?"Sin registrar (registro anterior)":h.getMotivoCancelacion());
        }
        seccion(pdf,"DIAGNÓSTICO");bloque(pdf,null,h.getDiagnostico());
        seccion(pdf,"TRATAMIENTO E INDICACIONES");bloque(pdf,null,h.getTratamiento());
        seccion(pdf,"PROCEDIMIENTOS ASOCIADOS");
        var procedimientos=new veterinaria.persistencia.ProcedimientoDAO().obtenerPorHospitalizacion(h.getIdHospitalizacion());
        if(procedimientos==null||procedimientos.isEmpty())bloque(pdf,null,"No se registran procedimientos asociados.");
        else for(var p:procedimientos){
            fila(pdf,"Procedimiento",p.getProcedimiento(),"Estado",p.getEstado());
            fila(pdf,"Fecha",p.getFechaIngreso()==null?null:p.getFechaIngreso().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" "+dato(p.getHora()),"Motivo",p.getMotivo());
        }
        pdf.ensureSpace(24);pdf.down(5);
        pdf.text(PdfStyle.TXT_FONT,9,x,pdf.getY(),"Emitido por: "+dato(emisor)+"   |   "+LocalDateTime.now().format(FECHA),PdfStyle.MUTED);pdf.down(14);
    }
    private static String dato(Object o){return o==null||o.toString().isBlank()?"-":o.toString();}
    private static String nombre(Usuario u){return u==null?"-":u.getPersona()==null?dato(u.getNombreUsuario()):dato(u.getPersona().getNombre())+" "+dato(u.getPersona().getApellido());}
    private static void seccion(PdfDocument pdf,String titulo)throws Exception{
        pdf.ensureSpace(62); float x=pdf.getMargin(),y=pdf.getY();
        pdf.fillRect(x,y-3,3,12,PdfStyle.ACCENT);
        pdf.text(PdfStyle.H2_FONT,11,x+9,y,titulo,PdfStyle.ACCENT_DARK);
        pdf.hline(x+9+pdf.textWidth(PdfStyle.H2_FONT,11,titulo)+9,x+pdf.getUsableWidth(),y+3,PdfStyle.HAIR,0.6f);
        pdf.down(16);
    }
    private static void fila(PdfDocument pdf,String a,Object av,String b,Object bv)throws Exception{
        float x=pdf.getMargin(),w=pdf.getUsableWidth(),cw=w/2;
        List<String> iz=pdf.wrapText(PdfStyle.TXT_FONT,10,dato(av),cw-24);
        List<String> de=pdf.wrapText(PdfStyle.TXT_FONT,10,dato(bv),cw-24);
        int n=Math.max(1,Math.max(iz.size(),de.size()));
        for(int desde=0;desde<n;desde+=24){
            int hasta=Math.min(n,desde+24);float alto=20+12*(hasta-desde);pdf.ensureSpace(alto+3);float y=pdf.getY();
            pdf.fillRect(x,y-alto,w,alto,PdfStyle.PANEL);pdf.fillRect(x,y-alto,3,alto,PdfStyle.ACCENT);
            pdf.text(PdfStyle.TXT_BOLD_FONT,8,x+10,y-10,a,PdfStyle.MUTED);
            pdf.text(PdfStyle.TXT_BOLD_FONT,8,x+cw+10,y-10,b,PdfStyle.MUTED);
            for(int i=desde;i<hasta;i++){if(i<iz.size())pdf.text(PdfStyle.TXT_FONT,10,x+10,y-22-12*(i-desde),iz.get(i),PdfStyle.INK);if(i<de.size())pdf.text(PdfStyle.TXT_FONT,10,x+cw+10,y-22-12*(i-desde),de.get(i),PdfStyle.INK);}
            pdf.down(alto+3);
        }
    }
    private static void bloque(PdfDocument pdf,String titulo,Object valor)throws Exception{
        float x=pdf.getMargin(),w=pdf.getUsableWidth(); List<String> lineas=new ArrayList<>();
        for(String s:dato(valor).split("\\R",-1)){if(s.isBlank())lineas.add(" ");else lineas.addAll(pdf.wrapText(PdfStyle.TXT_FONT,10,s,w-24));}
        if(lineas.isEmpty())lineas.add("-");
        for(int desde=0;desde<lineas.size();desde+=26){
            int hasta=Math.min(lineas.size(),desde+26);float alto=12+12*(hasta-desde)+(titulo==null?0:12);pdf.ensureSpace(alto+6);float y=pdf.getY();
            pdf.fillRect(x,y-alto,w,alto,PdfStyle.PANEL);pdf.fillRect(x,y-alto,3,alto,PdfStyle.ACCENT);
            float base=y-13;if(titulo!=null){pdf.text(PdfStyle.TXT_BOLD_FONT,8,x+10,base,titulo,PdfStyle.MUTED);base-=12;}
            for(int i=desde;i<hasta;i++)pdf.text(PdfStyle.TXT_FONT,10,x+10,base-12*(i-desde),lineas.get(i),PdfStyle.INK);
            pdf.down(alto+8);
        }
    }
}
