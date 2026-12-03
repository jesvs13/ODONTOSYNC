-- Fase 7. Ejecutar UNA vez, con respaldo y Tomcat detenido. MySQL 8.0.
USE odontosync;
ALTER TABLE saas_planes ADD COLUMN limite_administradores SMALLINT UNSIGNED NOT NULL DEFAULT 1,
 ADD COLUMN limite_recepcionistas SMALLINT UNSIGNED NOT NULL DEFAULT 1,
 ADD COLUMN prestaciones INT UNSIGNED NOT NULL DEFAULT 31,
 ADD CHECK (limite_administradores BETWEEN 1 AND 1000), ADD CHECK (limite_recepcionistas<=1000), ADD CHECK (prestaciones<=31);
UPDATE saas_planes SET limite_administradores=CASE WHEN nombre='Empresarial' THEN 2 ELSE 1 END,
 limite_recepcionistas=CASE WHEN nombre='Empresarial' THEN 5 WHEN nombre='Profesional' THEN 2 ELSE 1 END,
 prestaciones=CASE WHEN nombre='Básico' THEN 0 ELSE 31 END;
ALTER TABLE saas_suscripciones ADD COLUMN limite_administradores SMALLINT UNSIGNED NULL,
 ADD COLUMN limite_recepcionistas SMALLINT UNSIGNED NULL,
 ADD COLUMN limite_odontologos SMALLINT UNSIGNED NULL,
 ADD COLUMN prestaciones INT UNSIGNED NULL;
-- Los contratos anteriores no tenían restricciones efectivas. Mantener todos los módulos y al menos los cupos ya usados.
UPDATE saas_suscripciones s JOIN saas_planes p ON p.id=s.id_plan
 SET s.limite_administradores=GREATEST(p.limite_administradores,(SELECT COUNT(*) FROM usuarios u JOIN roles r ON r.id_rol=u.id_rol WHERE u.id_clinica=s.id_clinica AND u.estado='ACTIVO' AND r.nombre='ADMINISTRADOR')),
 s.limite_recepcionistas=GREATEST(p.limite_recepcionistas,(SELECT COUNT(*) FROM usuarios u JOIN roles r ON r.id_rol=u.id_rol WHERE u.id_clinica=s.id_clinica AND u.estado='ACTIVO' AND r.nombre='RECEPCIONISTA')),
 s.limite_odontologos=GREATEST(p.limite_odontologos,(SELECT COUNT(*) FROM usuarios u JOIN roles r ON r.id_rol=u.id_rol LEFT JOIN odontologos o ON o.id_usuario=u.id_usuario AND o.id_clinica=u.id_clinica WHERE u.id_clinica=s.id_clinica AND r.nombre='ODONTOLOGO' AND (u.estado='ACTIVO' OR o.estado='ACTIVO'))), s.prestaciones=31;
ALTER TABLE saas_suscripciones MODIFY limite_administradores SMALLINT UNSIGNED NOT NULL,
 MODIFY limite_recepcionistas SMALLINT UNSIGNED NOT NULL, MODIFY limite_odontologos SMALLINT UNSIGNED NOT NULL,
 MODIFY prestaciones INT UNSIGNED NOT NULL;
-- No cambia precios, fechas, cobros ni estados de usuarios.
