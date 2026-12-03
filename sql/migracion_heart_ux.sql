-- Fase 5: ejecutar con respaldo, como administrador. Fechas de actividad: America/Lima.
USE odontosync;
CREATE TABLE IF NOT EXISTS ux_actividad_diaria (
 id_clinica INT UNSIGNED NOT NULL, id_usuario INT UNSIGNED NOT NULL,
 fecha DATE NOT NULL, modulo VARCHAR(32) NOT NULL, rol VARCHAR(24) NOT NULL,
 PRIMARY KEY(id_clinica,id_usuario,fecha,modulo), INDEX ix_ux_fecha(fecha,modulo,id_clinica)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS ux_intentos (
 id_clinica INT UNSIGNED NOT NULL, id_usuario INT UNSIGNED NOT NULL,
 intento CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 tarea VARCHAR(32) NOT NULL, fecha DATE NOT NULL,
 inicio_ms BIGINT NULL, fin_ms BIGINT NULL, resultado VARCHAR(12) NOT NULL,
 PRIMARY KEY(id_clinica,id_usuario,intento), INDEX ix_ux_intentos_fecha(fecha,tarea,id_clinica)
) ENGINE=InnoDB;
-- Sin FK hacia usuarios: borrar una cuenta no debe bloquearse por telemetría.
