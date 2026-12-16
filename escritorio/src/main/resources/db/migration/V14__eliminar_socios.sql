-- Los pagos siguen mostrando a quién se le cobró, así que el socio eliminado conserva su renglón, pero solo con su nombre.
-- Su número pasa a uno fuera de uso para que la siguiente lista pueda ocuparlo.
ALTER TABLE socios ADD COLUMN eliminado_utc TEXT;

DROP VIEW web_socios;
CREATE VIEW web_socios AS SELECT id_negocio, id_socio AS id_registro, json_object(
    'numero', numero, 'nombre', nombre, 'telefono', telefono, 'correo', correo,
    'observaciones', observaciones, 'activo', activo, 'creado_utc', creado_utc, 'version', version,
    'importado', importado, 'vigente_hasta', vigente_hasta, 'eliminado_utc', eliminado_utc) AS datos
FROM socios;

-- Lo que ya esperaba en la cola se completa con la columna nueva.
UPDATE cola_web SET datos = json_insert(datos, '$.eliminado_utc', NULL) WHERE tabla = 'socios';
