-- Ejecutar con administrador de MySQL sobre la BD local, antes de iniciar la nueva versión.
USE odontosync;
CREATE TABLE IF NOT EXISTS ux_encuestas (
    id_clinica INT UNSIGNED NOT NULL,
    id_usuario INT UNSIGNED NOT NULL,
    fecha DATE NOT NULL,
    satisfaccion TINYINT UNSIGNED NOT NULL,
    recomendacion TINYINT UNSIGNED NOT NULL,
    facilidad TINYINT UNSIGNED NOT NULL,
    PRIMARY KEY (id_clinica,id_usuario,fecha),
    INDEX idx_ux_clinica_fecha (id_clinica,fecha),
    CONSTRAINT fk_ux_clinica FOREIGN KEY (id_clinica) REFERENCES clinicas(id_clinica),
    CONSTRAINT fk_ux_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario) ON DELETE CASCADE,
    CONSTRAINT chk_ux_csat CHECK (satisfaccion BETWEEN 1 AND 5),
    CONSTRAINT chk_ux_nps CHECK (recomendacion BETWEEN 0 AND 10),
    CONSTRAINT chk_ux_ces CHECK (facilidad BETWEEN 1 AND 7)
) ENGINE=InnoDB;
