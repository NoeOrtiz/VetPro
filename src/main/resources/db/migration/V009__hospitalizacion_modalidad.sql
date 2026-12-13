-- NULL conserva la interpretación histórica como internación. Nueva modalidad por episodio.
ALTER TABLE hospitalizacion ADD COLUMN modalidad VARCHAR(32) NULL;
