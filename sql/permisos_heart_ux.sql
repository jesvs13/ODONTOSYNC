-- Ejecutar como administrador MySQL; ajustar usuario/host si corresponde.
GRANT SELECT,INSERT,UPDATE ON odontosync.ux_actividad_diaria TO 'odontosync_app'@'localhost';
GRANT SELECT,INSERT,UPDATE ON odontosync.ux_intentos TO 'odontosync_app'@'localhost';
