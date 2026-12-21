-- Verificación del correo. Las cuentas que ya existían quedan verificadas
-- (antes no se pedía); las nuevas empiezan sin verificar si hay correo
-- configurado. email_pendiente guarda el correo nuevo mientras se confirma:
-- hasta entonces la cuenta sigue usando el anterior.
ALTER TABLE usuarios ADD COLUMN email_verificado BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE usuarios ADD COLUMN email_pendiente VARCHAR(120);

-- Enlaces de verificación. Igual que en la recuperación, solo se guarda el
-- SHA-256 del token.
CREATE TABLE tokens_verificacion (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id BIGINT       NOT NULL,
    token_hash VARCHAR(64)  NOT NULL,
    email      VARCHAR(120) NOT NULL,
    expira_en  DATETIME(6)  NOT NULL,
    creado_en  DATETIME(6)  NOT NULL,
    CONSTRAINT uk_tokens_verificacion_hash UNIQUE (token_hash),
    CONSTRAINT fk_tokens_verificacion_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
);
