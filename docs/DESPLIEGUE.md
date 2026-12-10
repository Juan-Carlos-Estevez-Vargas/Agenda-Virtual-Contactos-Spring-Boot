# Despliegue

AgendeX se publica como un `.jar` con Java 21, MySQL 8 y un proxy con HTTPS
delante (Nginx, Caddy o el balanceador del proveedor). Diagrama en
[DIAGRAMAS.md](DIAGRAMAS.md#integración-y-despliegue).

## Requisitos

- Java 21 (Temurin u otra distribución).
- MySQL 8 con una base vacía y un usuario solo para la app (no `root`).
- Un dominio con certificado TLS en el proxy.

## Variables de entorno

| Variable | Dónde va | Pública | Para qué |
| --- | --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Servidor | sí | `prod` en producción; sin valor arranca `dev` con H2 |
| `DB_URL` | Servidor | no | `jdbc:mysql://host:3306/agenda_virtual_contactos?serverTimezone=UTC` |
| `DB_USUARIO` | Servidor | no | Usuario de MySQL de la app |
| `DB_PASSWORD` | Secretos del proveedor | no | Contraseña de ese usuario |
| `PORT` | Servidor | sí | Puerto HTTP (por defecto 9090) |
| `ZONA_HORARIA` | Servidor | sí | Zona para los cumpleaños (por defecto `America/Bogota`) |
| `FORZAR_HTTPS` | Servidor | sí | `true` por defecto en `prod`: redirige a HTTPS |

Las privadas van solo en los secretos del proveedor o en un `.env` fuera del
repo (ver [`.env.example`](../.env.example)), nunca en el código.

## Montarlo desde cero

1. Crear la base y su usuario con permisos solo sobre ella:

   ```sql
   CREATE DATABASE agenda_virtual_contactos CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
   CREATE USER 'agenda'@'%' IDENTIFIED BY '<contraseña larga>';
   GRANT ALL PRIVILEGES ON agenda_virtual_contactos.* TO 'agenda'@'%';
   ```

2. Armar el `.jar`: `./mvnw -B verify` (deja `target/agenda-virtual-contactos-<versión>.jar`),
   o descargarlo del release.
3. Arrancar con las variables: `java -jar agenda-virtual-contactos-<versión>.jar`.
   Flyway crea las tablas y los roles al primer arranque.
4. Configurar el proxy para que envíe `X-Forwarded-Proto` y `X-Forwarded-For`
   (la app los lee con `server.forward-headers-strategy=native`).
5. Comprobar `https://<dominio>/actuator/health` → `{"status":"UP"}`.

## Pasar de la versión 1 a la 2

La versión 2 usa un esquema nuevo (Flyway) y no puede reutilizar las tablas
que Hibernate generaba en la 1. Para migrar datos reales:

1. Exportar los contactos de la v1 con una consulta a CSV (columnas
   `nombre,telefono,email,fecha_nacimiento`).
2. Arrancar la v2 sobre una base nueva y crear las cuentas.
3. Cada persona importa su CSV en **Contactos → Importar**.

## Versiones

Se sigue [SemVer](https://semver.org/lang/es/) a partir de los commits
(ver [CONTRIBUTING.md](../CONTRIBUTING.md#mensajes-de-commit)). Antes del tag
se sube la versión en `pom.xml`. Después de cada despliegue:

```bash
git tag v2.0.0
git push origin v2.0.0
```

El flujo `release.yml` publica el release con las notas agrupadas; luego se
pasa el resumen al [CHANGELOG](../CHANGELOG.md). Diagrama en
[DIAGRAMAS.md](DIAGRAMAS.md#versiones-y-releases).

## Volver a la versión anterior

1. Detener la app y arrancar el `.jar` del release anterior.
2. Si la versión nueva traía una migración, restaurar la copia de la base
   tomada justo antes del despliegue: Flyway no deshace migraciones solo.
3. Abrir un issue con lo que falló antes de volver a intentar.

## Copias de seguridad

- Diarias con `mysqldump --single-transaction agenda_virtual_contactos`,
  guardadas fuera del servidor y cifradas, durante 30 días.
- Una copia extra antes de cada despliegue.
- Cada mes se prueba restaurar una copia en una base aparte y arrancar la app
  contra ella.
