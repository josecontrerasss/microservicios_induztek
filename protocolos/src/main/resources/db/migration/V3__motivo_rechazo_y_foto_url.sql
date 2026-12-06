ALTER TABLE protocolo ADD COLUMN motivo_rechazo VARCHAR(255) NULL;
ALTER TABLE protocolo CHANGE foto_path foto_url VARCHAR(255) NULL;
UPDATE protocolo SET foto_url = NULL WHERE foto_url IS NOT NULL AND foto_url NOT LIKE '/api/protocolos/fotos/%';
