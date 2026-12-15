CREATE TABLE usuarios (
    id_usuario          TEXT PRIMARY KEY,
    id_negocio          TEXT NOT NULL REFERENCES negocios(id_negocio),
    nombre              TEXT NOT NULL CHECK (length(trim(nombre)) > 0),
    acceso              TEXT NOT NULL CHECK (acceso = lower(acceso)),
    hash_contrasena     TEXT NOT NULL,
    hash_recuperacion   TEXT,
    rol                 TEXT NOT NULL CHECK (rol IN ('ADMINISTRADOR', 'EMPLEADO')),
    activo              INTEGER NOT NULL DEFAULT 1 CHECK (activo IN (0, 1)),
    intentos_fallidos   INTEGER NOT NULL DEFAULT 0,
    bloqueado_hasta_utc TEXT,
    creado_utc          TEXT NOT NULL,
    version             INTEGER NOT NULL DEFAULT 1,
    UNIQUE (id_negocio, acceso)
);

CREATE TABLE auditoria (
    id_evento   TEXT PRIMARY KEY,
    id_negocio  TEXT NOT NULL REFERENCES negocios(id_negocio),
    id_usuario  TEXT NOT NULL REFERENCES usuarios(id_usuario),
    accion      TEXT NOT NULL,
    id_registro TEXT NOT NULL,
    detalle     TEXT NOT NULL,
    fecha_utc   TEXT NOT NULL
);
CREATE INDEX idx_auditoria_fecha ON auditoria (id_negocio, fecha_utc);

-- La bitácora solo admite registros nuevos.
CREATE TRIGGER auditoria_sin_cambios BEFORE UPDATE ON auditoria
BEGIN SELECT RAISE(ABORT, 'La bitácora no se puede modificar'); END;
CREATE TRIGGER auditoria_sin_borrado BEFORE DELETE ON auditoria
BEGIN SELECT RAISE(ABORT, 'La bitácora no se puede borrar'); END;
