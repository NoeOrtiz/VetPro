-- Las columnas son anulables para preservar el circuito y duración desconocida de registros anteriores.
ALTER TABLE procedimiento
 ADD COLUMN duracionEstimadaMin INT NULL,
 ADD COLUMN tipoQuirurgico TINYINT(1) NULL,
 ADD COLUMN requiereAnestesia TINYINT(1) NULL;
