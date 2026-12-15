-- Copias normalizadas para buscar sin importar acentos, mayúsculas o espacios.
ALTER TABLE socios ADD COLUMN nombre_busqueda TEXT NOT NULL DEFAULT '';
ALTER TABLE socios ADD COLUMN telefono_busqueda TEXT NOT NULL DEFAULT '';
UPDATE socios SET nombre_busqueda = lower(nombre), telefono_busqueda = COALESCE(telefono, '');
DROP INDEX idx_socios_nombre;
DROP INDEX idx_socios_telefono;
CREATE INDEX idx_socios_nombre ON socios (id_negocio, nombre_busqueda);
