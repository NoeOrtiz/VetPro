package veterinaria.servicio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import veterinaria.entidad.*;
import veterinaria.entidad.util.ProveedorItem;
import veterinaria.util.MoneyUtil;

/** Gasto pagado: registra una salida real sin crear facturas ni deuda. */
public final class EgresoCajaService {
    private final TxRunner tx = new TxRunner();

    public enum Categoria {
        SERVICIOS("Servicios"), ALQUILERES("Alquileres"), INSUMOS("Insumos"),
        MANTENIMIENTO("Mantenimiento"), HONORARIOS("Honorarios"),
        ADMINISTRATIVOS("Gastos administrativos"), OTROS("Otros");
        private final String etiqueta;
        Categoria(String etiqueta){this.etiqueta=etiqueta;}
        @Override public String toString(){return etiqueta;}
    }

    public record Datos(BigDecimal monto, String concepto, Integer proveedorId,
            String comprobante, LocalDate fecha, String observacion, CatalogoGastosService.Categoria categoria,
            Integer metodoPagoId) {
        // Compatibilidad con llamadas anteriores: efectivo y categoría Otros.
        public Datos(BigDecimal monto,String concepto,Integer proveedorId,String comprobante,LocalDate fecha,String observacion){
            this(monto,concepto,proveedorId,comprobante,fecha,observacion,CatalogoGastosService.inicial("OTROS"),null);
        }
        public Datos(BigDecimal monto,String concepto,Integer proveedorId,String comprobante,LocalDate fecha,String observacion,Categoria categoria,Integer metodoPagoId){
            this(monto,concepto,proveedorId,comprobante,fecha,observacion,categoria==null?null:CatalogoGastosService.inicial(categoria.name()),metodoPagoId);
        }
        public Datos {
            if (monto == null || monto.signum() <= 0) throw new IllegalArgumentException("Ingresá un importe mayor a cero.");
            monto = monto.setScale(2, RoundingMode.UNNECESSARY);
            concepto = Objects.toString(concepto, "").strip();
            comprobante = Objects.toString(comprobante, "").strip();
            observacion = Objects.toString(observacion, "").strip();
            if (concepto.isBlank()) throw new IllegalArgumentException("Ingresá el concepto del gasto.");
            if (proveedorId != null && proveedorId <= 0) proveedorId = null;
            if (categoria == null) throw new IllegalArgumentException("Seleccioná una categoría.");
            if (metodoPagoId != null && metodoPagoId <= 0) throw new IllegalArgumentException("Medio de pago inválido.");
        }

        public String descripcion(String proveedor) {
            StringBuilder texto = new StringBuilder("Gasto / egreso: ").append(concepto)
                    .append(" | Categoría: ").append(categoria.nombre()).append(" [ID ").append(categoria.codigo()).append("]");
            if (proveedorId != null) texto.append(" | Proveedor: ").append(proveedor).append(" (ID ").append(proveedorId).append(")");
            if (!comprobante.isBlank()) texto.append(" | Comprobante: ").append(comprobante);
            if (fecha != null) texto.append(" | Fecha: ").append(fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            if (!observacion.isBlank()) texto.append(" | Observación: ").append(observacion);
            if (texto.length() > 255) throw new IllegalArgumentException("El detalle completo admite hasta 255 caracteres. Acotá el concepto o la observación.");
            return texto.toString();
        }
    }

    public record EstadoCaja(Long idSesion, BigDecimal disponible) {}

    public EstadoCaja consultarDisponible() {
        return tx.runInTx(em -> {
            CajaSesion sesion = sesionAbierta(em, false);
            return new EstadoCaja(sesion.getIdCajaSesion(), efectivo(em, sesion, false));
        });
    }

    public List<ProveedorItem> consultarProveedores() {
        return tx.runInTx(em -> em.createQuery("SELECT p FROM Proveedor p LEFT JOIN FETCH p.persona WHERE LOWER(TRIM(p.estado)) = 'activo' ORDER BY p.razonSocial", Proveedor.class)
                .getResultList().stream().map(p -> new ProveedorItem(p.getIdProveedor(), nombre(p))).toList());
    }

    public List<MetodoPago> consultarMediosPago(){
        return tx.runInTx(em -> em.createQuery("SELECT m FROM MetodoPago m WHERE m.activo = true ORDER BY m.nombre",MetodoPago.class)
                .getResultList().stream().filter(m -> esMedioReal(m)).toList());
    }
    private static boolean esMedioReal(MetodoPago medio){
        if(medio==null||!medio.isActivo()||medio.getNombre()==null||medio.getNombre().isBlank())return false;
        String n=medio.getNombre().toLowerCase(java.util.Locale.ROOT).strip();
        return !n.contains("cuenta corriente") && !n.contains("cta cte");
    }

    public Long registrar(Datos datos, Usuario usuario, String clave, Long idSesion) {
        Objects.requireNonNull(datos);
        if (usuario == null || usuario.getIdUsuario() == null) throw new IllegalArgumentException("Usuario requerido.");
        if (clave == null || !clave.matches("EGRESO-[a-f0-9-]{36}")) throw new IllegalArgumentException("Clave de operación inválida.");
        boolean[] nuevo = {false};
        Long id = tx.runInTx(em -> {
            CajaSesion sesion = em.find(CajaSesion.class, idSesion, LockModeType.PESSIMISTIC_WRITE);
            if (sesion == null) throw new IllegalStateException("La sesión de Caja no existe.");
            Proveedor proveedor = datos.proveedorId()==null?null:em.find(Proveedor.class, datos.proveedorId());
            if (datos.proveedorId()!=null && proveedor == null) throw new IllegalStateException("El proveedor no existe.");
            String descripcion = datos.descripcion(proveedor==null?null:nombre(proveedor));
            CajaMovimiento previo = em.createQuery("SELECT m FROM CajaMovimiento m WHERE m.claveOperacion = :clave", CajaMovimiento.class)
                    .setParameter("clave", clave).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultStream().findFirst().orElse(null);
            if (previo != null) {
                if (previo.getMonto().compareTo(datos.monto()) != 0 || !descripcion.equals(previo.getDescripcion())
                        || !Objects.equals(previo.getUsuario().getIdUsuario(), usuario.getIdUsuario())
                        || (datos.metodoPagoId()!=null && (previo.getMetodoPago()==null
                            || !Objects.equals(previo.getMetodoPago().getIdMetodoPago(),datos.metodoPagoId()))))
                    throw new IllegalStateException("La operación ya fue utilizada para otro egreso.");
                return previo.getIdMovimiento();
            }
            CatalogoGastosService.validarActiva(em,datos.categoria());
            if (sesion.getEstado() != CajaSesion.Estado.ABIERTA) throw new IllegalStateException("La caja se cerró. Volvé al menú y abrí una nueva operación.");
            if (proveedor!=null && !"activo".equalsIgnoreCase(Objects.toString(proveedor.getEstado(), "").strip()))
                throw new IllegalStateException("El proveedor está inactivo.");
            Usuario registrado = em.find(Usuario.class, usuario.getIdUsuario());
            if (registrado == null || !registrado.isActivo()) throw new IllegalStateException("El usuario está inactivo.");
            MetodoPago medio = datos.metodoPagoId()!=null
                    ? em.find(MetodoPago.class,datos.metodoPagoId(),LockModeType.PESSIMISTIC_WRITE)
                    : em.createQuery("SELECT m FROM MetodoPago m WHERE m.activo = true AND m.afectaEfectivo = true AND LOWER(TRIM(m.nombre)) IN ('efectivo', 'pago efectivo') ORDER BY m.idMetodoPago", MetodoPago.class)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList().stream()
                    .sorted(java.util.Comparator.comparingInt(m -> "efectivo".equalsIgnoreCase(m.getNombre().trim()) ? 0 : 1))
                    .findFirst().orElseThrow(() -> new IllegalStateException("No hay un medio de pago Efectivo habilitado."));
            if(!esMedioReal(medio))throw new IllegalArgumentException("Seleccioná un medio de pago real y activo.");
            if(medio.isAfectaEfectivo()){
                BigDecimal disponible = efectivo(em, sesion, true);
                if (datos.monto().compareTo(disponible) > 0) throw new IllegalStateException("Efectivo insuficiente. Disponible: " + MoneyUtil.formatPesos(disponible));
            }
            CajaMovimiento movimiento = new CajaMovimiento();
            Date ahora = new Date();
            movimiento.setCajaSesion(sesion);
            movimiento.setTipoMovimiento(CajaMovimiento.TipoMovimiento.DEBITO);
            movimiento.setMonto(datos.monto());
            movimiento.setFecha(ahora);
            movimiento.setFechaHora(ahora);
            movimiento.setUsuario(registrado);
            movimiento.setMetodoPago(medio);
            movimiento.setAfectaEfectivo(medio.isAfectaEfectivo());
            movimiento.setDescripcion(descripcion);
            movimiento.setClaveOperacion(clave);
            movimiento.setAnulado(false);
            movimiento.setEliminado(false);
            em.persist(movimiento);
            em.flush();
            AuditoriaService.registrarOperacion(em,registrado,"EGRESO_CAJA","CajaMovimiento",movimiento.getIdMovimiento(),"CAJA",
                    "Registro de gasto / egreso | Importe: "+datos.monto()+" | Medio: "+medio.getNombre(),
                    null,descripcion);
            nuevo[0] = true;
            return movimiento.getIdMovimiento();
        });
        if (nuevo[0]) veterinaria.util.AuditoriaLogger.evento("EGRESO_CAJA", "movimientoId=" + id + " monto=" + datos.monto(), usuario);
        return id;
    }

    private static CajaSesion sesionAbierta(EntityManager em, boolean bloquear) {
        var q = em.createQuery("SELECT s FROM CajaSesion s WHERE s.estado = :estado ORDER BY s.fechaApertura DESC", CajaSesion.class)
                .setParameter("estado", CajaSesion.Estado.ABIERTA).setMaxResults(1);
        if (bloquear) q.setLockMode(LockModeType.PESSIMISTIC_WRITE);
        return q.getResultStream().findFirst().orElseThrow(() -> new IllegalStateException("Abrí la caja antes de registrar un egreso."));
    }

    public static BigDecimal efectivo(EntityManager em, CajaSesion sesion, boolean bloquear) {
        var q = em.createQuery("SELECT m FROM CajaMovimiento m WHERE m.cajaSesion.idCajaSesion = :id AND m.eliminado = false AND m.afectaEfectivo = true", CajaMovimiento.class)
                .setParameter("id", sesion.getIdCajaSesion());
        // MariaDB no admite FOR SHARE generado por MySQL8Dialect. Mantener lectura bloqueante con FOR UPDATE.
        if (bloquear) q.setLockMode(LockModeType.PESSIMISTIC_WRITE);
        BigDecimal saldo = sesion.getMontoInicial() == null ? BigDecimal.ZERO : sesion.getMontoInicial();
        for (CajaMovimiento m : q.getResultList()) {
            if (m.getTipoMovimiento() == CajaMovimiento.TipoMovimiento.CREDITO) saldo = saldo.add(m.getMonto());
            else if (m.getTipoMovimiento() == CajaMovimiento.TipoMovimiento.DEBITO) saldo = saldo.subtract(m.getMonto());
        }
        return saldo;
    }

    private static String nombre(Proveedor p) {
        String razon = Objects.toString(p.getRazonSocial(), "").strip();
        if (!razon.isBlank()) return razon;
        if (p.getPersona() != null) return (p.getPersona().getNombre() + " " + p.getPersona().getApellido()).strip();
        return "Proveedor " + p.getIdProveedor();
    }
}
