package veterinaria.persistencia;

import java.math.BigDecimal;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.TypedQuery;
import javax.persistence.LockModeType;
import veterinaria.entidad.Auditoria;
import veterinaria.util.SesionUsuario;
import veterinaria.entidad.CompraOrden;
import veterinaria.entidad.CompraOrdenEstado;
import veterinaria.entidad.CompraOrdenItem;
import veterinaria.entidad.Producto;
import veterinaria.entidad.Proveedor;

public class CompraOrdenDAO {

    public EntityManager getEntityManager() {
        return JPAUtil.getEntityManager();
    }

    public boolean crear(CompraOrden orden) throws Exception {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            if (!estadoGuardable(orden)) {
                em.getTransaction().rollback();
                return false;
            }
            prepararParaPersistencia(em, orden);
            em.persist(orden); // cascada persiste items
            registrarCambioEstado(em, orden, null, "Orden registrada");
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            if (em != null) em.close();
        }
    }

    public boolean actualizar(CompraOrden orden) throws Exception {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            CompraOrden actual = em.find(CompraOrden.class, orden.getIdCompraOrden(), LockModeType.PESSIMISTIC_WRITE);
            if (actual == null || actual.getEstado() != CompraOrdenEstado.BORRADOR || !estadoGuardable(orden)) {
                em.getTransaction().rollback();
                return false;
            }
            CompraOrdenEstado anterior = actual.getEstado();
            prepararParaPersistencia(em, orden);
            CompraOrden actualizada = em.merge(orden);
            registrarCambioEstado(em, actualizada, anterior, "Estado actualizado");
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            if (em != null) em.close();
        }
    }

    private boolean estadoGuardable(CompraOrden orden) {
        return orden.getEstado() == CompraOrdenEstado.BORRADOR
                || orden.getEstado() == CompraOrdenEstado.PEND_APROBACION;
    }

    public CompraOrden buscarPorId(Integer idCompraOrden) {
        EntityManager em = getEntityManager();
        try {
            TypedQuery<CompraOrden> q = em.createQuery(
                    "SELECT DISTINCT o FROM CompraOrden o "
                    + "LEFT JOIN FETCH o.proveedor p "
                    + "LEFT JOIN FETCH o.items i "
                    + "LEFT JOIN FETCH i.producto pr "
                    + "WHERE o.idCompraOrden = :id",
                    CompraOrden.class
            );
            q.setParameter("id", idCompraOrden);
            List<CompraOrden> res = q.getResultList();
            return res.isEmpty() ? null : res.get(0);
        } finally {
            if (em != null) em.close();
        }
    }

    public List<CompraOrden> buscarTodos(String texto, String estado) {
        return buscarTodos(texto, estado, false);
    }

    public List<CompraOrden> buscarTodos(String texto, String estado, boolean incluirAnuladas) {
        CompraOrdenEstado filtro = parseEstado(estado);
        List<CompraOrdenEstado> estados = filtro == CompraOrdenEstado.APROBADA
                ? List.of(CompraOrdenEstado.APROBADA, CompraOrdenEstado.CONFIRMADA)
                : filtro == null ? List.of() : List.of(filtro);
        return buscarPorEstados(texto, estados, incluirAnuladas);
    }

    public List<CompraOrden> buscarRecepcionables(String texto) {
        return buscarPorEstados(texto, List.of(CompraOrdenEstado.CONFIRMADA, CompraOrdenEstado.ENVIADA,
                CompraOrdenEstado.REC_PARCIAL), false);
    }

    private List<CompraOrden> buscarPorEstados(String texto, List<CompraOrdenEstado> estados, boolean incluirAnuladas) {
        EntityManager em = getEntityManager();
        try {
            String jpql = "SELECT DISTINCT o FROM CompraOrden o "
                    + "LEFT JOIN FETCH o.proveedor p "
                    + "LEFT JOIN FETCH o.items i "
                    + "LEFT JOIN FETCH i.producto pr "
                    + "WHERE 1=1";

            boolean hasTexto = texto != null && !texto.isBlank();
            boolean hasEstado = !estados.isEmpty();

            if (hasTexto) {
                jpql += " AND (LOWER(o.numeroOrden) LIKE :t OR LOWER(p.razonSocial) LIKE :t OR LOWER(p.cuit) LIKE :t)";
            }
            if (hasEstado) {
                jpql += " AND o.estado IN :estados";
            } else if (!incluirAnuladas) {
                jpql += " AND o.estado <> :anulada";
            }

            jpql += " ORDER BY o.fechaPedido DESC";

            TypedQuery<CompraOrden> q = em.createQuery(jpql, CompraOrden.class);

            if (hasTexto) {
                q.setParameter("t", "%" + texto.toLowerCase() + "%");
            }
            if (hasEstado) {
                q.setParameter("estados", estados);
            } else if (!incluirAnuladas) {
                q.setParameter("anulada", CompraOrdenEstado.ANULADA);
            }

            return q.getResultList();
        } finally {
            if (em != null) em.close();
        }
    }

    public boolean anular(Integer idCompraOrden) throws Exception {
        return cambiarEstado(idCompraOrden, CompraOrdenEstado.ANULADA, "Orden anulada");
    }

    public boolean cambiarEstado(Integer id, CompraOrdenEstado destino, String detalle) throws Exception {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            CompraOrden orden = em.find(CompraOrden.class, id, LockModeType.PESSIMISTIC_WRITE);
            if (orden == null || !transicionPermitida(em, orden, destino)) {
                em.getTransaction().rollback();
                return false;
            }
            CompraOrdenEstado anterior = orden.getEstado();
            orden.setEstado(destino);
            registrarCambioEstado(em, orden, anterior, detalle);
            em.getTransaction().commit();
            return true;
        } catch (Exception ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    private boolean transicionPermitida(EntityManager em, CompraOrden orden, CompraOrdenEstado destino) {
        CompraOrdenEstado actual = orden.getEstado();
        if (actual == null || destino == null) return false;
        if (destino == CompraOrdenEstado.ANULADA) {
            return actual.admiteAnulacion() && em.createQuery(
                    "SELECT COUNT(r) FROM CompraRecepcion r WHERE r.orden.idCompraOrden = :id AND r.estado = :estado",
                    Long.class).setParameter("id", orden.getIdCompraOrden())
                    .setParameter("estado", veterinaria.entidad.CompraRecepcionEstado.CONFIRMADA)
                    .getSingleResult() == 0;
        }
        if (destino == CompraOrdenEstado.BORRADOR) return actual == CompraOrdenEstado.PEND_APROBACION;
        if (destino == CompraOrdenEstado.CERRADA_PARCIAL) return actual == CompraOrdenEstado.REC_PARCIAL;
        return destino == actual.siguienteAntesDeRecepcion();
    }

    public static CompraOrdenEstado estadoPendienteTrasAnularRecepcion(EntityManager em, Integer idOrden) {
        boolean enviada = em.createQuery("SELECT a FROM Auditoria a WHERE a.entidad = :entidad "
                + "AND a.entidadId = :id AND a.accion = :accion ORDER BY a.idAuditoria DESC", Auditoria.class)
                .setParameter("entidad", "CompraOrden")
                .setParameter("id", idOrden.longValue())
                .setParameter("accion", "CAMBIAR_ESTADO")
                .getResultList().stream().anyMatch(a -> CompraOrdenEstado.ENVIADA.name().equals(a.getDatosDespues()));
        return enviada ? CompraOrdenEstado.ENVIADA : CompraOrdenEstado.CONFIRMADA;
    }

    public List<Auditoria> historial(Integer idOrden) {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery("SELECT a FROM Auditoria a LEFT JOIN FETCH a.usuario "
                    + "WHERE a.entidad = :entidad AND a.entidadId = :id AND a.accion = :accion "
                    + "ORDER BY a.fechaHora DESC, a.idAuditoria DESC", Auditoria.class)
                    .setParameter("entidad", "CompraOrden")
                    .setParameter("id", idOrden.longValue())
                    .setParameter("accion", "CAMBIAR_ESTADO")
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public static void registrarCambioEstado(EntityManager em, CompraOrden orden,
            CompraOrdenEstado anterior, String descripcion) {
        if (anterior == orden.getEstado()) return;
        Auditoria evento = new Auditoria();
        evento.setFechaHora(java.time.LocalDateTime.now());
        var usuario = SesionUsuario.getInstancia().getUsuario();
        if (usuario != null && usuario.getIdUsuario() != null) {
            evento.setUsuario(em.getReference(veterinaria.entidad.Usuario.class, usuario.getIdUsuario()));
        }
        evento.setAccion("CAMBIAR_ESTADO");
        evento.setEntidad("CompraOrden");
        evento.setEntidadId(orden.getIdCompraOrden().longValue());
        evento.setModulo("Órdenes de compra");
        evento.setDescripcion(descripcion);
        evento.setResultado("OK");
        evento.setDatosAntes(anterior == null ? null : anterior.name());
        evento.setDatosDespues(orden.getEstado().name());
        em.persist(evento);
    }

    public boolean existeNumeroOrden(String numeroOrden, Integer idExcluida) {
        if (numeroOrden == null || numeroOrden.isBlank()) return false;

        EntityManager em = getEntityManager();
        try {
            String jpql = "SELECT COUNT(o) FROM CompraOrden o WHERE o.numeroOrden = :n";
            if (idExcluida != null) jpql += " AND o.idCompraOrden <> :id";

            TypedQuery<Long> q = em.createQuery(jpql, Long.class);
            q.setParameter("n", numeroOrden.trim());
            if (idExcluida != null) q.setParameter("id", idExcluida);

            Long c = q.getSingleResult();
            return c != null && c > 0;
        } finally {
            if (em != null) em.close();
        }
    }

    private CompraOrdenEstado parseEstado(String estado) {
        if (estado == null) return null;
        String s = estado.trim().toUpperCase();

        if ("CONFIRMADO".equals(s)) s = "CONFIRMADA";

        try {
            return CompraOrdenEstado.valueOf(s);
        } catch (Exception e) {
            return null;
        }
    }
    
    public String obtenerProximoNumeroOrden() {
        EntityManager em = getEntityManager();
        try {
            String ultimo = em.createQuery(
                    "SELECT o.numeroOrden FROM CompraOrden o "
                    + "WHERE o.numeroOrden IS NOT NULL "
                    + "ORDER BY o.idCompraOrden DESC",
                    String.class
            )
                    .setMaxResults(1)
                    .getResultStream()
                    .findFirst()
                    .orElse(null);

            if (ultimo == null || ultimo.isBlank()) {
                return "OC-000001";
            }

            String soloNumero = ultimo.replaceAll("[^0-9]", "");
            int num = Integer.parseInt(soloNumero);

            return String.format("OC-%06d", num + 1);

        } catch (Exception e) {
            return "OC-" + System.currentTimeMillis();
        } finally {
            em.close();
        }
    }

    private void prepararParaPersistencia(EntityManager em, CompraOrden orden) {
        if (orden == null) {
            throw new IllegalArgumentException("La orden es null");
        }

        if (orden.getProveedor() == null || orden.getProveedor().getIdProveedor() == null) {
            throw new IllegalArgumentException("Proveedor requerido");
        }
        Proveedor provRef = em.getReference(Proveedor.class, orden.getProveedor().getIdProveedor());
        orden.setProveedor(provRef);

        ProductoProveedorDAO ppDao = new ProductoProveedorDAO();

        if (orden.getItems() != null) {
            for (CompraOrdenItem it : orden.getItems()) {
                if (it == null) {
                    continue;
                }

                it.setOrden(orden);

                if (it.getProducto() == null || it.getProducto().getIdProducto() == null) {
                    throw new IllegalArgumentException("Producto requerido en ítem");
                }
                Producto prodRef = em.getReference(Producto.class, it.getProducto().getIdProducto());
                it.setProducto(prodRef);

                ppDao.asegurarVinculo(em, prodRef.getIdProducto(), provRef.getIdProveedor());

                if (it.getCantidad() == null) {
                    it.setCantidad(0);
                }
                if (it.getCostoUnitario() == null) {
                    it.setCostoUnitario(BigDecimal.ZERO);
                }
                if (it.getSubtotal() == null) {
                    it.setSubtotal(it.getCostoUnitario().multiply(BigDecimal.valueOf(it.getCantidad())));
                }
            }
        }
    }

}
