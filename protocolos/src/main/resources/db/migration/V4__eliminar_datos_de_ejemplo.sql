DELETE FROM medicion WHERE id_protocolo IN (SELECT id FROM protocolo WHERE id_equipo IN (1, 2, 3) OR numero IN ('PT-2025-0007', 'PT-2025-0008'));
DELETE FROM protocolo WHERE id_equipo IN (1, 2, 3) OR numero IN ('PT-2025-0007', 'PT-2025-0008');
