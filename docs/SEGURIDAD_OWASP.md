# Seguridad

Estado de cada punto del plan general para la versión 2. Leyenda: ✅ cumplido ·
🟡 parcial · ❌ pendiente · ➖ no aplica. Diagrama en
[DIAGRAMAS.md](DIAGRAMAS.md#capas-de-seguridad).

| Punto | Estado | Cómo se cumple | Prueba |
| --- | --- | --- | --- |
| Ocultar API keys | ✅ | Solo la clave pública de Turnstile llega al navegador; la secreta y la del correo quedan en variables del servidor | `VerificadorCaptchaTest` |
| Eliminar secretos de git | ✅ | Configuración por variables de entorno; `.env` ignorado; `scripts/check-secrets.mjs --history` y sobre el `.jar` en CI | `ci.yml` |
| Autorización por fila (dueño) | ✅ | Toda consulta filtra por `usuario_id` (`findByIdAndUsuarioId`); el perfil no lleva id en la URL; lo ajeno responde 404 | `SeguridadTest` |
| Encriptar datos sensibles | 🟡 | Contraseñas con bcrypt; el cifrado en reposo depende de MySQL o del disco del proveedor | — |
| Bloquear manipulación de campos | ✅ | Formularios con DTO: id, dueño, rol, usuario y fechas los pone el servidor; `username` y dueño con `updatable = false` | `AutenticacionTest.registroNoPermiteElegirRol`, `PerfilTest` |
| Proteger sesión y cookies | ✅ | `HttpOnly`, `SameSite=Lax`, `Secure` en prod, 30 min, nuevo id de sesión al entrar, logout por `POST`, el hash se borra de la sesión; registro de sesiones: cambiar o recuperar la contraseña cierra las demás y el perfil permite cerrarlas todas | `SeguridadTest.elLogoutEsPorPost` |
| Hashear contraseñas | ✅ | `DelegatingPasswordEncoder` (bcrypt), mínimo 8 caracteres; cambio y borrado de cuenta piden la actual | `AutenticacionTest`, `PerfilTest` |
| Rate limiting | ✅ | Login: 5 fallos por usuario e IP o 20 por IP bloquean 15 min. Registro y recuperación: 5 por IP cada hora; API: 1000 por IP cada hora (`app.limites.*`). En memoria: una sola instancia | `IntentosLoginServiceTest`, `LimitadorSolicitudesTest`, `TerminosYLimitesTest.registroConLimitePorIp` |
| Protección contra bots | ✅ | Cloudflare Turnstile en registro y recuperación cuando están `TURNSTILE_SITE_KEY` y `TURNSTILE_SECRET_KEY`; el token se valida en el servidor y, si Cloudflare no responde, se rechaza. La CSP solo abre `challenges.cloudflare.com` con el CAPTCHA activo | `VerificadorCaptchaTest`, `RecuperacionTest.captchaRechazadoNoEnviaNiRegistra` |
| Parametrizar queries | ✅ | Spring Data JPA con parámetros; `LIKE` con comodines escapados | `ContactosTest.buscarFiltrarYOrdenar` |
| Tokens CSRF en formularios | ✅ | CSRF de Spring Security; todo cambio va por `POST` | `SeguridadTest.sinTokenCsrfSeRechaza` |
| Control de acceso en cada ruta | ✅ | Todo exige sesión salvo la lista pública de `SeguridadConfig` | `SeguridadTest.paginasPrivadasPidenSesion` |
| Recuperación de cuenta segura | ✅ | Token de 256 bits, se guarda solo su SHA-256, vence en 30 min, un solo uso, pedir otro anula el anterior; misma respuesta exista o no el correo; el enlace usa `URL_BASE`, no la cabecera `Host`. Se apaga sola sin correo. Al cambiarla se cierran las sesiones abiertas | `RecuperacionTest` |
| Errores sin detalles internos | ✅ | `error.html` propio; `include-stacktrace: never`; sin SQL en el log; el login fallido no registra usuario ni IP; la API responde `problem+json` sin trazas | `ApiRestTest.validaLosDatosYDevuelveLosErrores` |
| Monitoreo de errores | ✅ | Sentry opcional con `SENTRY_DSN`: excepciones sin atender y log `ERROR`, sin datos personales ni cookies, sin los 404 y las validaciones | `MonitoreoErroresTest` |
| API REST | ✅ | Cadena de seguridad aparte para `/api/**`: sin sesión ni cookies (no hay CSRF que explotar), clave `Bearer` de 256 bits de la que solo se guarda el SHA-256, se puede revocar; cuentas suspendidas o sin confirmar no entran; límite por IP; todo filtra por el dueño | `ApiRestTest` |
| Validar inputs | ✅ | Bean Validation en todos los formularios y en la importación; longitudes y `NOT NULL` también en la base | `ContactosTest.validaElFormulario` |
| Sanitizar contenido | ✅ | Solo `th:text` (escapa HTML), ningún `th:utext` | `ContactosTest.crearDesdeElFormularioYVerDetalle` |
| Restringir archivos | ✅ | Importación: solo `.csv`, UTF-8, 1 MB, 1.000 filas; el archivo no se guarda. Fotos: solo JPEG o PNG por sus bytes, máximo 6.000 px por lado antes de decodificar, se vuelven a dibujar a 256 × 256 sin metadatos y se guardan en la base (privadas, 404 para otras cuentas) | `ContactosTest.importarRechazaArchivosNoCsvOVacios`, `FotoServiceTest`, `FotosTest` |
| Inyección en CSV | ✅ | La exportación antepone `'` a valores que empiezan con `= + - @` (salvo teléfonos) | `CsvTest.neutralizaFormulas` |
| Redirección abierta | ✅ | `volver` solo acepta rutas internas | `ContactosTest.favoritoDesdeElListadoVuelveAlListado` |
| Forzar HTTPS | ✅ | HSTS de un año y redirección a HTTPS en `prod` (`FORZAR_HTTPS`) | — |
| Cabeceras de seguridad | ✅ | CSP solo `'self'`, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy`, `Permissions-Policy` | `SeguridadTest.cabecerasDeSeguridad` |
| Auditoría de acciones de administración | 🟡 | El panel `/admin` no muestra contactos y no deja tocar la propia cuenta; sus acciones todavía no quedan en un registro de auditoría | `DosPasosYAdminTest` |
| Escanear dependencias | ✅ | Spring Boot 4.2 al día; el CI audita las dependencias del .jar contra la base de avisos de GitHub y falla con un aviso alto o crítico (`scripts/auditar-dependencias.mjs`); Dependabot semanal para Maven y Docker y mensual para acciones. Sus PR se fusionan solos (squash) cuando el CI pasa y Dependabot los marca como menores o de parche | `dependabot.yml`, `dependabot-auto-merge.yml` |
| Linter de seguridad | ✅ | SpotBugs + Find Security Bugs en `verify`; cada excepción está justificada en `spotbugs-excluir.xml` | `ci.yml` |
| Pruebas contra la base real | ✅ | Testcontainers con la imagen de MySQL de `compose.yaml`: migraciones, validación del esquema, `LIKE` escapado y borrado en cascada | `MySqlRealTest` |
| Análisis de código | ✅ | CodeQL `java-kotlin` y `actions` en cada PR y cada lunes | `codeql.yml` |
| Puntaje de prácticas del repo | ✅ | OpenSSF Scorecard | `scorecard.yml` |
| Mínimo privilegio en CI | ✅ | `permissions: contents: read` por defecto; escritura solo en el job que la necesita | `.github/workflows/` |
| Mínimo privilegio en la app | ✅ | Actuator solo expone `health`; usuario de MySQL propio, no `root`; el contenedor corre sin root, con sistema de archivos de solo lectura y `no-new-privileges` | `application.yml`, `Dockerfile`, `compose.yaml` |
| Acciones fijadas por SHA | ✅ | `uses: accion@<sha> # vX`; imágenes de Docker fijadas por digest; todo al día con Dependabot | `.github/workflows/`, `Dockerfile`, `compose.yaml` |
| Revisión obligatoria | 🟡 | CODEOWNERS pide revisión; falta la regla de rama protegida | `.github/CODEOWNERS` |

## Lo que se activa a mano

- GitHub → Settings → Code security: Secret scanning, Push protection, Dependabot alerts, Private vulnerability reporting.
- GitHub → Settings → Rules: rama `master` protegida (PR obligatorio, CI en verde, sin force push).
- GitHub → Settings → General: solo *squash merge* y borrar ramas al fusionar.
- 2FA en GitHub y en el proveedor donde se despliegue.

## Hallazgos de la versión 1 (cerrados en la 2)

| Hallazgo | Riesgo | Arreglo |
| --- | --- | --- |
| Editar, borrar o mover de grupo contactos ajenos y borrar cuentas ajenas cambiando el id de la URL | Crítico | Autorización por dueño en cada consulta |
| CSRF desactivado y edición de perfil por `GET` | Alto | CSRF activo y todo cambio por `POST` |
| Los grupos eran globales: un grupo mostraba contactos de todas las personas | Alto | Grupos por usuario |
| El hash de la contraseña se imprimía en el formulario de perfil | Alto | DTO de perfil sin contraseña |
| Registro roto por una condición al revés del rol | Medio | Corregido, con prueba |
| Spring Boot 3.0.2 sin parches | Medio | Spring Boot 4.2 y Dependabot |
| Base con `root` sin contraseña en el repo | Medio | Variables de entorno |
