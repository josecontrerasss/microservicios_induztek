DELETE FROM equipo
WHERE id_instalacion IN (
    SELECT id FROM instalacion WHERE codigo IN ('SE-IND-102', 'SE-MDN-01', 'SE-MDN-02')
);

DELETE FROM visita
WHERE id_instalacion IN (
    SELECT id FROM instalacion WHERE codigo IN ('SE-IND-102', 'SE-MDN-01', 'SE-MDN-02')
);

DELETE FROM instalacion
WHERE codigo IN ('SE-IND-102', 'SE-MDN-01', 'SE-MDN-02');
