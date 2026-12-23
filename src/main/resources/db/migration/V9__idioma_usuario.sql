-- Idioma de cada cuenta, para escribirle los correos en su idioma.
ALTER TABLE usuarios ADD COLUMN idioma VARCHAR(5) NOT NULL DEFAULT 'es';
