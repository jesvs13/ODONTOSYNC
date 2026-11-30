-- Issue #39 / Paquete 95. MySQL 8.0. Ejecutar como administrador con Tomcat detenido.
-- Requiere migracion_recetas_estructuradas.sql ya instalada. Respaldar primero.
USE odontosync;
SELECT COUNT(*) AS recetas_antes FROM recetas;
ALTER TABLE recetas ADD COLUMN id_cita INT UNSIGNED NULL,
    ADD CONSTRAINT fk_receta_cita FOREIGN KEY (id_cita) REFERENCES citas(id_cita);
-- NULL exclusivamente para filas previas; el disparador protege nuevas altas incluso fuera de la aplicación.
DELIMITER $$
CREATE TRIGGER bi_recetas_cita_obligatoria BEFORE INSERT ON recetas FOR EACH ROW
BEGIN
    IF NEW.id_cita IS NULL OR NOT EXISTS (
        SELECT 1 FROM citas c
        JOIN estados_cita ec ON ec.id_estado_cita=c.id_estado_cita
        JOIN consultas co ON co.id_cita=c.id_cita AND co.id_odontologo=c.id_odontologo
        JOIN pacientes p ON p.id_paciente=c.id_paciente AND p.id_clinica=c.id_clinica
        JOIN odontologos o ON o.id_odontologo=c.id_odontologo AND o.id_clinica=c.id_clinica
        WHERE c.id_cita=NEW.id_cita AND c.id_paciente=NEW.id_paciente
          AND c.id_odontologo=NEW.id_odontologo AND ec.nombre='ATENDIDA'
          AND p.estado='ACTIVO' AND o.estado='ACTIVO'
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='La receta requiere una cita atendida y una consulta del mismo paciente y odontologo';
    END IF;
END$$
DELIMITER ;
GRANT SELECT ON odontosync.consultas TO 'odontosync_app'@'localhost';
GRANT SELECT ON odontosync.especialidades TO 'odontosync_app'@'localhost';
SHOW CREATE TABLE recetas;
SHOW TRIGGERS LIKE 'recetas';
SELECT COUNT(*) AS recetas_total, SUM(id_cita IS NULL) AS sin_cita, SUM(id_cita IS NOT NULL) AS vinculadas FROM recetas;
