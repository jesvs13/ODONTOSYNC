-- Fase 4, MySQL 8.0. Ejecutar con respaldo y Tomcat detenido como administrador.
USE odontosync;
CREATE TABLE IF NOT EXISTS saas_organizacion (
  id TINYINT UNSIGNED PRIMARY KEY CHECK (id=1), id_clinica INT UNSIGNED NOT NULL UNIQUE,
  FOREIGN KEY (id_clinica) REFERENCES clinicas(id_clinica)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS saas_planes (
  id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY, nombre VARCHAR(80) NOT NULL UNIQUE,
  precio DECIMAL(10,2) NOT NULL CHECK(precio>=0), limite_odontologos SMALLINT UNSIGNED NOT NULL CHECK(limite_odontologos>0),
  descripcion VARCHAR(255) NOT NULL, activo BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS saas_clientes (
  id_clinica INT UNSIGNED PRIMARY KEY, incorporada DATE NOT NULL,
  FOREIGN KEY (id_clinica) REFERENCES clinicas(id_clinica)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS saas_suscripciones (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, id_clinica INT UNSIGNED NOT NULL,
  id_plan INT UNSIGNED NOT NULL, precio DECIMAL(10,2) NOT NULL CHECK(precio>=0),
  inicio DATE NOT NULL, fin DATE NOT NULL, cancelada DATE NULL,
  creada_por INT UNSIGNED NOT NULL, creada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CHECK(fin>inicio), FOREIGN KEY(id_clinica) REFERENCES saas_clientes(id_clinica),
  FOREIGN KEY(id_plan) REFERENCES saas_planes(id), FOREIGN KEY(creada_por) REFERENCES usuarios(id_usuario),
  INDEX ix_saas_clinica_periodo(id_clinica,inicio,fin)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS saas_pagos (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, id_suscripcion BIGINT UNSIGNED NOT NULL,
  fecha DATE NOT NULL, monto DECIMAL(10,2) NOT NULL CHECK(monto>0), referencia VARCHAR(100) NOT NULL UNIQUE,
  metodo VARCHAR(30) NOT NULL, registrado_por INT UNSIGNED NOT NULL, creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY(id_suscripcion) REFERENCES saas_suscripciones(id), FOREIGN KEY(registrado_por) REFERENCES usuarios(id_usuario), INDEX ix_saas_pago_fecha(fecha)
) ENGINE=InnoDB;
INSERT IGNORE INTO roles(nombre,descripcion) VALUES ('SUPERADMIN','Administración empresarial OdontoSync');
INSERT IGNORE INTO saas_planes(nombre,precio,limite_odontologos,descripcion) VALUES
 ('Básico',49,2,'Consultorios independientes'),('Profesional',99,5,'Clínicas en crecimiento'),('Empresarial',199,20,'Centros odontológicos');
-- No registrar automáticamente las clínicas existentes como clientes de pago.
