-- Un contacto puede estar en varios grupos. Se copian los grupos que ya
-- tenían; la columna contactos.grupo_id queda sin uso (se borrará en una
-- versión futura: quitar una llave foránea no se escribe igual en MySQL,
-- TiDB y H2).
CREATE TABLE contacto_grupos (
    contacto_id BIGINT NOT NULL,
    grupo_id    BIGINT NOT NULL,
    PRIMARY KEY (contacto_id, grupo_id),
    CONSTRAINT fk_contacto_grupos_contacto FOREIGN KEY (contacto_id) REFERENCES contactos (id) ON DELETE CASCADE,
    CONSTRAINT fk_contacto_grupos_grupo FOREIGN KEY (grupo_id) REFERENCES grupos (id) ON DELETE CASCADE
);

INSERT INTO contacto_grupos (contacto_id, grupo_id)
SELECT id, grupo_id FROM contactos WHERE grupo_id IS NOT NULL;

UPDATE contactos SET grupo_id = NULL;

-- Teléfonos y correos adicionales (el principal sigue en contactos).
CREATE TABLE contacto_telefonos (
    contacto_id BIGINT      NOT NULL,
    posicion    INT         NOT NULL,
    valor       VARCHAR(20) NOT NULL,
    etiqueta    VARCHAR(20) NOT NULL,
    PRIMARY KEY (contacto_id, posicion),
    CONSTRAINT fk_contacto_telefonos_contacto FOREIGN KEY (contacto_id) REFERENCES contactos (id) ON DELETE CASCADE
);

CREATE TABLE contacto_correos (
    contacto_id BIGINT       NOT NULL,
    posicion    INT          NOT NULL,
    valor       VARCHAR(120) NOT NULL,
    etiqueta    VARCHAR(20)  NOT NULL,
    PRIMARY KEY (contacto_id, posicion),
    CONSTRAINT fk_contacto_correos_contacto FOREIGN KEY (contacto_id) REFERENCES contactos (id) ON DELETE CASCADE
);

-- Papelera: un contacto borrado guarda la fecha y se puede recuperar durante
-- 30 días; después se borra de verdad.
ALTER TABLE contactos ADD COLUMN eliminado_en DATETIME(6);
CREATE INDEX ix_contactos_usuario_eliminado ON contactos (usuario_id, eliminado_en);
