-- Socios que ya tenía el gimnasio. No cuentan como altas nuevas.
ALTER TABLE socios ADD COLUMN importado INTEGER NOT NULL DEFAULT 0 CHECK (importado IN (0, 1));
-- Día hasta el que habían pagado antes de usar el programa. No es un cobro: no suma ingresos.
ALTER TABLE socios ADD COLUMN vigente_hasta TEXT;

DROP VIEW web_socios;
CREATE VIEW web_socios AS SELECT id_negocio, id_socio AS id_registro, json_object(
    'numero', numero, 'nombre', nombre, 'telefono', telefono, 'correo', correo,
    'observaciones', observaciones, 'activo', activo, 'creado_utc', creado_utc, 'version', version,
    'importado', importado, 'vigente_hasta', vigente_hasta) AS datos
FROM socios;

-- Lo que ya esperaba en la cola se completa con las columnas nuevas.
UPDATE cola_web SET datos = json_insert(datos, '$.importado', 0, '$.vigente_hasta', NULL) WHERE tabla = 'socios';
