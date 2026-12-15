-- Agenda independiente de peluquería: los turnos históricos conservan sus referencias.
ALTER TABLE peluqueria ADD COLUMN horaFinServicio TIME NULL,
 ADD COLUMN responsableAtencion VARCHAR(255) NULL;
