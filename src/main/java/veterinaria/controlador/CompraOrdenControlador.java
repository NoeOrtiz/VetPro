
package veterinaria.controlador;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import veterinaria.entidad.CompraOrden;
import veterinaria.entidad.CompraOrdenEstado;
import veterinaria.persistencia.CompraOrdenDAO;

public class CompraOrdenControlador {

    private final CompraOrdenDAO dao = new CompraOrdenDAO();

    public boolean crear(CompraOrden orden) {
        try {
            return dao.crear(orden);
        } catch (Exception ex) {
            Logger.getLogger(CompraOrdenControlador.class.getName()).log(Level.SEVERE, null, ex);
            return false;
        }
    }

    public boolean actualizar(CompraOrden orden) {
        try {
            return dao.actualizar(orden);
        } catch (Exception ex) {
            Logger.getLogger(CompraOrdenControlador.class.getName()).log(Level.SEVERE, null, ex);
            return false;
        }
    }

    public CompraOrden buscarPorId(Integer id) {
        return dao.buscarPorId(id);
    }

    public List<CompraOrden> buscarTodos(String texto, String estado) {
        return dao.buscarTodos(texto, estado);
    }

    public List<CompraOrden> listarOrdenes(String estado) {
        return dao.buscarTodos("", estado, true);
    }

    public List<veterinaria.entidad.Auditoria> historial(Integer id) {
        return dao.historial(id);
    }

    public List<CompraOrden> buscarRecepcionables(String texto) {
        return dao.buscarRecepcionables(texto);
    }

    public boolean cambiarEstado(Integer id, CompraOrdenEstado destino, String detalle) {
        try {
            return dao.cambiarEstado(id, destino, detalle);
        } catch (Exception ex) {
            Logger.getLogger(CompraOrdenControlador.class.getName()).log(Level.SEVERE, null, ex);
            return false;
        }
    }

    public boolean anular(Integer id) {
        try {
            return dao.anular(id);
        } catch (Exception ex) {
            Logger.getLogger(CompraOrdenControlador.class.getName()).log(Level.SEVERE, null, ex);
            return false;
        }
    }

    public boolean existeNumeroOrden(String numero, Integer idExcluida) {
        return dao.existeNumeroOrden(numero, idExcluida);
    }

    public String sugerirProximoNumero() {
        return dao.obtenerProximoNumeroOrden();
    }
}
