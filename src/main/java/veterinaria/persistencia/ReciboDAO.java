
package veterinaria.persistencia;

import javax.persistence.EntityManager;
import java.util.List;
import java.math.BigDecimal;
import veterinaria.entidad.Recibo;
import veterinaria.entidad.ReciboMetodoPago;
import veterinaria.entidad.ReciboProductos;

public class ReciboDAO {
    private EntityManager getEntityManager() {
        return JPAUtil.getEntityManager();
    }

    public Recibo crearRecibo(Recibo recibo, List<ReciboProductos> productos, List<ReciboMetodoPago> metodosPago) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            em.persist(recibo);
            em.flush();
            for (ReciboProductos producto : productos) {
                producto.setRecibo(recibo); // Vincula el producto al recibo
                em.persist(producto);
            }

            for (ReciboMetodoPago metodoPago : metodosPago) {
                metodoPago.setRecibo(recibo); // Vincula el método de pago al recibo
                em.persist(metodoPago);
            }

            em.getTransaction().commit();
            return recibo;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            e.printStackTrace();
            return null;
        } finally {
            em.close();
        }
    }

    public Recibo obtenerReciboConDetalles(Long idRecibo) {
        EntityManager em = getEntityManager();
        try {
            Recibo recibo = em.createQuery(
                    "SELECT r FROM Recibo r "
                    + "LEFT JOIN FETCH r.cliente c "
                    + "LEFT JOIN FETCH c.persona "
                    + "JOIN FETCH r.usuario u "
                    + "LEFT JOIN FETCH u.persona up "
                    + "WHERE r.idRecibo = :id", Recibo.class)
                    .setParameter("id", idRecibo)
                    .getSingleResult();

            if (recibo.getMetodosPago() != null) {
                recibo.getMetodosPago().size();
                for (ReciboMetodoPago mp : recibo.getMetodosPago()) {
                    if (mp != null && mp.getMetodoPago() != null) {
                        mp.getMetodoPago().getNombre();
                    }
                }
            }

            List<ReciboProductos> items = em.createQuery(
                    "SELECT rp FROM ReciboProductos rp "
                    + "JOIN FETCH rp.producto "
                    + "WHERE rp.recibo.idRecibo = :id", ReciboProductos.class)
                    .setParameter("id", idRecibo)
                    .getResultList();

            try {
                recibo.setProductos(items);
            } catch (Exception ignore) {
                for (ReciboProductos rp : items) {
                    if (rp != null && rp.getProducto() != null) {
                        rp.getProducto().getIdProducto();
                    }
                }
                if (recibo.getProductos() != null) {
                    recibo.getProductos().size();
                    for (ReciboProductos rp : recibo.getProductos()) {
                        if (rp != null && rp.getProducto() != null) {
                            rp.getProducto().getIdProducto();
                        }
                    }
                }
            }

            return recibo;

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        } finally {
            em.close();
        }
    }


    /**
     * Consulta histórica de recibos. Proyección de solo lectura para evitar
     * asociaciones LAZY y no modificar registros de ventas.
     */
    public List<Object[]> importesPagadosPorRecibo(List<Long> recibos) {
        if (recibos.isEmpty()) return List.of();
        EntityManager em = getEntityManager();
        try {
            return em.createQuery("SELECT p.recibo.idRecibo, p.metodoPago.nombre, SUM(p.monto) "
                    + "FROM ReciboMetodoPago p WHERE p.recibo.idRecibo IN :ids "
                    + "GROUP BY p.recibo.idRecibo, p.metodoPago.nombre", Object[].class)
                    .setParameter("ids", recibos).getResultList();
        } finally {
            em.close();
        }
    }

    /** Detalle histórico de los pagos registrados al emitir cada recibo. */
    public List<Object[]> detallesPagadosPorRecibo(List<Long> recibos) {
        if (recibos.isEmpty()) return List.of();
        EntityManager em = getEntityManager();
        try {
            return em.createQuery("SELECT p.recibo.idRecibo, p.metodoPago.nombre, p.monto, p.referencia "
                    + "FROM ReciboMetodoPago p WHERE p.recibo.idRecibo IN :ids "
                    + "ORDER BY p.recibo.idRecibo, p.idReciboMetodoPago", Object[].class)
                    .setParameter("ids", recibos).getResultList();
        } finally {
            em.close();
        }
    }

    public java.util.Map<Long, BigDecimal> importesFinanciadosPorRecibo(List<Long> recibos) {
        if (recibos.isEmpty()) return java.util.Map.of();
        EntityManager em = getEntityManager();
        try {
            java.util.Map<Long, BigDecimal> importes = new java.util.HashMap<>();
            em.createQuery("SELECT m.recibo.idRecibo, SUM(m.monto) FROM CuentaCorrienteMovimiento m "
                    + "WHERE m.recibo.idRecibo IN :ids AND m.tipoMovimiento = :tipo "
                    + "GROUP BY m.recibo.idRecibo", Object[].class)
                    .setParameter("ids", recibos)
                    .setParameter("tipo", veterinaria.entidad.CuentaCorrienteMovimiento.TipoMovimiento.DEBITO)
                    .getResultList().forEach(fila -> importes.put((Long) fila[0], (BigDecimal) fila[1]));
            return importes;
        } finally {
            em.close();
        }
    }

    public List<Object[]> buscarRecibos(String texto) {
        return buscarRecibos(texto, null, null, null);
    }

    public List<Object[]> buscarRecibos(String texto, java.util.Date inicio,
            java.util.Date finExclusivo, String medio) {
        return buscarRecibos(texto, inicio, finExclusivo, medio, null);
    }

    public List<Object[]> buscarRecibos(String texto, java.util.Date inicio,
            java.util.Date finExclusivo, String medio, Integer clienteId) {
        EntityManager em = getEntityManager();
        try {
            String filtro = texto == null ? "" : texto.trim().toLowerCase(java.util.Locale.ROOT);
            String jpql = "SELECT r.idRecibo, r.fecha, p.nombre, p.apellido, r.totalRecibo, r.tipo "
                    + "FROM Recibo r LEFT JOIN r.cliente c LEFT JOIN c.persona p "
                    + "WHERE LOWER(r.tipo) = 'venta' ";
            Long id = null;
            try {
                String numerico = filtro.toUpperCase(java.util.Locale.ROOT)
                        .replace("RC-", "").replaceAll("[^0-9]", "");
                if (!numerico.isEmpty() && filtro.matches("(?i)(rc-)?[0-9]+")) {
                    id = Long.valueOf(numerico);
                }
            } catch (NumberFormatException ignore) {
                // El texto se interpreta como nombre de cliente.
            }
            if (id != null) {
                jpql += "AND r.idRecibo = :id ";
            } else if (!filtro.isEmpty()) {
                jpql += "AND (LOWER(COALESCE(p.nombre, '')) LIKE :texto "
                        + "OR LOWER(COALESCE(p.apellido, '')) LIKE :texto "
                        + "OR LOWER(CONCAT(CONCAT(COALESCE(p.nombre, ''), ' '), COALESCE(p.apellido, ''))) LIKE :texto "
                        + "OR (r.cliente IS NULL AND :textoFinal LIKE :texto)) ";
            }
            if (clienteId != null) jpql += clienteId == 0 ? "AND r.cliente IS NULL " : "AND c.idCliente = :clienteId ";
            if (inicio != null) jpql += "AND r.fecha >= :inicio ";
            if (finExclusivo != null) jpql += "AND r.fecha < :fin ";
            if (medio != null) {
                jpql += "AND EXISTS (SELECT pago FROM ReciboMetodoPago pago "
                        + "WHERE pago.recibo = r AND pago.metodoPago.nombre = :medio) ";
            }
            jpql += "ORDER BY r.fecha DESC, r.idRecibo DESC";
            javax.persistence.TypedQuery<Object[]> query = em.createQuery(jpql, Object[].class);
            if (id != null) query.setParameter("id", id);
            else if (!filtro.isEmpty()) {
                query.setParameter("texto", "%" + filtro + "%");
                query.setParameter("textoFinal", "consumidor final");
            }
            if (clienteId != null && clienteId != 0) query.setParameter("clienteId", clienteId);
            if (inicio != null) query.setParameter("inicio", inicio);
            if (finExclusivo != null) query.setParameter("fin", finExclusivo);
            if (medio != null) query.setParameter("medio", medio);
            return query.setMaxResults(500).getResultList();
        } finally {
            em.close();
        }
    }
}