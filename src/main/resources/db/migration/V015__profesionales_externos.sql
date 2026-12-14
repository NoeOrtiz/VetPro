-- V015: ejecutar únicamente donde todavía no se haya aplicado este esquema.
-- Si ya se creó manualmente la columna idAnestesiologoExterno, omitir el ALTER.
CREATE TABLE IF NOT EXISTS profesional_externo (
    idProfesionalExterno INT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(100) NOT NULL,
    apellido VARCHAR(100) NOT NULL,
    dni VARCHAR(15) NULL,
    matricula VARCHAR(50) NOT NULL,
    especialidad VARCHAR(100) NOT NULL,
    telefono VARCHAR(50) NULL,
    correoElectronico VARCHAR(150) NULL,
    activo TINYINT(1) NOT NULL DEFAULT 1,
    fechaAlta DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idProfesionalExterno),
    UNIQUE KEY uk_profesional_externo_dni (dni)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE procedimiento ADD COLUMN idAnestesiologoExterno INT NULL,
    ADD CONSTRAINT fk_procedimiento_anestesiologo_externo FOREIGN KEY (idAnestesiologoExterno)
    REFERENCES profesional_externo(idProfesionalExterno) ON DELETE RESTRICT ON UPDATE RESTRICT;
