-- Claves de acceso a la API REST. Solo se guarda el SHA-256 de la clave; el
-- prefijo (primeros caracteres) sirve para reconocerla en la lista.
CREATE TABLE tokens_api (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id    BIGINT       NOT NULL,
    nombre        VARCHAR(60)  NOT NULL,
    token_hash    VARCHAR(64)  NOT NULL,
    prefijo       VARCHAR(12)  NOT NULL,
    creado_en     DATETIME(6)  NOT NULL,
    ultimo_uso_en DATETIME(6),
    CONSTRAINT uk_tokens_api_hash UNIQUE (token_hash),
    CONSTRAINT fk_tokens_api_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
);
