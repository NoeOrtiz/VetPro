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

    public enum Causa {
        CONTEO("Conteo físico"),
        MERMA("Merma"),
        VENCIMIENTO("Vencimiento"),
        CORRECCION_ENTRADA("Corrección de entrada"),
        CORRECCION_SALIDA("Corrección de salida");

        private final String etiqueta;

        Causa(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        @Override
        public String toString() {
            return etiqueta;
        }
    }

    public record Saldo(int cantidad, Long ultimoMovimiento) { }

    public static boolean puedeAjustar() {
        SesionUsuario sesion = SesionUsuario.getInstancia();
        return sesion.getUsuario() != null && sesion.puede("FormStockProducto")
                && sesion.puede("FormStockProducto.AJUSTAR");
    }

    public Saldo consultar(int idProducto) {
        exigirPermiso();
        // El dialecto MySQL 8 emite FOR SHARE para PESSIMISTIC_READ.
        // FOR UPDATE también funciona en MariaDB y mantiene consistente la lectura del saldo.
        return tx.runInTx(em -> saldo(em, producto(em, idProducto)));
    }

    public void ajustar(int idProducto, Saldo observado, Causa causa, int cantidad, String motivo) {
        Integer idUsuario = exigirPermiso();
        String detalle = motivo == null ? "" : motivo.trim();
        if (causa == null || detalle.isEmpty()) {
            throw new IllegalArgumentException("Indicá la causa y el motivo del ajuste.");
        }
        String observacion = causa + " — " + detalle;
        if (observacion.length() > 255) {
            throw new IllegalArgumentException("El motivo del ajuste es demasiado largo.");
        }

        tx.runInTx(em -> {
            Producto producto = producto(em, idProducto);
            Saldo actual = saldo(em, producto);
            if (!actual.equals(observado)) {
                throw new IllegalStateException("El stock cambió. Volvé a abrir el ajuste para consultar el saldo actualizado.");
            }
            int resultante = calcularSaldo(actual.cantidad(), causa, cantidad);
            if (resultante == actual.cantidad()) {
                throw new IllegalArgumentException("La cantidad coincide con el stock actual.");
            }
            long diferencia = (long) resultante - actual.cantidad();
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
            movimiento.setStockDespues(resultante);
            movimiento.setObservacion(observacion);
            producto.setStock(resultante);
            em.persist(movimiento);
            return null;
        });
    }

    public static int calcularSaldo(int actual, Causa causa, int cantidad) {
        if (causa == null || cantidad < 0 || (causa != Causa.CONTEO && cantidad == 0)) {
            throw new IllegalArgumentException("Ingresá una cantidad válida.");
        }
        long resultante = switch (causa) {
            case CONTEO -> cantidad;
            case CORRECCION_ENTRADA -> (long) actual + cantidad;
            case MERMA, VENCIMIENTO, CORRECCION_SALIDA -> (long) actual - cantidad;
        };
        if (resultante < 0 || resultante > Integer.MAX_VALUE
                || Math.abs(resultante - actual) > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("La cantidad excede las existencias o el rango permitido.");
        }
        return (int) resultante;
    }

    private static Saldo saldo(EntityManager em, Producto producto) {
        Long ultimo = em.createQuery("SELECT MAX(m.idStockMovimiento) FROM StockMovimiento m "
                + "WHERE m.producto.idProducto = :id", Long.class)
                .setParameter("id", producto.getIdProducto()).getSingleResult();
        return new Saldo(Objects.requireNonNullElse(producto.getStock(), 0), ultimo);
    }

    private static Producto producto(EntityManager em, int id) {
        Producto producto = em.find(Producto.class, id, LockModeType.PESSIMISTIC_WRITE);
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
