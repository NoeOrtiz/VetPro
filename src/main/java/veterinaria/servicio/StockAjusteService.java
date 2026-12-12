package veterinaria.servicio;

import java.util.Date;
import java.util.Objects;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.entidad.Producto;
import veterinaria.entidad.StockMovimiento;
import veterinaria.entidad.StockMovimientoTipo;
import veterinaria.entidad.Usuario;
import veterinaria.util.SesionUsuario;

public final class StockAjusteService {

    private final TxRunner tx = new TxRunner();

    public record Saldo(int cantidad, Long ultimoMovimiento) { }

    public static boolean puedeAjustar() {
        SesionUsuario sesion = SesionUsuario.getInstancia();
        return sesion.getUsuario() != null && sesion.puede("FormStockProducto")
                && sesion.puede("FormStockProducto.AJUSTAR");
    }

    public Saldo consultar(int idProducto) {
        exigirPermiso();
        return tx.runInTx(em -> saldo(em, producto(em, idProducto, LockModeType.PESSIMISTIC_READ)));
    }

    public void ajustar(int idProducto, Saldo observado, int cantidad, String motivo) {
        Integer idUsuario = exigirPermiso();
        String detalle = motivo == null ? "" : motivo.trim();
        if (cantidad < 0 || detalle.isEmpty() || detalle.length() > 255) {
            throw new IllegalArgumentException("Ingresá un stock válido y un motivo de hasta 255 caracteres.");
        }

        tx.runInTx(em -> {
            Producto producto = producto(em, idProducto, LockModeType.PESSIMISTIC_WRITE);
            Saldo actual = saldo(em, producto);
            if (!actual.equals(observado)) {
                throw new IllegalStateException("El stock cambió. Volvé a abrir el ajuste para consultar el saldo actualizado.");
            }
            if (cantidad == actual.cantidad()) {
                throw new IllegalArgumentException("La cantidad coincide con el stock actual.");
            }
            long diferencia = (long) cantidad - actual.cantidad();
            if (Math.abs(diferencia) > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("El ajuste excede el rango permitido.");
            }
            Usuario usuario = em.find(Usuario.class, idUsuario);
            if (usuario == null || !usuario.isActivo()) {
                throw new SecurityException("La cuenta del operador debe estar activa.");
            }

            StockMovimiento movimiento = new StockMovimiento();
            movimiento.setProducto(producto);
            movimiento.setUsuario(usuario);
            movimiento.setFecha(new Date());
            movimiento.setTipo(diferencia > 0 ? StockMovimientoTipo.AJUSTE_POSITIVO
                    : StockMovimientoTipo.AJUSTE_NEGATIVO);
            movimiento.setCantidad((int) Math.abs(diferencia));
            movimiento.setStockAntes(actual.cantidad());
            movimiento.setStockDespues(cantidad);
            movimiento.setObservacion(detalle);
            producto.setStock(cantidad);
            em.persist(movimiento);
            return null;
        });
    }

    private static Saldo saldo(EntityManager em, Producto producto) {
        Long ultimo = em.createQuery("SELECT MAX(m.idStockMovimiento) FROM StockMovimiento m "
                + "WHERE m.producto.idProducto = :id", Long.class)
                .setParameter("id", producto.getIdProducto()).getSingleResult();
        return new Saldo(Objects.requireNonNullElse(producto.getStock(), 0), ultimo);
    }

    private static Producto producto(EntityManager em, int id, LockModeType bloqueo) {
        Producto producto = em.find(Producto.class, id, bloqueo);
        if (producto == null) {
            throw new IllegalArgumentException("El producto seleccionado ya no existe.");
        }
        return producto;
    }

    private static Integer exigirPermiso() {
        if (!puedeAjustar()) {
            throw new SecurityException("No tenés permiso para ajustar existencias.");
        }
        return SesionUsuario.getInstancia().getUsuario().getIdUsuario();
    }
}
