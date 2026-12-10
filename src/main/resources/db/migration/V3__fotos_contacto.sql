-- Foto opcional de cada contacto. Se guarda en la base (no en una carpeta
-- pública): solo el dueño puede verla, entra en las copias de seguridad y se
-- borra con el contacto. Es una miniatura JPEG de 256 x 256 sin metadatos.
ALTER TABLE contactos ADD COLUMN con_foto BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE fotos_contacto (
    contacto_id    BIGINT         NOT NULL PRIMARY KEY,
    contenido      VARBINARY(60000) NOT NULL,
    actualizado_en DATETIME(6)    NOT NULL,
    CONSTRAINT fk_fotos_contacto_contacto FOREIGN KEY (contacto_id) REFERENCES contactos (id) ON DELETE CASCADE
);
