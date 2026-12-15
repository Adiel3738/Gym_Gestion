-- Cada alta o cambio deja aquí su evento, en la misma transacción, hasta que el servidor confirma que lo guardó.
CREATE TABLE cola_web (
    secuencia   INTEGER PRIMARY KEY AUTOINCREMENT,
    id_evento   TEXT NOT NULL UNIQUE DEFAULT (lower(hex(randomblob(16)))),
    id_negocio  TEXT NOT NULL,
    tabla       TEXT NOT NULL,
    id_registro TEXT NOT NULL,
    datos       TEXT NOT NULL,
    creado_utc  TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ', 'now'))
);

-- La clave solo permite enviar registros de este gimnasio; no permite consultarlos.
CREATE TABLE conexion_web (
    id_negocio        TEXT PRIMARY KEY REFERENCES negocios(id_negocio),
    direccion         TEXT NOT NULL,
    clave             TEXT NOT NULL,
    ultima_subida_utc TEXT
);

-- Lo que se envía de cada tabla. Las contraseñas y los códigos nunca salen del equipo.
-- Para cambiar una columna de estas tablas hay que volver a crear antes su vista.
CREATE VIEW web_negocios AS SELECT id_negocio, id_negocio AS id_registro, json_object(
    'nombre', nombre, 'telefono', telefono, 'precio_visita_centavos', precio_visita_centavos,
    'creado_utc', creado_utc) AS datos
FROM negocios;
CREATE VIEW web_usuarios AS SELECT id_negocio, id_usuario AS id_registro, json_object(
    'nombre', nombre, 'acceso', acceso, 'rol', rol, 'activo', activo, 'creado_utc', creado_utc) AS datos
FROM usuarios;
CREATE VIEW web_socios AS SELECT id_negocio, id_socio AS id_registro, json_object(
    'numero', numero, 'nombre', nombre, 'telefono', telefono, 'correo', correo,
    'observaciones', observaciones, 'activo', activo, 'creado_utc', creado_utc, 'version', version) AS datos
FROM socios;
CREATE VIEW web_planes AS SELECT id_negocio, id_plan AS id_registro, json_object(
    'nombre', nombre, 'precio_centavos', precio_centavos, 'duracion', duracion, 'activo', activo,
    'creado_utc', creado_utc, 'version', version) AS datos
FROM planes;
CREATE VIEW web_pagos AS SELECT id_negocio, id_pago AS id_registro, json_object(
    'folio', folio, 'concepto', concepto, 'total_centavos', total_centavos, 'forma', forma,
    'id_usuario', id_usuario, 'cobrado_utc', cobrado_utc, 'cancelado_utc', cancelado_utc,
    'cancelado_por', cancelado_por, 'motivo_cancelacion', motivo_cancelacion) AS datos
FROM pagos;
CREATE VIEW web_membresias AS SELECT id_negocio, id_membresia AS id_registro, json_object(
    'id_socio', id_socio, 'id_plan', id_plan, 'id_pago', id_pago, 'inicio', inicio, 'vence', vence,
    'dia_corte', dia_corte) AS datos
FROM membresias;
CREATE VIEW web_visitas AS SELECT id_negocio, id_visita AS id_registro, json_object(
    'id_socio', id_socio, 'nombre', nombre, 'id_pago', id_pago, 'id_usuario', id_usuario,
    'dia', dia, 'registrada_utc', registrada_utc) AS datos
FROM visitas;
CREATE VIEW web_auditoria AS SELECT id_negocio, id_evento AS id_registro, json_object(
    'id_usuario', id_usuario, 'accion', accion, 'id_registro', id_registro, 'detalle', detalle,
    'fecha_utc', fecha_utc) AS datos
FROM auditoria;

CREATE TRIGGER web_negocios_alta AFTER INSERT ON negocios
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'negocios', id_registro, datos FROM web_negocios WHERE id_registro = NEW.id_negocio; END;
CREATE TRIGGER web_negocios_cambio AFTER UPDATE ON negocios
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'negocios', id_registro, datos FROM web_negocios WHERE id_registro = NEW.id_negocio; END;
CREATE TRIGGER web_usuarios_alta AFTER INSERT ON usuarios
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'usuarios', id_registro, datos FROM web_usuarios WHERE id_registro = NEW.id_usuario; END;
CREATE TRIGGER web_usuarios_cambio AFTER UPDATE OF nombre, acceso, rol, activo ON usuarios
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'usuarios', id_registro, datos FROM web_usuarios WHERE id_registro = NEW.id_usuario; END;
CREATE TRIGGER web_socios_alta AFTER INSERT ON socios
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'socios', id_registro, datos FROM web_socios WHERE id_registro = NEW.id_socio; END;
CREATE TRIGGER web_socios_cambio AFTER UPDATE ON socios
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'socios', id_registro, datos FROM web_socios WHERE id_registro = NEW.id_socio; END;
CREATE TRIGGER web_planes_alta AFTER INSERT ON planes
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'planes', id_registro, datos FROM web_planes WHERE id_registro = NEW.id_plan; END;
CREATE TRIGGER web_planes_cambio AFTER UPDATE ON planes
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'planes', id_registro, datos FROM web_planes WHERE id_registro = NEW.id_plan; END;
CREATE TRIGGER web_pagos_alta AFTER INSERT ON pagos
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'pagos', id_registro, datos FROM web_pagos WHERE id_registro = NEW.id_pago; END;
CREATE TRIGGER web_pagos_cambio AFTER UPDATE ON pagos
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'pagos', id_registro, datos FROM web_pagos WHERE id_registro = NEW.id_pago; END;
CREATE TRIGGER web_membresias_alta AFTER INSERT ON membresias
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'membresias', id_registro, datos FROM web_membresias WHERE id_registro = NEW.id_membresia; END;
CREATE TRIGGER web_visitas_alta AFTER INSERT ON visitas
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'visitas', id_registro, datos FROM web_visitas WHERE id_registro = NEW.id_visita; END;
CREATE TRIGGER web_auditoria_alta AFTER INSERT ON auditoria
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'auditoria', id_registro, datos FROM web_auditoria WHERE id_registro = NEW.id_evento; END;

-- Lo registrado antes de esta versión también se envía.
INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'negocios', id_registro, datos FROM web_negocios;
INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'usuarios', id_registro, datos FROM web_usuarios;
INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'socios', id_registro, datos FROM web_socios;
INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'planes', id_registro, datos FROM web_planes;
INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'pagos', id_registro, datos FROM web_pagos;
INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'membresias', id_registro, datos FROM web_membresias;
INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'visitas', id_registro, datos FROM web_visitas;
INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'auditoria', id_registro, datos FROM web_auditoria;
