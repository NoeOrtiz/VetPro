-- Seleccioná en phpMyAdmin la base que utiliza VetPro antes de importar.
CREATE TABLE IF NOT EXISTS devolucion_venta (
    idDevolucion CHAR(36) NOT NULL,
    idRecibo BIGINT NOT NULL,
    idUsuario INT NOT NULL,
    fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    motivo VARCHAR(255) NOT NULL,
    importeTotal DECIMAL(10,2) NOT NULL,
    importeCuentaCorriente DECIMAL(10,2) NOT NULL,
    importeReintegro DECIMAL(10,2) NOT NULL,
    idMovimientoCaja BIGINT NULL,
    idMovimientoCuentaCorriente INT NULL,
    referencia VARCHAR(255) NULL,
    PRIMARY KEY (idDevolucion),
    KEY idx_devolucion_recibo (idRecibo),
    FOREIGN KEY (idRecibo) REFERENCES recibo (idRecibo),
    FOREIGN KEY (idUsuario) REFERENCES usuario (idUsuario),
    FOREIGN KEY (idMovimientoCaja) REFERENCES cajamovimiento (idMovimiento),
    FOREIGN KEY (idMovimientoCuentaCorriente) REFERENCES cuentacorrientemovimiento (idMovimiento)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS devolucion_venta_detalle (
    idDevolucion CHAR(36) NOT NULL,
    idReciboProductos BIGINT NOT NULL,
    cantidad INT NOT NULL,
    cantidadRepuesta INT NOT NULL,
    PRIMARY KEY (idDevolucion, idReciboProductos),
    KEY idx_devolucion_detalle_producto (idReciboProductos),
    FOREIGN KEY (idDevolucion) REFERENCES devolucion_venta (idDevolucion),
    FOREIGN KEY (idReciboProductos) REFERENCES reciboproductos (idReciboProductos)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
