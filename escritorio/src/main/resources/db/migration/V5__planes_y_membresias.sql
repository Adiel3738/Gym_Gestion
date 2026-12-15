-- El dinero se guarda en centavos enteros. Las fechas de vigencia son días locales (AAAA-MM-DD).
CREATE TABLE planes (
    id_plan         TEXT PRIMARY KEY,
    id_negocio      TEXT NOT NULL REFERENCES negocios(id_negocio),
    nombre          TEXT NOT NULL COLLATE NOCASE CHECK (length(trim(nombre)) > 0),
    precio_centavos INTEGER NOT NULL CHECK (precio_centavos > 0),
    meses           INTEGER NOT NULL CHECK (meses BETWEEN 1 AND 12),
    activo          INTEGER NOT NULL DEFAULT 1 CHECK (activo IN (0, 1)),
    creado_utc      TEXT NOT NULL,
    version         INTEGER NOT NULL DEFAULT 1,
    UNIQUE (id_negocio, nombre)
);

CREATE TABLE pagos (
    id_pago            TEXT PRIMARY KEY,
    id_negocio         TEXT NOT NULL REFERENCES negocios(id_negocio),
    folio              INTEGER NOT NULL CHECK (folio > 0),
    concepto           TEXT NOT NULL,
    total_centavos     INTEGER NOT NULL CHECK (total_centavos > 0),
    forma              TEXT NOT NULL CHECK (forma IN ('EFECTIVO', 'TRANSFERENCIA')),
    id_usuario         TEXT NOT NULL REFERENCES usuarios(id_usuario),
    cobrado_utc        TEXT NOT NULL,
    cancelado_utc      TEXT,
    cancelado_por      TEXT REFERENCES usuarios(id_usuario),
    motivo_cancelacion TEXT,
    UNIQUE (id_negocio, folio),
    CHECK ((cancelado_utc IS NULL) = (cancelado_por IS NULL)
       AND (cancelado_utc IS NULL) = (motivo_cancelacion IS NULL))
);

CREATE TABLE membresias (
    id_membresia TEXT PRIMARY KEY,
    id_negocio   TEXT NOT NULL REFERENCES negocios(id_negocio),
    id_socio     TEXT NOT NULL REFERENCES socios(id_socio),
    id_plan      TEXT NOT NULL REFERENCES planes(id_plan),
    id_pago      TEXT NOT NULL UNIQUE REFERENCES pagos(id_pago),
    inicio       TEXT NOT NULL,
    vence        TEXT NOT NULL,
    dia_corte    INTEGER NOT NULL CHECK (dia_corte BETWEEN 1 AND 31),
    CHECK (vence > inicio)
);
CREATE INDEX idx_membresias_socio ON membresias (id_socio, vence);

-- Un pago solo puede cancelarse, una vez. Lo demás no se modifica ni se borra.
CREATE TRIGGER pagos_sin_cambios BEFORE UPDATE ON pagos
WHEN OLD.cancelado_utc IS NOT NULL OR NEW.cancelado_utc IS NULL
  OR NEW.id_pago <> OLD.id_pago OR NEW.id_negocio <> OLD.id_negocio OR NEW.folio <> OLD.folio
  OR NEW.concepto <> OLD.concepto OR NEW.total_centavos <> OLD.total_centavos OR NEW.forma <> OLD.forma
  OR NEW.id_usuario <> OLD.id_usuario OR NEW.cobrado_utc <> OLD.cobrado_utc
BEGIN SELECT RAISE(ABORT, 'Un pago registrado no se puede modificar'); END;
CREATE TRIGGER pagos_sin_borrado BEFORE DELETE ON pagos
BEGIN SELECT RAISE(ABORT, 'Un pago registrado no se puede borrar'); END;
CREATE TRIGGER membresias_sin_cambios BEFORE UPDATE ON membresias
BEGIN SELECT RAISE(ABORT, 'Una membresía pagada no se puede modificar'); END;
CREATE TRIGGER membresias_sin_borrado BEFORE DELETE ON membresias
BEGIN SELECT RAISE(ABORT, 'Una membresía pagada no se puede borrar'); END;
