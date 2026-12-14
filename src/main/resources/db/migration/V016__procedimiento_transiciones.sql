-- Registro independiente de cada transición clínica; no se reconstruyen datos anteriores.
CREATE TABLE IF NOT EXISTS procedimiento_transicion (
    idTransicion INT NOT NULL AUTO_INCREMENT,
    idProcedimiento INT NOT NULL,
    estadoAnterior VARCHAR(60) NOT NULL,
    estadoNuevo VARCHAR(60) NOT NULL,
    fechaHora DATETIME NOT NULL,
    idUsuario INT NOT NULL,
    usuario VARCHAR(255) NOT NULL,
    idProfesional INT NULL,
    profesional VARCHAR(255) NULL,
    detalle VARCHAR(2000) NULL,
    PRIMARY KEY (idTransicion),
    KEY idx_transicion_procedimiento (idProcedimiento),
    CONSTRAINT fk_transicion_procedimiento FOREIGN KEY (idProcedimiento) REFERENCES procedimiento(idProcedimiento) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
