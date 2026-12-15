CREATE TABLE negocios (
    id_negocio  TEXT PRIMARY KEY,
    nombre      TEXT NOT NULL CHECK (length(trim(nombre)) > 0),
    telefono    TEXT,
    creado_utc  TEXT NOT NULL
);

CREATE TABLE socios (
    id_socio      TEXT PRIMARY KEY,
    id_negocio    TEXT NOT NULL REFERENCES negocios(id_negocio),
    numero        INTEGER NOT NULL CHECK (numero > 0),
    nombre        TEXT NOT NULL CHECK (length(trim(nombre)) > 0),
    telefono      TEXT,
    correo        TEXT,
    observaciones TEXT,
    activo        INTEGER NOT NULL DEFAULT 1 CHECK (activo IN (0, 1)),
    creado_utc    TEXT NOT NULL,
    UNIQUE (id_negocio, numero)
);

CREATE INDEX idx_socios_nombre ON socios (id_negocio, nombre);
CREATE INDEX idx_socios_telefono ON socios (id_negocio, telefono);
