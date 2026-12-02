USE odontosync;
CREATE TABLE IF NOT EXISTS satisfaccion_pacientes (
 id_cita INT UNSIGNED NOT NULL PRIMARY KEY,
 id_clinica INT UNSIGNED NOT NULL,
 token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
 invitada_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 vence_en DATETIME NOT NULL,
 respondida_en DATETIME NULL,
 atencion TINYINT UNSIGNED NULL, espera TINYINT UNSIGNED NULL,
 trato TINYINT UNSIGNED NULL, organizacion TINYINT UNSIGNED NULL,
 satisfaccion TINYINT UNSIGNED NULL, recomendacion TINYINT UNSIGNED NULL,
 INDEX idx_satisfaccion_clinica_fecha (id_clinica,invitada_en),
 FOREIGN KEY (id_cita) REFERENCES citas(id_cita),
 FOREIGN KEY (id_clinica) REFERENCES clinicas(id_clinica),
 CHECK ((respondida_en IS NULL AND atencion IS NULL AND espera IS NULL AND trato IS NULL AND organizacion IS NULL AND satisfaccion IS NULL AND recomendacion IS NULL) OR
 (respondida_en IS NOT NULL AND atencion IS NOT NULL AND espera IS NOT NULL AND trato IS NOT NULL AND organizacion IS NOT NULL AND satisfaccion IS NOT NULL AND recomendacion IS NOT NULL AND atencion BETWEEN 1 AND 5 AND espera BETWEEN 1 AND 5 AND trato BETWEEN 1 AND 5 AND organizacion BETWEEN 1 AND 5 AND satisfaccion BETWEEN 1 AND 5 AND recomendacion BETWEEN 0 AND 10))
) ENGINE=InnoDB;
