-- Ejecutar en la base que usa VetPro. Compatible con el SQL previo de pruebas.
ALTER TABLE cuentacorrientemovimiento
    ADD COLUMN IF NOT EXISTS fechaVencimiento DATE NULL AFTER fechaMovimiento,
    ADD COLUMN IF NOT EXISTS capitalFinanciado DECIMAL(10,2) NULL AFTER fechaVencimiento;

CREATE TABLE IF NOT EXISTS cuentacorriente_imputacion (
    idMovimientoPago INT NOT NULL,
    idMovimientoDeuda INT NOT NULL,
    capitalAplicado DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    interesAplicado DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    PRIMARY KEY (idMovimientoPago, idMovimientoDeuda),
    KEY idx_cc_imputacion_deuda (idMovimientoDeuda),
    CONSTRAINT fk_cc_imputacion_pago FOREIGN KEY (idMovimientoPago)
        REFERENCES cuentacorrientemovimiento (idMovimiento),
    CONSTRAINT fk_cc_imputacion_deuda FOREIGN KEY (idMovimientoDeuda)
        REFERENCES cuentacorrientemovimiento (idMovimiento),
    CONSTRAINT chk_cc_imputacion_importes CHECK (
        capitalAplicado >= 0 AND interesAplicado >= 0
        AND (capitalAplicado > 0 OR interesAplicado > 0)
        AND idMovimientoPago <> idMovimientoDeuda)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS cuentacorriente_cargo_mora (
    idMovimientoDeuda INT NOT NULL,
    tramo TINYINT UNSIGNED NOT NULL,
    idMovimientoCargo INT NOT NULL,
    capitalBase DECIMAL(10,2) NOT NULL,
    porcentajeAplicado DECIMAL(7,4) NOT NULL,
    PRIMARY KEY (idMovimientoDeuda, tramo),
    UNIQUE KEY uq_cc_mora_movimiento_cargo (idMovimientoCargo),
    CONSTRAINT fk_cc_mora_deuda FOREIGN KEY (idMovimientoDeuda)
        REFERENCES cuentacorrientemovimiento (idMovimiento),
    CONSTRAINT fk_cc_mora_cargo FOREIGN KEY (idMovimientoCargo)
        REFERENCES cuentacorrientemovimiento (idMovimiento),
    CONSTRAINT chk_cc_mora_datos CHECK (
        tramo IN (1, 2) AND capitalBase > 0 AND porcentajeAplicado > 0
        AND idMovimientoCargo <> idMovimientoDeuda)
) ENGINE=InnoDB;

INSERT INTO configuracion (clave, descripcion, valor) VALUES
    ('CC_PLAZO_PAGO_DIAS', 'Días desde la venta hasta el vencimiento', '30'),
    ('CC_MORA_PRIMER_TRAMO_DIAS', 'Días de atraso del primer tramo', '30'),
    ('CC_MORA_SEGUNDO_TRAMO_DIAS', 'Días de atraso del segundo tramo', '60'),
    ('CC_MORA_SUSPENSION_DIAS', 'Días de atraso para suspender el crédito', '90'),
    ('CC_MORA_PRIMER_TRAMO_PORC', 'Porcentaje del primer tramo', '0'),
    ('CC_MORA_SEGUNDO_TRAMO_PORC', 'Porcentaje total del segundo tramo', '0')
ON DUPLICATE KEY UPDATE valor = configuracion.valor;
