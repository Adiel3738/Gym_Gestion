-- Permite detectar que alguien más cambió al socio mientras se editaba.
ALTER TABLE socios ADD COLUMN version INTEGER NOT NULL DEFAULT 1;
CREATE INDEX idx_socios_alta ON socios (id_negocio, creado_utc);
