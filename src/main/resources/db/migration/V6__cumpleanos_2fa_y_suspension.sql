-- Aviso de cumpleaños por correo: cuántos días antes avisar (NULL = apagado).
ALTER TABLE usuarios ADD COLUMN aviso_cumpleanos_dias INT;

-- Verificación en dos pasos (TOTP, RFC 6238). El secreto se guarda en Base32.
ALTER TABLE usuarios ADD COLUMN totp_secreto VARCHAR(64);
ALTER TABLE usuarios ADD COLUMN totp_activo BOOLEAN NOT NULL DEFAULT FALSE;

-- Cuentas suspendidas por un administrador: no pueden iniciar sesión.
ALTER TABLE usuarios ADD COLUMN suspendido BOOLEAN NOT NULL DEFAULT FALSE;

-- Códigos de respaldo de la verificación en dos pasos. Solo el SHA-256.
CREATE TABLE codigos_respaldo (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id  BIGINT      NOT NULL,
    codigo_hash VARCHAR(64) NOT NULL,
    usado_en    DATETIME(6),
    CONSTRAINT fk_codigos_respaldo_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
);
CREATE INDEX ix_codigos_respaldo_usuario ON codigos_respaldo (usuario_id);
