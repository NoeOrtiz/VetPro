package veterinaria.controlador;

import java.util.List;
import veterinaria.entidad.ProfesionalExterno;
import veterinaria.servicio.ProfesionalExternoService;

public class ProfesionalExternoControlador {
    private final ProfesionalExternoService servicio=new ProfesionalExternoService();
    public List<ProfesionalExterno> listar(){return servicio.listar();}
    public List<ProfesionalExterno> listarAnestesiologos(){return servicio.listarAnestesiologos();}
    public void guardar(Integer id,ProfesionalExterno p){servicio.guardar(id,p);}
    public void cambiarEstado(Integer id,boolean activo){servicio.cambiarEstado(id,activo);}
}
