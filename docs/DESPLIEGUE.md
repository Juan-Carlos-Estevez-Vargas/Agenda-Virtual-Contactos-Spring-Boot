# Despliegue

AgendeX se publica como un `.jar` (o la imagen del `Dockerfile`) con Java 21,
MySQL 8 y un proxy con HTTPS delante (Nginx, Caddy o el balanceador del proveedor). Diagrama en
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
| `COOKIE_SEGURA` | Servidor | sí | `true` por defecto en `prod`; solo se pone en `false` para probar el contenedor en local sin HTTPS |
| `TURNSTILE_SITE_KEY` | Servidor | sí (va al navegador) | Opcional: activa el CAPTCHA junto con la secreta |
| `TURNSTILE_SECRET_KEY` | Secretos del proveedor | no | Opcional: clave secreta de Turnstile |
| `URL_BASE` | Servidor | sí | URL pública, por ejemplo `https://agenda.midominio.com`; los enlaces de los correos salen de aquí |
| `CORREO_REMITENTE` | Servidor | sí | Dirección "De" de los correos, por ejemplo `no-responder@midominio.com` |
| `SPRING_MAIL_HOST` / `SPRING_MAIL_PORT` | Servidor | sí | Servidor SMTP (STARTTLS obligatorio); sin él no hay recuperación de contraseña, confirmación del correo ni aviso de cumpleaños |
| `SPRING_MAIL_USERNAME` | Servidor | no | Usuario SMTP |
| `SPRING_MAIL_PASSWORD` | Secretos del proveedor | no | Contraseña o API key SMTP |
| `ADMIN_USUARIOS` | Servidor | sí | Opcional: nombres de usuario con acceso al panel `/admin`, separados por comas. Se asigna el rol al arrancar; la persona debe volver a iniciar sesión |
| `SENTRY_DSN` | Servidor | sí | Opcional: DSN de un proyecto de Sentry. Con él se envían las excepciones sin atender y los log de error, sin datos personales ni cookies. Vacío = nada sale |
| `SENTRY_ENTORNO` | Servidor | no | Opcional: entorno que verás en Sentry (`produccion` por defecto) |
| `LIMITE_API` | Servidor | no | Opcional: peticiones por IP y por hora a la API REST (1000 por defecto) |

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

## Con Docker

En local, con MySQL incluido:

```bash
cp .env.example .env      # llena DB_PASSWORD
docker compose up --build # http://localhost:9090
```

`compose.yaml` arranca MySQL 8.4 sin puerto publicado y la app cuando la base
responde. La app corre con un usuario sin privilegios y el sistema de archivos
de solo lectura. En local apaga HTTPS y la cookie `Secure`; en un servidor,
pon un proxy con TLS delante y quita `FORZAR_HTTPS` y `COOKIE_SEGURA` del
servicio `app`.

Para producción basta la imagen: `docker build -t agendex .` y correrla con
las variables de arriba.

## En Render con TiDB Cloud

La versión pública corre gratis en [Render](https://render.com) (servicio web
Docker con el `Dockerfile`, rama `master`) con la base en
[TiDB Cloud](https://tidbcloud.com), compatible con MySQL.

1. En TiDB, crea la base `agenda_virtual_contactos` (Flyway no la crea).
2. En Render, define `SPRING_PROFILES_ACTIVE=prod`, `DB_URL`
   (`jdbc:mysql://<host-tidb>:4000/agenda_virtual_contactos?sslMode=VERIFY_IDENTITY&serverTimezone=UTC`),
   `DB_USUARIO`, `DB_PASSWORD`, `URL_BASE` y, si quieres CAPTCHA, las claves
   de Turnstile. La salud está en `/actuator/health`.
3. **Despliegue con cada release:** en Render, **Settings → Deploy Hook**,
   copia la URL y guárdala en GitHub como secreto del repositorio
   `RENDER_DEPLOY_HOOK` (**Settings → Secrets and variables → Actions**).
   Luego pon **Auto-Deploy** en **Off**: el flujo `release.yml` despliega el
   mismo commit del release, solo cuando el CI pasó.

El plan gratis se duerme tras 15 minutos sin visitas y tarda cerca de un
minuto en despertar.

## Activar el CAPTCHA y la recuperación de contraseña

1. **Turnstile:** en Cloudflare → Turnstile, crea un widget para tu dominio y
   copia la *site key* y la *secret key* en `TURNSTILE_SITE_KEY` y
   `TURNSTILE_SECRET_KEY`. Al reiniciar, el registro y la recuperación muestran
   el widget y la CSP permite `challenges.cloudflare.com`.
2. **Correo:** con un proveedor SMTP (Resend, Brevo, Amazon SES...) define
   `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`,
   `SPRING_MAIL_PASSWORD`, `CORREO_REMITENTE` (de un dominio verificado) y
   `URL_BASE`. Al reiniciar aparece "¿Olvidaste tu contraseña?" en el login y
   las cuentas nuevas deben confirmar su correo antes de usar la agenda (las
   que ya existían quedan confirmadas). Las cuentas que no lo confirman en 7
   días se borran solas cada día a las 3:00.

## Activar el monitoreo de errores

1. Crea un proyecto de tipo Java / Spring Boot en [sentry.io](https://sentry.io)
   (el plan gratuito alcanza) y copia su DSN.
2. Guárdalo en `SENTRY_DSN` (en Render, en *Environment*) y, si quieres,
   `SENTRY_ENTORNO`. Al reiniciar, cada error sin atender y cada log de nivel
   `ERROR` llega a Sentry con su traza y las últimas líneas de log como
   contexto. No se envían la IP, las cookies ni los datos de la persona
   (`send-default-pii: false`), ni los errores esperados (404 y validaciones).
3. En Sentry, crea una alerta para recibir un correo con cada error nuevo.

## Pasar de la versión 1 a la 2

La versión 2 usa un esquema nuevo (Flyway) y no puede reutilizar las tablas
que Hibernate generaba en la 1. Para migrar datos reales:

1. Exportar los contactos de la v1 con una consulta a CSV (columnas
   `nombre,telefono,email,fecha_nacimiento`).
2. Arrancar la v2 sobre una base nueva y crear las cuentas.
3. Cada persona importa su CSV en **Contactos → Importar**.

## Versiones

Se sigue [SemVer](https://semver.org/lang/es/) a partir de los commits
(ver [CONTRIBUTING.md](../CONTRIBUTING.md#mensajes-de-commit)). Cada despliegue
publica su release solo: al fusionar un PR en `master` y pasar el CI, el flujo
`release.yml` calcula la versión con `scripts/siguiente-version.mjs`, crea el
tag `vX.Y.Z` y el release con las notas agrupadas y el `.jar` que probó el CI,
y despliega ese commit en Render con el deploy hook.

| Commits desde el último tag | Versión |
| --- | --- |
| Alguno con `!` o `BREAKING CHANGE:` | sube la mayor (3.0.0) |
| Algún `feat` | sube la menor (2.1.0) |
| Solo `fix`, `docs`, `chore`, dependencias… | sube el parche (2.0.1) |

No hace falta subir tags a mano ni tocar la versión en `pom.xml`: el tag
manda. El primer release (v2.0.0) toma la versión del `pom.xml` y sus notas del
CHANGELOG. Si algo falla, se puede relanzar desde **Actions → Release → Run
workflow** sobre `master`; un commit que ya tiene tag no se publica dos veces.

El resumen de cada versión mayor se pasa luego al [CHANGELOG](../CHANGELOG.md). Diagrama en
[DIAGRAMAS.md](DIAGRAMAS.md#versiones-y-releases).

## Volver a la versión anterior

1. Detener la app y arrancar el `.jar` del release anterior. En Render basta
   con **Rollback** en el despliegue anterior de la pestaña **Deploys**.
2. Si la versión nueva traía una migración, restaurar la copia de la base
   tomada justo antes del despliegue: Flyway no deshace migraciones solo.
3. Abrir un issue con lo que falló antes de volver a intentar.

## Copias de seguridad

- Diarias con `mysqldump --single-transaction agenda_virtual_contactos`,
  guardadas fuera del servidor y cifradas, durante 30 días.
- Una copia extra antes de cada despliegue.
- Cada mes se prueba restaurar una copia en una base aparte y arrancar la app
  contra ella.
