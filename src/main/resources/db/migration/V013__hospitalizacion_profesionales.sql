-- Trazabilidad por etapa. No se inventan profesionales para ingresos/altas históricos.
ALTER TABLE hospitalizacion
    ADD COLUMN idVeterinarioPrevisto INT NULL,
    ADD COLUMN idVeterinarioAlta INT NULL,
    ADD COLUMN idUsuarioIngreso INT NULL,
    ADD COLUMN idUsuarioAlta INT NULL,
    ADD CONSTRAINT fk_hosp_vet_previsto FOREIGN KEY (idVeterinarioPrevisto) REFERENCES usuario(idUsuario),
    ADD CONSTRAINT fk_hosp_vet_alta FOREIGN KEY (idVeterinarioAlta) REFERENCES usuario(idUsuario),
    ADD CONSTRAINT fk_hosp_usuario_ingreso FOREIGN KEY (idUsuarioIngreso) REFERENCES usuario(idUsuario),
    ADD CONSTRAINT fk_hosp_usuario_alta FOREIGN KEY (idUsuarioAlta) REFERENCES usuario(idUsuario);
-- Los pendientes y cancelados tienen el profesional previsto en idVeterinario.
-- Se conserva mediante el acceso compatible de la entidad, sin modificar registros históricos.
