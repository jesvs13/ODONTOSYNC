-- Paquete 97. La tabla ya existe en la base de datos original.
-- Ejecutar una vez como administrador de MySQL. No modifica datos ni esquema.
GRANT INSERT, UPDATE ON odontosync.bloqueos_agenda TO 'odontosync_app'@'localhost';
SHOW GRANTS FOR 'odontosync_app'@'localhost';
