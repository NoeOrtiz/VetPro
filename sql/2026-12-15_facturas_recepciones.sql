-- VetPro: relación entre facturas y recepciones.
-- Seleccionar la base de VetPro que se utiliza en NetBeans antes de ejecutar.
-- Hacer respaldo previo. No elimina ni modifica registros existentes.
CREATE TABLE IF NOT EXISTS compra_proveedor_recepcion (
    idCompraProveedor BIGINT NOT NULL,
    idCompraRecepcion BIGINT NOT NULL,
    PRIMARY KEY (idCompraProveedor, idCompraRecepcion),
    KEY idx_cpr_recepcion (idCompraRecepcion),
    CONSTRAINT fk_cpr_factura FOREIGN KEY (idCompraProveedor)
        REFERENCES compra_proveedor (idCompraProveedor),
    CONSTRAINT fk_cpr_recepcion FOREIGN KEY (idCompraRecepcion)
        REFERENCES compra_recepcion (idCompraRecepcion)
) ENGINE=InnoDB;

-- Verificación de saldos históricos (solo lectura, no corrige importes).
SELECT p.idProveedor, p.razonSocial,
       COALESCE(c.saldoActual,0) AS saldo_cuenta,
       COALESCE(f.saldo_facturas,0) AS saldo_facturas
FROM proveedor p
LEFT JOIN cuentacorriente_proveedor c ON c.idProveedor=p.idProveedor
LEFT JOIN (
    SELECT idProveedor, SUM(saldoPendiente) AS saldo_facturas
    FROM compra_proveedor WHERE estado <> 'ANULADA' GROUP BY idProveedor
) f ON f.idProveedor=p.idProveedor
WHERE COALESCE(c.saldoActual,0) <> COALESCE(f.saldo_facturas,0);
