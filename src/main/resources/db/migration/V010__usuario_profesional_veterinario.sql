-- Ejecutar sobre una copia de respaldo antes de usar en producción.
ALTER TABLE usuario ADD COLUMN profesional_veterinario TINYINT(1) NULL DEFAULT NULL;
UPDATE usuario u JOIN rol r ON r.idRol = u.idRol SET u.profesional_veterinario = CASE WHEN LOWER(TRIM(r.nombreRol)) IN ('veterinario','veterinarios') THEN 1 ELSE 0 END WHERE u.profesional_veterinario IS NULL;
