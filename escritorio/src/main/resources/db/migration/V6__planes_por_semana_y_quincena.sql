-- La duración deja de ser solo un número de meses.
ALTER TABLE planes ADD COLUMN duracion TEXT NOT NULL DEFAULT 'UN_MES'
    CHECK (duracion IN ('UNA_SEMANA', 'UNA_QUINCENA', 'UN_MES', 'DOS_MESES', 'TRES_MESES', 'SEIS_MESES', 'UN_ANO'));
UPDATE planes SET duracion = CASE meses WHEN 2 THEN 'DOS_MESES' WHEN 3 THEN 'TRES_MESES' WHEN 6 THEN 'SEIS_MESES'
                                        WHEN 12 THEN 'UN_ANO' ELSE 'UN_MES' END;
ALTER TABLE planes DROP COLUMN meses;
