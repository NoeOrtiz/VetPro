package veterinaria.persistencia;

import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.entidad.ProfesionalExterno;

public class ProfesionalExternoDAO {
    public List<ProfesionalExterno> listar(){
        var em=JPAUtil.getEntityManager();
        try{return em.createQuery("SELECT p FROM ProfesionalExterno p ORDER BY p.apellido,p.nombre,p.idProfesionalExterno",ProfesionalExterno.class).getResultList();}
        finally{em.close();}
    }
    public ProfesionalExterno buscarBloqueado(EntityManager em,Integer id){
        return id==null?null:em.find(ProfesionalExterno.class,id,LockModeType.PESSIMISTIC_WRITE);
    }
    public boolean existeDni(EntityManager em,String dni,Integer id){
        if(dni==null)return false;
        return em.createQuery("SELECT COUNT(p) FROM ProfesionalExterno p WHERE p.dni=:dni AND (:id IS NULL OR p.idProfesionalExterno<>:id)",Long.class)
            .setParameter("dni",dni).setParameter("id",id).getSingleResult()>0;
    }
}
