-- Los reportes leen solo el índice, sin recorrer las tablas completas.
DROP INDEX idx_visitas_dia;
CREATE INDEX idx_visitas_dia ON visitas (id_negocio, dia, id_socio, id_pago, registrada_utc);
CREATE INDEX idx_pagos_fecha ON pagos (id_negocio, cobrado_utc);
