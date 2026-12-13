package veterinaria.servicio;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import veterinaria.entidad.CompraOrden;
import veterinaria.entidad.CompraOrdenEstado;
import veterinaria.persistencia.CompraOrdenDAO;
import veterinaria.entidad.CompraOrdenItem;
import veterinaria.entidad.CompraRecepcion;
import veterinaria.entidad.CompraRecepcionEstado;
import veterinaria.entidad.CompraRecepcionItem;
import veterinaria.entidad.Producto;
import veterinaria.entidad.Proveedor;
import veterinaria.entidad.Usuario;

public class CompraTxService {

    private final TxRunner txRunner = new TxRunner();

    public CompraOrden crearOrden(Proveedor proveedor, List<CompraOrdenItem> items, String observacion) throws Exception {
        if (proveedor == null || proveedor.getIdProveedor() == null) {
            throw new IllegalArgumentException("Proveedor requerido.");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("La orden debe tener al menos 1 ítem.");
        }

        return txRunner.runInTx((EntityManager em) -> {
            CompraOrden orden = new CompraOrden();
            orden.setFechaPedido(new Date());
            orden.setEstado(CompraOrdenEstado.BORRADOR);
            orden.setProveedor(em.getReference(Proveedor.class, proveedor.getIdProveedor()));
            orden.setObservacion(sanitizeObs(observacion));

            
            if (orden.getNumeroOrden() == null || orden.getNumeroOrden().trim().isEmpty()) {
                orden.setNumeroOrden(generarNumeroOrden(em));
            }

            em.persist(orden);

            for (CompraOrdenItem i : items) {
                validarItemOrden(i);

                CompraOrdenItem item = new CompraOrdenItem();
                item.setOrden(orden);
                item.setProducto(em.getReference(Producto.class, i.getProducto().getIdProducto()));
                item.setCantidad(i.getCantidad());
                item.setCostoUnitario(i.getCostoUnitario());
                item.setSubtotal(calcSubtotal(i.getCostoUnitario(), i.getCantidad()));
                em.persist(item);

                orden.getItems().add(item);
            }

            CompraOrdenDAO.registrarCambioEstado(em, orden, null, "Orden registrada");
            return orden;
        });
    }

    public CompraRecepcion confirmarRecepcion(
            CompraOrden orden,
            List<CompraRecepcionItem> itemsRecibidos,
            String numeroRemito,
            String numeroFactura,
            Usuario usuario) throws Exception {

        if (orden == null || orden.getIdCompraOrden() == null) {
            throw new IllegalArgumentException("Orden requerida.");
        }
        if (itemsRecibidos == null || itemsRecibidos.isEmpty()) {
            throw new IllegalArgumentException("La recepción debe tener al menos 1 ítem.");
        }

        CompraRecepcion recepcion = new CompraRecepcion();
        recepcion.setOrden(orden);
        recepcion.setFecha(new Date());
        recepcion.setEstado(CompraRecepcionEstado.CONFIRMADA);
        recepcion.setNumeroRemito(sanitizeDoc(numeroRemito));
        recepcion.setNumeroFactura(sanitizeDoc(numeroFactura));
        recepcion.setItems(new java.util.ArrayList<>(itemsRecibidos));
        new veterinaria.persistencia.CompraRecepcionDAO().crear(recepcion, usuario);
        return recepcion;
    }

    private void validarItemOrden(CompraOrdenItem i) {
        if (i == null) {
            throw new IllegalArgumentException("Ítem inválido.");
        }
        if (i.getProducto() == null || i.getProducto().getIdProducto() == null) {
            throw new IllegalArgumentException("Ítem inválido: producto requerido.");
        }
        if (i.getCantidad() == null || i.getCantidad() <= 0) {
            throw new IllegalArgumentException("Ítem inválido: cantidad.");
        }
        if (i.getCostoUnitario() == null || i.getCostoUnitario().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Ítem inválido: costo unitario.");
        }
    }

    private BigDecimal calcSubtotal(BigDecimal costo, Integer cantidad) {
        return costo.multiply(new BigDecimal(cantidad));
    }

    private String sanitizeObs(String obs) {
        if (obs == null) return null;
        String s = obs.trim();
        return s.isEmpty() ? null : (s.length() > 255 ? s.substring(0, 255) : s);
    }

    
    private String generarNumeroOrden(EntityManager em) {
        try {
            Long max = em.createQuery("SELECT COALESCE(MAX(o.idCompraOrden), 0) FROM CompraOrden o", Long.class)
                    .getSingleResult();
            long next = (max == null ? 1 : max + 1);
            return String.format("OC-%06d", next);
        } catch (Exception e) {
            return "OC-" + System.currentTimeMillis();
        }
    }

    private String sanitizeDoc(String doc) {
        if (doc == null) return null;
        String s = doc.trim();
        return s.isEmpty() ? null : (s.length() > 64 ? s.substring(0, 64) : s);
    }
}
