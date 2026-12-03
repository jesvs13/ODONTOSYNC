-- Fase 4.1: ejecutar UNA VEZ, con Tomcat detenido y respaldo previo.
-- Antes de ALTER: ejecutar los dos SELECT y comprobar que no devuelvan filas.
USE odontosync;
SELECT LOWER(SUBSTRING_INDEX(correo,'@',1)) AS usuario, COUNT(*) AS cantidad
FROM usuarios GROUP BY usuario HAVING COUNT(*)>1;
SELECT id_usuario,correo FROM usuarios
WHERE NOT REGEXP_LIKE(LOWER(SUBSTRING_INDEX(correo,'@',1)), '^[a-z0-9][a-z0-9._+-]{0,149}$','c');
-- El correo histórico se conserva como alias interno. No se presume que sea un buzón real.
ALTER TABLE usuarios
  ADD COLUMN usuario_acceso VARCHAR(150) GENERATED ALWAYS AS (LOWER(SUBSTRING_INDEX(correo,'@',1))) STORED,
  ADD COLUMN correo_contacto VARCHAR(150) NULL,
  ADD COLUMN correo_verificado_en DATETIME NULL,
  ADD UNIQUE KEY uq_usuario_acceso_global (usuario_acceso),
  ADD UNIQUE KEY uq_usuario_contacto_global (correo_contacto);
-- Los enlaces anteriores quedan invalidados; nuevos enlaces quedan asociados a la versión de credenciales.
ALTER TABLE password_reset_tokens ADD COLUMN version_credencial BIGINT NOT NULL DEFAULT -1,
  ADD COLUMN solo_prueba BOOLEAN NOT NULL DEFAULT TRUE;
SELECT id_usuario,id_clinica,usuario_acceso,correo_contacto,correo_verificado_en FROM usuarios ORDER BY id_clinica,id_usuario;
