ALTER TABLE instalacion DROP INDEX uk_instalacion_codigo;
ALTER TABLE instalacion ADD CONSTRAINT uk_instalacion_cliente_codigo UNIQUE (id_cliente, codigo);
ALTER TABLE asignacion ADD COLUMN fecha_visita DATE NULL;
