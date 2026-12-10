-- Tokens para recuperar la contraseña por correo. Solo se guarda el hash
-- SHA-256 del token: quien lea la base no puede usar los enlaces.
CREATE TABLE tokens_recuperacion (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id BIGINT      NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expira_en  DATETIME(6) NOT NULL,
    usado_en   DATETIME(6),
    creado_en  DATETIME(6) NOT NULL,
    CONSTRAINT uk_tokens_recuperacion_hash UNIQUE (token_hash),
    CONSTRAINT fk_tokens_recuperacion_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
);
