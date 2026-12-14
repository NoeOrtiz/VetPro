-- Reserva de procedimientos en la agenda compartida. Los registros históricos permanecen sin vínculo.
ALTER TABLE procedimiento ADD COLUMN idSlot BIGINT NULL,
    ADD CONSTRAINT uk_procedimiento_slot UNIQUE (idSlot),
    ADD CONSTRAINT fk_procedimiento_slot FOREIGN KEY (idSlot) REFERENCES agenda_slot(idSlot);
