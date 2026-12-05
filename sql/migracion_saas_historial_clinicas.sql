-- MySQL 8.x | Migración incremental de la base principal existente en Northflank.
-- Seleccionar la base real antes de ejecutar. Confirmar SELECT DATABASE(); y respaldar.
-- No crea ni selecciona una base, no reemplaza registros.
-- Si ya existe la tabla, comprobar SHOW CREATE TABLE antes de continuar.
CREATE TABLE IF NOT EXISTS saas_clinica_cambios (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  id_clinica INT UNSIGNED NOT NULL,
  nombre_anterior VARCHAR(150) NOT NULL,
  nombre_nuevo VARCHAR(150) NOT NULL,
  ruc_anterior VARCHAR(11) NULL,
  ruc_nuevo VARCHAR(11) NULL,
  correo_anterior VARCHAR(150) NULL,
  correo_nuevo VARCHAR(150) NULL,
  actor_id INT UNSIGNED NOT NULL,
  actor_nombre VARCHAR(255) NOT NULL,
  motivo VARCHAR(250) NOT NULL,
  cambiado_utc DATETIME(6) NOT NULL,
  CONSTRAINT fk_saas_historial_cliente FOREIGN KEY (id_clinica) REFERENCES saas_clientes(id_clinica),
  INDEX ix_saas_historial_clinica (id_clinica,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
