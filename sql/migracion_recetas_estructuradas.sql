-- OdontoSync | Issue #39 | MySQL 8.0.16+
-- Ejecutar con una cuenta administradora, respaldo previo y Tomcat detenido.
-- DDL y GRANT producen commits implicitos. No ejecutar el esquema base (odontosync.sql).
-- La tabla recetas y todas sus filas permanecen intactas.
USE odontosync;

-- 1. Verificacion previa. Guardar los totales para comparar al final.
SHOW CREATE TABLE recetas;
SELECT COUNT(*) AS recetas_antes FROM recetas;

-- 2. Detalle estructurado, en el orden indicado por el profesional.
-- El tipo de id_receta coincide con la PK INT UNSIGNED de recetas.
-- Sin detalles: receta historica en medicamentos/indicaciones de la cabecera.
-- Con detalles: medicamentos estructurados; indicaciones de cabecera generales.
-- El DAO futuro guardara cabecera y todos los detalles en una transaccion.
CREATE TABLE receta_detalle (
    id_receta_detalle BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    id_receta INT UNSIGNED NOT NULL,
    orden INT UNSIGNED NOT NULL,
    nombre VARCHAR(200) NOT NULL,
    concentracion VARCHAR(200) NOT NULL,
    presentacion VARCHAR(200) NOT NULL,
    dosis VARCHAR(200) NOT NULL,
    via_administracion VARCHAR(200) NOT NULL,
    frecuencia VARCHAR(200) NOT NULL,
    duracion VARCHAR(200) NOT NULL,
    cantidad_total VARCHAR(200) NOT NULL,
    indicaciones TEXT NOT NULL,
    CONSTRAINT uq_receta_detalle_orden UNIQUE (id_receta, orden),
    CONSTRAINT fk_receta_detalle_receta FOREIGN KEY (id_receta)
        REFERENCES recetas(id_receta) ON DELETE CASCADE,
    CONSTRAINT chk_receta_detalle_orden CHECK (orden > 0),
    CONSTRAINT chk_receta_detalle_indicaciones CHECK (CHAR_LENGTH(indicaciones) <= 5000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Minimo privilegio. No se habilitan UPDATE ni DELETE para la aplicacion.
GRANT SELECT, INSERT ON odontosync.receta_detalle
TO 'odontosync_app'@'localhost';

-- 4. Verificacion posterior: solo lectura.
SHOW CREATE TABLE receta_detalle;
SHOW INDEX FROM receta_detalle;
SELECT COUNT(*) AS recetas_total,
       COUNT(CASE WHEN NOT EXISTS (
           SELECT 1 FROM receta_detalle d WHERE d.id_receta = r.id_receta
       ) THEN 1 END) AS recetas_historicas,
       COUNT(CASE WHEN EXISTS (
           SELECT 1 FROM receta_detalle d WHERE d.id_receta = r.id_receta
       ) THEN 1 END) AS recetas_estructuradas,
       (SELECT COUNT(*) FROM receta_detalle) AS medicamentos_detalle
FROM recetas r;
SHOW GRANTS FOR 'odontosync_app'@'localhost';
