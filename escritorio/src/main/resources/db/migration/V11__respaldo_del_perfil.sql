-- El perfil del gimnasio y el nombre guardado en la bitácora también se suben a la web.
DROP VIEW web_negocios;
CREATE VIEW web_negocios AS SELECT id_negocio, id_negocio AS id_registro, json_object(
    'nombre', nombre, 'telefono', telefono, 'direccion', direccion, 'logo', logo,
    'precio_visita_centavos', precio_visita_centavos, 'creado_utc', creado_utc, 'version_perfil', version_perfil) AS datos
FROM negocios;

DROP VIEW web_auditoria;
CREATE VIEW web_auditoria AS SELECT id_negocio, id_evento AS id_registro, json_object(
    'id_usuario', id_usuario, 'nombre_usuario', nombre_usuario, 'accion', accion, 'id_registro', id_registro,
    'detalle', detalle, 'fecha_utc', fecha_utc) AS datos
FROM auditoria;

-- Lo que ya esperaba en la cola se completa: el servidor rechaza un registro al que le falta una columna.
UPDATE cola_web SET datos = json_insert(datos, '$.direccion', NULL, '$.logo', NULL, '$.version_perfil', 1)
WHERE tabla = 'negocios';
UPDATE cola_web SET datos = json_insert(datos, '$.nombre_usuario',
    (SELECT nombre_usuario FROM auditoria WHERE id_evento = cola_web.id_registro))
WHERE tabla = 'auditoria';
INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'negocios', id_registro, datos FROM web_negocios;
