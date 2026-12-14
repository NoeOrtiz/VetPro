
package veterinaria.controlador;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import veterinaria.util.AppLog;
import veterinaria.entidad.Procedimiento;
import veterinaria.persistencia.ProcedimientoDAO;

public class ProcedimientoControlador {
    
    private final ProcedimientoDAO procedimientoDAO = new ProcedimientoDAO();
    private final HistoriaEventoControlador historiaEventoControlador = new HistoriaEventoControlador();
    
    
    public void crearProcedimiento(Procedimiento procedimiento) {
        procedimientoDAO.crear(procedimiento);
    }

    public Procedimiento buscarProcedimientoPorId(Integer idProcedimiento) {
        return procedimientoDAO.buscarPorId(idProcedimiento);
    }

    public List<Procedimiento> obtenerTodosLosProcedimientos() {
        return procedimientoDAO.obtenerTodas();
    }

    public void actualizarProcedimiento(Procedimiento procedimiento) {
        procedimientoDAO.actualizar(procedimiento);
    }

    public void cambiarEstado(Integer id,veterinaria.util.enums.EstadoProcedimiento esperado,veterinaria.util.enums.EstadoProcedimiento destino,Integer profesional,String nota){
        procedimientoDAO.cambiarEstado(id,esperado,destino,profesional,nota);
    }
    public void cambiarEstado(Integer id,veterinaria.util.enums.EstadoProcedimiento esperado,veterinaria.util.enums.EstadoProcedimiento destino,Integer profesional,String nota,Boolean castracionRealizada){
        procedimientoDAO.cambiarEstado(id,esperado,destino,profesional,nota,castracionRealizada);
    }
    public java.util.List<veterinaria.entidad.ProcedimientoTransicion> listarTransiciones(Integer id){
        return procedimientoDAO.listarTransiciones(id);
    }
    public boolean eliminarProcedimiento(Procedimiento procedimiento) {
        try {
            String estado = procedimiento.getEstado();
            if ("Dado de Alta".equals(estado)) {
                return procedimientoDAO.eliminar(procedimiento);
            }
        } catch (Exception ex) {
            Logger.getLogger(ProcedimientoControlador.class.getName()).log(Level.SEVERE, null, ex);
        }
        return false;
    }
}
