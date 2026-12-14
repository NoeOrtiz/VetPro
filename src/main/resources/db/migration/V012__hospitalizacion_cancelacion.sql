-- Migración aditiva. Los registros históricos conservan NULL.
-- Ejecutar primero sobre una copia de seguridad restaurada, antes de iniciar VetPRO.
ALTER TABLE hospitalizacion
    ADD COLUMN motivoCancelacion VARCHAR(500) NULL,
    ADD COLUMN fechaCancelacion DATETIME NULL,
    ADD COLUMN usuarioCancelacion INT NULL,
    ADD CONSTRAINT fk_hospitalizacion_usuario_cancelacion
        FOREIGN KEY (usuarioCancelacion) REFERENCES usuario(idUsuario);
