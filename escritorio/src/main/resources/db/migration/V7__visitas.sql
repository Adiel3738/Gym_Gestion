-- Precio de la visita suelta; es null hasta que el administrador lo define.
ALTER TABLE negocios ADD COLUMN precio_visita_centavos INTEGER CHECK (precio_visita_centavos > 0);

-- Una visita es de un socio, o es una visita suelta con nombre y pago. El día es local (AAAA-MM-DD).
CREATE TABLE visitas (
    id_visita      TEXT PRIMARY KEY,
    id_negocio     TEXT NOT NULL REFERENCES negocios(id_negocio),
    id_socio       TEXT REFERENCES socios(id_socio),
    nombre         TEXT,
    id_pago        TEXT UNIQUE REFERENCES pagos(id_pago),
    id_usuario     TEXT NOT NULL REFERENCES usuarios(id_usuario),
    dia            TEXT NOT NULL,
    registrada_utc TEXT NOT NULL,
    CHECK ((id_socio IS NULL) = (id_pago IS NOT NULL)),
    CHECK ((id_socio IS NULL) = (nombre IS NOT NULL))
);
CREATE INDEX idx_visitas_dia ON visitas (id_negocio, dia);
CREATE INDEX idx_visitas_socio ON visitas (id_socio, registrada_utc);

CREATE TRIGGER visitas_sin_cambios BEFORE UPDATE ON visitas
BEGIN SELECT RAISE(ABORT, 'Una visita registrada no se puede modificar'); END;
CREATE TRIGGER visitas_sin_borrado BEFORE DELETE ON visitas
BEGIN SELECT RAISE(ABORT, 'Una visita registrada no se puede borrar'); END;
