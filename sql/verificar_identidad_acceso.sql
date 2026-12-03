-- Ejecutar antes de migracion_identidad_acceso.sql. Ambos SELECT deben devolver cero filas.
USE odontosync;
SELECT LOWER(SUBSTRING_INDEX(correo,'@',1)) AS usuario, COUNT(*) AS cantidad
FROM usuarios GROUP BY usuario HAVING COUNT(*)>1;
SELECT id_usuario,id_clinica FROM usuarios
WHERE NOT REGEXP_LIKE(LOWER(SUBSTRING_INDEX(correo,'@',1)), '^[a-z0-9][a-z0-9._+-]{0,149}$','c');
SELECT TABLE_NAME,COLUMN_NAME FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA=DATABASE() AND ((TABLE_NAME='usuarios' AND COLUMN_NAME IN ('usuario_acceso','correo_contacto','correo_verificado_en')) OR (TABLE_NAME='password_reset_tokens' AND COLUMN_NAME IN ('version_credencial','solo_prueba')));
-- La última consulta también debe estar vacía si la migración no se ha ejecutado.
