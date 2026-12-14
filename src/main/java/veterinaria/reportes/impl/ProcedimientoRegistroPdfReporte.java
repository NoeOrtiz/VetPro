package veterinaria.reportes.impl;
import java.time.format.DateTimeFormatter;
import veterinaria.entidad.Procedimiento;
import veterinaria.reportes.core.*;
import veterinaria.reportes.pdf.*;

public class ProcedimientoRegistroPdfReporte extends AbstractPdfReporte {
    @Override public ReporteTipo tipo(){return ReporteTipo.PROCEDIMIENTO_REGISTRO;}
    @Override protected String titulo(){return "REGISTRO DE PROCEDIMIENTO";}
    @Override protected void validar(ReporteRequest r)throws Exception{if(r.get("procedimiento",Procedimiento.class)==null)throw new Exception("Procedimiento no proporcionado.");}
    @Override protected void renderBody(PdfDocument pdf,ReporteRequest r)throws Exception{
        var p=r.get("procedimiento",Procedimiento.class);var m=p.getMascota();var c=p.getCliente();
        dato(pdf,"Procedimiento N.º",p.getIdProcedimiento());dato(pdf,"Estado",p.getEstado());dato(pdf,"Paciente",m==null?null:m.getNombre());
        dato(pdf,"Cliente",c==null?null:c.getPersona()==null?c.getRazonSocial():c.getPersona().getNombre()+" "+c.getPersona().getApellido());
        dato(pdf,"Fecha y horario",p.getFechaIngreso()==null?null:p.getFechaIngreso().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" "+(p.getHora()==null?"":p.getHora().format(DateTimeFormatter.ofPattern("HH:mm"))));
        dato(pdf,"Procedimiento",p.getProcedimiento());dato(pdf,"Motivo",p.getMotivo());dato(pdf,"Profesional responsable",p.getUsuarioAtiende());
        dato(pdf,"Anestesiólogo",p.getAnestesiologo());
        if(p.getAnestesiologoExterno()!=null)dato(pdf,"Matrícula del profesional externo",p.getAnestesiologoExterno().getMatricula());
        dato(pdf,"Atención",p.getHospitalizacion()==null?"Ambulatoria":"Hospitalización N.º "+p.getHospitalizacion().getIdHospitalizacion());
        if(p.getObservaciones()!=null&&!p.getObservaciones().isBlank())dato(pdf,"Observaciones / cancelación",p.getObservaciones());
        dato(pdf,"Usuario de gestión",p.getUsuarioGestion());
        var pasos=new veterinaria.persistencia.ProcedimientoDAO().listarTransiciones(p.getIdProcedimiento());
        if(pasos.isEmpty())dato(pdf,"Evolución","No hay transiciones registradas con el nuevo circuito.");
        else for(var paso:pasos)dato(pdf,"Evolución",paso.resumen());
    }
    private void dato(PdfDocument pdf,String etiqueta,Object valor)throws Exception{
        String texto=java.util.Objects.toString(valor,"—");float x=pdf.getMargin();pdf.ensureSpace(34);
        pdf.text(PdfStyle.TXT_BOLD_FONT,9,x,pdf.getY(),etiqueta,PdfStyle.ACCENT_DARK);pdf.down(13);
        for(String linea:pdf.wrapText(PdfStyle.TXT_FONT,10,texto,pdf.getUsableWidth())){pdf.ensureSpace(15);pdf.text(PdfStyle.TXT_FONT,10,x,pdf.getY(),linea,PdfStyle.INK);pdf.down(13);}
        pdf.down(5);
    }
}
