-- Una visita equivocada no se borra: queda anulada, con quién y por qué, y deja de contar.
-- Las sueltas se cancelan junto con su cobro.
DROP VIEW web_visitas;
ALTER TABLE visitas ADD COLUMN anulada_utc TEXT;
ALTER TABLE visitas ADD COLUMN anulada_por TEXT REFERENCES usuarios(id_usuario);
ALTER TABLE visitas ADD COLUMN motivo_anulacion TEXT;

DROP TRIGGER visitas_sin_cambios;
CREATE TRIGGER visitas_sin_cambios BEFORE UPDATE ON visitas
WHEN OLD.anulada_utc IS NOT NULL OR OLD.id_socio IS NULL
  OR NEW.anulada_utc IS NULL OR NEW.anulada_por IS NULL OR NEW.motivo_anulacion IS NULL
  OR NEW.id_visita IS NOT OLD.id_visita OR NEW.id_negocio IS NOT OLD.id_negocio OR NEW.id_socio IS NOT OLD.id_socio
  OR NEW.nombre IS NOT OLD.nombre OR NEW.id_pago IS NOT OLD.id_pago OR NEW.id_usuario IS NOT OLD.id_usuario
  OR NEW.dia IS NOT OLD.dia OR NEW.registrada_utc IS NOT OLD.registrada_utc
BEGIN SELECT RAISE(ABORT, 'Una visita registrada solo se puede anular'); END;

DROP INDEX idx_visitas_dia;
CREATE INDEX idx_visitas_dia ON visitas (id_negocio, dia, id_socio, id_pago, registrada_utc, anulada_utc);

CREATE VIEW web_visitas AS SELECT id_negocio, id_visita AS id_registro, json_object(
    'id_socio', id_socio, 'nombre', nombre, 'id_pago', id_pago, 'id_usuario', id_usuario,
    'dia', dia, 'registrada_utc', registrada_utc, 'anulada_utc', anulada_utc, 'anulada_por', anulada_por,
    'motivo_anulacion', motivo_anulacion) AS datos
FROM visitas;
CREATE TRIGGER web_visitas_cambio AFTER UPDATE ON visitas
BEGIN INSERT INTO cola_web (id_negocio, tabla, id_registro, datos)
    SELECT id_negocio, 'visitas', id_registro, datos FROM web_visitas WHERE id_registro = NEW.id_visita; END;

-- Lo que ya esperaba en la cola se completa con las columnas nuevas.
UPDATE cola_web SET datos = json_insert(datos, '$.anulada_utc', NULL, '$.anulada_por', NULL, '$.motivo_anulacion', NULL)
WHERE tabla = 'visitas';

-- Carpeta de este equipo, como una USB o la de Google Drive, donde se deja otra copia.
CREATE TABLE copia_externa (
    id_negocio TEXT PRIMARY KEY REFERENCES negocios(id_negocio),
    carpeta    TEXT NOT NULL,
    ultima_utc TEXT
);
