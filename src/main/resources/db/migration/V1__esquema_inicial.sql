-- Esquema inicial de la agenda (v2). Compatible con MySQL 8 y con H2 en modo MySQL.
-- Cada contacto y cada grupo pertenecen a un usuario; al borrar la cuenta se
-- borran sus datos en cascada.

CREATE TABLE roles (
    id     BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(30) NOT NULL,
    CONSTRAINT uk_roles_nombre UNIQUE (nombre)
);

INSERT INTO roles (nombre) VALUES ('ROLE_USER'), ('ROLE_ADMIN');

CREATE TABLE usuarios (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre                VARCHAR(50)  NOT NULL,
    apellido              VARCHAR(50)  NOT NULL,
    telefono              VARCHAR(20),
    username              VARCHAR(50)  NOT NULL,
    email                 VARCHAR(120) NOT NULL,
    password              VARCHAR(100) NOT NULL,
    terminos_version      VARCHAR(20)  NOT NULL,
    terminos_aceptados_en DATETIME(6)  NOT NULL,
    creado_en             DATETIME(6)  NOT NULL,
    actualizado_en        DATETIME(6)  NOT NULL,
    CONSTRAINT uk_usuarios_username UNIQUE (username),
    CONSTRAINT uk_usuarios_email UNIQUE (email)
);

CREATE TABLE usuario_roles (
    usuario_id BIGINT NOT NULL,
    rol_id     BIGINT NOT NULL,
    PRIMARY KEY (usuario_id, rol_id),
    CONSTRAINT fk_usuario_roles_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_usuario_roles_rol FOREIGN KEY (rol_id) REFERENCES roles (id)
);

CREATE TABLE grupos (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id BIGINT      NOT NULL,
    nombre     VARCHAR(40) NOT NULL,
    creado_en  DATETIME(6) NOT NULL,
    CONSTRAINT uk_grupos_usuario_nombre UNIQUE (usuario_id, nombre),
    CONSTRAINT fk_grupos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
);

CREATE TABLE contactos (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    usuario_id       BIGINT       NOT NULL,
    grupo_id         BIGINT,
    nombre           VARCHAR(80)  NOT NULL,
    telefono         VARCHAR(20),
    email            VARCHAR(120),
    fecha_nacimiento DATE,
    direccion        VARCHAR(150),
    notas            VARCHAR(500),
    favorito         BOOLEAN      NOT NULL DEFAULT FALSE,
    creado_en        DATETIME(6)  NOT NULL,
    actualizado_en   DATETIME(6)  NOT NULL,
    CONSTRAINT fk_contactos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_contactos_grupo FOREIGN KEY (grupo_id) REFERENCES grupos (id) ON DELETE SET NULL
);

CREATE INDEX ix_contactos_usuario_nombre ON contactos (usuario_id, nombre);
