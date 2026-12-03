-- Fase 4.2. Ejecutar una sola vez, con respaldo y Tomcat detenido.
USE odontosync;
ALTER TABLE password_reset_tokens ADD COLUMN activacion BOOLEAN NOT NULL DEFAULT FALSE;
-- Los enlaces de recuperación existentes conservan su finalidad y vigencia.
