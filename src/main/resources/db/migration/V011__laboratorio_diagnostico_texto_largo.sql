-- Aplicar a la base de VetPRO tras realizar un respaldo.
-- Amplía la capacidad de la columna existente sin eliminar registros.
ALTER TABLE laboratorio MODIFY COLUMN diagnostico LONGTEXT NULL;
