ALTER TABLE visitas
    ADD COLUMN anulada_utc DATETIME(6),
    ADD COLUMN anulada_por CHAR(36),
    ADD COLUMN motivo_anulacion VARCHAR(500);
