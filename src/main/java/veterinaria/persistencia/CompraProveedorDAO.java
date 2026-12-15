
package veterinaria.persistencia;

import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.PersistenceUnitUtil;
import javax.persistence.TypedQuery;
import veterinaria.entidad.CajaMovimiento;
import veterinaria.entidad.CajaSesion;
import veterinaria.entidad.CompraProveedor;
import veterinaria.entidad.CompraProveedorPago;
import veterinaria.entidad.CompraProveedorEstado;
import veterinaria.entidad.MetodoPago;
import veterinaria.entidad.Proveedor;
import veterinaria.entidad.Usuario;
import veterinaria.util.Constantes;
import veterinaria.util.enums.MetodoPagoTipo;

public class CompraProveedorDAO {

    public EntityManager getEntityManager() {
        return JPAUtil.getEntityManager();
    }

    private Integer resolveProveedorId(Proveedor proveedor) {
        if (proveedor == null) {
            return null;
        }
        Integer id = proveedor.getIdProveedor();
        if (id != null) {
            return id;
        }
        try {
            EntityManagerFactory emf = JPAUtil.getEntityManagerFactory();
            PersistenceUnitUtil util = emf.getPersistenceUnitUtil();
            Object identifier = util.getIdentifier(proveedor);
            if (identifier instanceof Integer) {
                return (Integer) identifier;
            }
            if (identifier instanceof Number) {
                return ((Number) identifier).intValue();
            }
        } catch (Exception ignored) {
        }
        try {
            Object identifier = proveedor.getClass().getMethod("getIdProveedor").invoke(proveedor);
            if (identifier instanceof Integer) {
                return (Integer) identifier;
            }
            if (identifier instanceof Number) {
                return ((Number) identifier).intValue();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static Date onlyDate(Date d) {
        if (d == null) return null;
        Calendar cal = Calendar.getInstance();
        cal.setTime(d);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }

    private CompraProveedor prepararCompraManaged(EntityManager em, CompraProveedor compra) {
        if (em == null) throw new IllegalArgumentException("EntityManager null");
        if (compra == null) throw new IllegalArgumentException("Compra null");
        Integer idProveedor = resolveProveedorId(compra.getProveedor());
        if (compra.getProveedor() == null || idProveedor == null) {
            throw new IllegalArgumentException("Proveedor inválido");
        }
        if (compra.getUsuario() == null || compra.getUsuario().getIdUsuario() == null) {
            throw new IllegalArgumentException("Usuario inválido");
        }

        CompraProveedor managed = new CompraProveedor();
        managed.setEstado(compra.getEstado());
        managed.setFecha(compra.getFecha());
        managed.setFechaAnulacion(compra.getFechaAnulacion());
        managed.setMotivoAnulacion(compra.getMotivoAnulacion());
        managed.setNumeroFactura(compra.getNumeroFactura());
        managed.setFechaVencimiento(compra.getFechaVencimiento());
        managed.setTotalFactura(compra.getTotalFactura());
        managed.setSaldoPendiente(compra.getSaldoPendiente());
        managed.setProveedor(em.getReference(Proveedor.class, idProveedor));
        managed.setUsuario(em.getReference(Usuario.class, compra.getUsuario().getIdUsuario()));
        return managed;
    }

    public List<CompraProveedor> listarFacturas() {
        EntityManager em=getEntityManager();
        try {
            return em.createQuery("SELECT DISTINCT c FROM CompraProveedor c JOIN FETCH c.proveedor "
                    + "LEFT JOIN FETCH c.recepciones r LEFT JOIN FETCH r.orden ORDER BY c.fecha DESC, c.idCompraProveedor DESC",
                    CompraProveedor.class).getResultList();
        } finally {em.close();}
    }
    public List<CompraProveedor> pendientesPorProveedor(Integer proveedor) {
        EntityManager em=getEntityManager();
        try {
            return em.createQuery("SELECT c FROM CompraProveedor c WHERE c.proveedor.idProveedor=:p "
                    +"AND c.estado<>:anulada AND c.saldoPendiente>0 ORDER BY c.fecha,c.idCompraProveedor",CompraProveedor.class)
                    .setParameter("p",proveedor).setParameter("anulada",CompraProveedorEstado.ANULADA).getResultList();
        } finally {em.close();}
    }
    public java.util.Set<Integer> proveedoresConSaldoInconsistente() {
        EntityManager em=getEntityManager();
        try {
            java.util.Map<Integer,BigDecimal> saldos=new java.util.HashMap<>();
            for(Object[] fila:em.createQuery("SELECT f.proveedor.idProveedor,SUM(f.saldoPendiente) FROM CompraProveedor f "
                    +"WHERE f.estado<>:a GROUP BY f.proveedor.idProveedor",Object[].class)
                    .setParameter("a",CompraProveedorEstado.ANULADA).getResultList())
                saldos.put((Integer)fila[0],fila[1]==null?BigDecimal.ZERO:(BigDecimal)fila[1]);
            java.util.Set<Integer> diferencias=new java.util.HashSet<>();
            for(Object[] fila:em.createQuery("SELECT c.proveedor.idProveedor,c.saldoActual FROM CuentaCorrienteProveedor c",Object[].class).getResultList()){
                Integer id=(Integer)fila[0];BigDecimal suma=saldos.remove(id);
                BigDecimal saldo=fila[1]==null?BigDecimal.ZERO:(BigDecimal)fila[1];
                if(saldo.compareTo(suma==null?BigDecimal.ZERO:suma)!=0)diferencias.add(id);
            }
            saldos.forEach((id,saldo)->{if(saldo.signum()!=0)diferencias.add(id);});
            return diferencias;
        }finally{em.close();}
    }

    public Long facturaActivaPorNumero(Integer proveedor,String numero){
        if(numero==null||numero.isBlank())return null;
        EntityManager em=getEntityManager();
        try{return em.createQuery("SELECT c.idCompraProveedor FROM CompraProveedor c WHERE c.proveedor.idProveedor=:p "
                    +"AND c.numeroFactura=:n AND c.estado<>:a",Long.class)
            .setParameter("p",proveedor).setParameter("n",numero.strip())
            .setParameter("a",CompraProveedorEstado.ANULADA).setMaxResults(1).getResultStream().findFirst().orElse(null);}
        finally{em.close();}
    }

    /** Una entrega posterior puede corresponder a una factura ya registrada. No crea otro pago ni deuda. */
    public void vincularRecepcionExistente(Long idFactura,Long idRecepcion){
        var sesion=veterinaria.util.SesionUsuario.getInstancia();
        if(sesion.getUsuario()==null||!sesion.getUsuario().isActivo()||!sesion.puede("FormProveedores")
                ||!sesion.puede("FormCajaRegistradora")||!sesion.puede("FormCajaRegistradora.GUARDAR"))
            throw new SecurityException("No tiene permiso para vincular facturas.");
        EntityManager em=getEntityManager();
        try{
            em.getTransaction().begin();
            var factura=em.find(CompraProveedor.class,idFactura);
            if(factura==null)throw new IllegalArgumentException("Factura inexistente.");
            Integer proveedor=factura.getProveedor().getIdProveedor();
            em.find(Proveedor.class,proveedor,javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            var r=em.find(veterinaria.entidad.CompraRecepcion.class,idRecepcion,javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            em.refresh(factura,javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(factura.getEstado()==CompraProveedorEstado.ANULADA||r==null
                    ||r.getEstado()!=veterinaria.entidad.CompraRecepcionEstado.CONFIRMADA
                    ||!proveedor.equals(r.getOrden().getProveedor().getIdProveedor()))
                throw new IllegalStateException("Factura o recepción inválida.");
            if(r.getNumeroFactura()!=null&&!r.getNumeroFactura().isBlank()
                    &&!factura.getNumeroFactura().equalsIgnoreCase(r.getNumeroFactura().strip()))
                throw new IllegalArgumentException("El número de factura no coincide.");
            var existentes=em.createQuery("SELECT c FROM CompraProveedor c JOIN c.recepciones cr "
                    +"WHERE cr.idCompraRecepcion=:id AND c.estado<>:a",CompraProveedor.class)
                .setParameter("id",idRecepcion).setParameter("a",CompraProveedorEstado.ANULADA)
                .setLockMode(javax.persistence.LockModeType.PESSIMISTIC_WRITE).getResultList();
            if(!existentes.isEmpty())throw new IllegalStateException("La recepción ya está facturada.");
            factura.getRecepciones().add(r);
            veterinaria.servicio.AuditoriaService.registrarEnTransaccion(em,"UPDATE","CompraProveedor",null,"Proveedores",
                "Vinculación de recepción con factura",null,"Factura ID "+idFactura+" | Recepción ID "+idRecepcion);
            em.getTransaction().commit();
        }catch(RuntimeException ex){if(em.getTransaction().isActive())em.getTransaction().rollback();throw ex;}
        finally{em.close();}
    }

    public java.util.Map<Long,String> facturasPorOrden(Integer orden){
        EntityManager em=getEntityManager();
        try{
            java.util.Map<Long,String> resultado=new java.util.HashMap<>();
            for(Object[] fila:em.createQuery("SELECT r.idCompraRecepcion,c.numeroFactura FROM CompraProveedor c JOIN c.recepciones r "
                    +"WHERE r.orden.idCompraOrden=:o AND c.estado<>:a",Object[].class)
                    .setParameter("o",orden).setParameter("a",CompraProveedorEstado.ANULADA).getResultList())
                resultado.put((Long)fila[0],(String)fila[1]);
            return resultado;
        }finally{em.close();}
    }

    public boolean recepcionFacturada(Long id) {
        EntityManager em=getEntityManager();
        try{return !em.createQuery("SELECT c.idCompraProveedor FROM CompraProveedor c JOIN c.recepciones r "
                    +"WHERE r.idCompraRecepcion=:id AND c.estado<>:anulada",Long.class)
                .setParameter("id",id).setParameter("anulada",CompraProveedorEstado.ANULADA)
                .setMaxResults(1).getResultList().isEmpty();}
        finally{em.close();}
    }
    public List<veterinaria.entidad.CompraRecepcion> recepcionesDisponibles(Integer proveedor) {
        EntityManager em=getEntityManager();
        try {
            return em.createQuery("SELECT DISTINCT r FROM CompraRecepcion r JOIN FETCH r.orden o "
                +"JOIN FETCH o.proveedor LEFT JOIN FETCH r.items it LEFT JOIN FETCH it.producto "
                +"WHERE o.proveedor.idProveedor=:p AND r.estado=:estado "
                +"AND NOT EXISTS (SELECT c.idCompraProveedor FROM CompraProveedor c JOIN c.recepciones cr "
                +"WHERE cr.idCompraRecepcion=r.idCompraRecepcion AND c.estado<>:anulada) "
                +"ORDER BY r.fecha,r.idCompraRecepcion",veterinaria.entidad.CompraRecepcion.class)
                .setParameter("p",proveedor).setParameter("estado",veterinaria.entidad.CompraRecepcionEstado.CONFIRMADA)
                .setParameter("anulada",CompraProveedorEstado.ANULADA).getResultList();
        } finally {em.close();}
    }

    public boolean existeFacturaProveedor(int idProveedor, String numeroFactura) {
        if (idProveedor <= 0) return false;
        if (numeroFactura == null) return false;
        String nf = numeroFactura.trim();
        if (nf.isEmpty()) return false;

        EntityManager em = getEntityManager();
        try {
            TypedQuery<Long> q = em.createQuery(
                    "SELECT COUNT(c) FROM CompraProveedor c "
                    + "WHERE c.proveedor.idProveedor = :idProv "
                    + "AND c.numeroFactura = :nf "
                    + "AND c.estado <> :anulada",
                    Long.class
            );
            q.setParameter("idProv", idProveedor);
            q.setParameter("nf", nf);
            q.setParameter("anulada", CompraProveedorEstado.ANULADA);
            Long count = q.getSingleResult();
            return count != null && count.longValue() > 0;
        } finally {
            if (em != null) em.close();
        }
    }

    public void crearCompraEfectivo(CompraProveedor compra, CompraProveedorPago pago, Usuario usuario) throws Exception {
        throw new UnsupportedOperationException("crearCompraEfectivo heredado deshabilitado: use crearCompraConPagosReales.");
    }

    public void crearCompraCuentaCorriente(
            CompraProveedor compra,
            CompraProveedorPago pago,
            CuentaCorrienteProveedorDAO ccpDAO,
            CuentaCorrienteProveedorMovimientoDAO movDAO
    ) throws Exception {
        throw new UnsupportedOperationException("crearCompraCuentaCorriente heredado deshabilitado: use crearCompraConPagosReales.");
    }

    public void crearCompraConPagos(
            CompraProveedor compra,
            List<CompraProveedorPago> pagos,
            Usuario usuario,
            CuentaCorrienteProveedorDAO ccpDAO,
            CuentaCorrienteProveedorMovimientoDAO movDAO
    ) throws Exception {
        throw new UnsupportedOperationException("crearCompraConPagos heredado deshabilitado: use crearCompraConPagosReales.");
    }

    /**
     * Nuevo flujo: los pagos contienen solo medios de pago reales y saldoPendiente
     * representa deuda con el proveedor. Cuenta Corriente deja de ser un medio de pago.
     */
    public void crearCompraConPagosReales(CompraProveedor compra, List<CompraProveedorPago> pagos,
            BigDecimal saldoPendiente, Usuario usuario, CuentaCorrienteProveedorDAO ccpDAO,
            CuentaCorrienteProveedorMovimientoDAO movDAO) throws Exception {
        if (compra == null) throw new IllegalArgumentException("Compra null");
        if (pagos == null) throw new IllegalArgumentException("Pagos null");
        BigDecimal deuda = saldoPendiente == null ? BigDecimal.ZERO : saldoPendiente;
        if (deuda.signum() < 0) throw new IllegalArgumentException("El saldo pendiente no puede ser negativo");
        if (compra.getTotalFactura() == null || compra.getTotalFactura().signum() <= 0)
            throw new IllegalArgumentException("El total de la factura debe ser mayor a cero");
        if (usuario == null || usuario.getIdUsuario() == null)
            throw new IllegalArgumentException("Usuario inválido");
        BigDecimal totalPagado = BigDecimal.ZERO;
        for (CompraProveedorPago pago : pagos) {
            if (pago != null && pago.getMonto() != null) totalPagado = totalPagado.add(pago.getMonto());
        }
        if (totalPagado.add(deuda).compareTo(compra.getTotalFactura()) != 0)
            throw new IllegalArgumentException("Los pagos reales más el saldo pendiente deben coincidir con el total de la factura");

        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();

            Integer idProveedor = resolveProveedorId(compra.getProveedor());
            String numeroFactura = compra.getNumeroFactura() == null ? "" : compra.getNumeroFactura().trim();
            if (idProveedor == null || numeroFactura.isEmpty())
                throw new IllegalArgumentException("Proveedor y número de factura son obligatorios");
            // Serializa el alta de facturas del mismo proveedor.
            Proveedor proveedorBloqueado=em.find(Proveedor.class,idProveedor,javax.persistence.LockModeType.PESSIMISTIC_WRITE);
            if(proveedorBloqueado==null)throw new IllegalStateException("El proveedor no existe.");
            Long duplicadas = em.createQuery(
                    "SELECT COUNT(c) FROM CompraProveedor c WHERE c.proveedor.idProveedor = :idProv "
                    + "AND c.numeroFactura = :nf AND c.estado <> :anulada", Long.class)
                    .setParameter("idProv", idProveedor)
                    .setParameter("nf", numeroFactura)
                    .setParameter("anulada", CompraProveedorEstado.ANULADA)
                    .getSingleResult();
            if (duplicadas != null && duplicadas > 0)
                throw new IllegalStateException("Ya existe una compra activa con esa factura para el proveedor");
            compra.setNumeroFactura(numeroFactura);

            Usuario usuarioManaged = em.find(Usuario.class, usuario.getIdUsuario());
            if (usuarioManaged == null || !usuarioManaged.isActivo())
                throw new IllegalStateException("El usuario no está activo");

            CompraProveedor compraManaged = prepararCompraManaged(em, compra);
            compraManaged.setUsuario(usuarioManaged);
            compraManaged.setSaldoPendiente(deuda);
            compraManaged.getPagos().clear();
            if(numeroFactura.length()>64)throw new IllegalArgumentException("El número de factura admite hasta 64 caracteres.");
            // Bloquear cada recepción y validar su pertenencia y vigencia antes de registrar deuda o pagos.
            var ids=compra.getRecepciones().stream().map(veterinaria.entidad.CompraRecepcion::getIdCompraRecepcion)
                    .sorted().toList();
            for(Long id:ids){
                var r=em.find(veterinaria.entidad.CompraRecepcion.class,id,javax.persistence.LockModeType.PESSIMISTIC_WRITE);
                if(r==null||r.getEstado()!=veterinaria.entidad.CompraRecepcionEstado.CONFIRMADA
                        ||!idProveedor.equals(r.getOrden().getProveedor().getIdProveedor()))
                    throw new IllegalStateException("La recepción no está confirmada o corresponde a otro proveedor.");
                if(r.getNumeroFactura()!=null&&!r.getNumeroFactura().isBlank()
                        &&!numeroFactura.equalsIgnoreCase(r.getNumeroFactura().strip()))
                    throw new IllegalArgumentException("El número de factura no coincide con el informado en la recepción "+id+".");
                var existentes=em.createQuery("SELECT c FROM CompraProveedor c JOIN c.recepciones cr "
                    +"WHERE cr.idCompraRecepcion=:id AND c.estado<>:anulada",CompraProveedor.class)
                    .setParameter("id",id).setParameter("anulada",CompraProveedorEstado.ANULADA)
                    .setLockMode(javax.persistence.LockModeType.PESSIMISTIC_WRITE).getResultList();
                if(!existentes.isEmpty())throw new IllegalStateException("La recepción "+id+" ya está facturada.");
                compraManaged.getRecepciones().add(r);
            }

            for (CompraProveedorPago pago : pagos) {
                if (pago == null || pago.getMetodoPago() == null || pago.getMetodoPago().getIdMetodoPago() == null
                        || pago.getMonto() == null || pago.getMonto().signum() <= 0) {
                    throw new IllegalArgumentException("Pago real inválido");
                }
                MetodoPago mp = em.find(MetodoPago.class, pago.getMetodoPago().getIdMetodoPago());
                if (mp == null || !mp.isActivo()) throw new IllegalStateException("El medio de pago no está activo");
                if (MetodoPagoTipo.CUENTA_CORRIENTE == MetodoPagoTipo.fromEtiqueta(mp.getNombre())) {
                    throw new IllegalArgumentException("Cuenta Corriente no es un medio de pago de la compra");
                }
                CajaSesion sesion = buscarCajaAbierta(em);
                em.lock(sesion,javax.persistence.LockModeType.PESSIMISTIC_WRITE);
                if(sesion.getEstado()!=CajaSesion.Estado.ABIERTA)throw new IllegalStateException("La caja se cerró antes de registrar el pago.");
                if(mp.isAfectaEfectivo()){
                    em.flush();
                    BigDecimal disponible=veterinaria.servicio.EgresoCajaService.efectivo(em,sesion,true);
                    if(pago.getMonto().compareTo(disponible)>0)
                        throw new IllegalStateException("Efectivo insuficiente en Caja. Disponible: "+veterinaria.util.MoneyUtil.formatPesos(disponible));
                }
                pago.setMetodoPago(mp);
                pago.setCompra(compraManaged);
                CajaMovimiento mov = new CajaMovimiento();
                Date ahora = new Date();
                mov.setCajaSesion(sesion); mov.setTipoMovimiento(CajaMovimiento.TipoMovimiento.DEBITO);
                mov.setMonto(pago.getMonto()); mov.setFecha(onlyDate(ahora)); mov.setFechaHora(ahora);
                mov.setMetodoPago(mp); mov.setAfectaEfectivo(mp.isAfectaEfectivo());
                mov.setDescripcion("Pago compra proveedor - Factura " + compraManaged.getNumeroFactura());
                mov.setUsuario(usuarioManaged);
                em.persist(mov); pago.setCajaMovimiento(mov); compraManaged.getPagos().add(pago);
            }

            em.persist(compraManaged); em.flush();
            if (deuda.signum() > 0) {
                ccpDAO.crearSiNoExiste(em, compraManaged.getProveedor());
                movDAO.registrarDeudaPorCompra(em, compraManaged, deuda, compraManaged.getFecha());
            }
            em.getTransaction().commit();
            compra.setIdCompraProveedor(compraManaged.getIdCompraProveedor());
        } catch (Exception e) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw e;
        } finally { if (em != null) em.close(); }
    }

    private CajaSesion buscarCajaAbierta(EntityManager em) {
        return em.createQuery(
                "SELECT s FROM CajaSesion s WHERE s.estado = :estado ORDER BY s.fechaApertura DESC", CajaSesion.class)
                .setParameter("estado", CajaSesion.Estado.ABIERTA)
                .setMaxResults(1)
                .getResultStream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Debe abrir la caja antes de registrar un pago real de una compra."));
    }

    public void crearCompraConPagos(
            CompraProveedor compra,
            List<CompraProveedorPago> pagos,
            Usuario usuario,
            CuentaCorrienteProveedorDAO ccpDAO,
            CuentaCorrienteProveedorMovimientoDAO movDAO,
            String nombreMetodoEfectivo,
            String nombreMetodoCuentaCorriente
    ) throws Exception {
        throw new UnsupportedOperationException("crearCompraConPagos heredado deshabilitado: use crearCompraConPagosReales.");
    }
}
