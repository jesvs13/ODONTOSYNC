-- Ajustar la cuenta técnica si no es odontosync_app@localhost. No ejecutar como usuario de aplicación.
GRANT SELECT ON odontosync.saas_organizacion TO 'odontosync_app'@'localhost';
GRANT SELECT,INSERT,UPDATE ON odontosync.saas_planes TO 'odontosync_app'@'localhost';
GRANT SELECT,INSERT,UPDATE ON odontosync.saas_clientes TO 'odontosync_app'@'localhost';
GRANT SELECT,INSERT,UPDATE ON odontosync.saas_suscripciones TO 'odontosync_app'@'localhost';
GRANT SELECT,INSERT ON odontosync.saas_pagos TO 'odontosync_app'@'localhost';
GRANT INSERT (nombre,ruc,correo,telefono) ON odontosync.clinicas TO 'odontosync_app'@'localhost';
