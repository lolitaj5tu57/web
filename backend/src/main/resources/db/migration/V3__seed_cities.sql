-- Ensure city names are unique.
ALTER TABLE cities ADD CONSTRAINT cities_name_unique UNIQUE (name);

-- City centres; ST_MakePoint takes longitude first, then latitude.
INSERT INTO cities (name, location) VALUES
    ('Tallinn', ST_SetSRID(ST_MakePoint(24.7536, 59.4370), 4326)::geography),
    ('Tartu', ST_SetSRID(ST_MakePoint(26.7290, 58.3776), 4326)::geography),
    ('Narva', ST_SetSRID(ST_MakePoint(28.1791, 59.3797), 4326)::geography),
    ('Pärnu', ST_SetSRID(ST_MakePoint(24.4971, 58.3859), 4326)::geography),
    ('Kohtla-Järve', ST_SetSRID(ST_MakePoint(27.2731, 59.3986), 4326)::geography),
    ('Jõhvi', ST_SetSRID(ST_MakePoint(27.4211, 59.3592), 4326)::geography),
    ('Viljandi', ST_SetSRID(ST_MakePoint(25.5900, 58.3639), 4326)::geography),
    ('Rakvere', ST_SetSRID(ST_MakePoint(26.3558, 59.3464), 4326)::geography),
    ('Haapsalu', ST_SetSRID(ST_MakePoint(23.5414, 58.9431), 4326)::geography),
    ('Kuressaare', ST_SetSRID(ST_MakePoint(22.5039, 58.2481), 4326)::geography);
