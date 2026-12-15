ALTER TABLE negocios ADD COLUMN direccion TEXT;
ALTER TABLE negocios ADD COLUMN logo TEXT;
ALTER TABLE negocios ADD COLUMN version_perfil INTEGER NOT NULL DEFAULT 1;

ALTER TABLE auditoria ADD COLUMN nombre_usuario TEXT;
