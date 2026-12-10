# Arquitectura

AgendeX es un monolito web en Spring Boot 4.2 que pinta HTML en el servidor
con Thymeleaf. No hay API pública ni frontend separado: cada pantalla es una
petición al servidor, lo que mantiene la sesión en una cookie `HttpOnly` y
deja la protección CSRF en manos de Spring Security. Diagrama en
[DIAGRAMAS.md](DIAGRAMAS.md#arquitectura-general).

## Paquetes

| Paquete | Qué hace | Regla |
| --- | --- | --- |
| `dominio` | Entidades JPA (`Usuario`, `Rol`, `Grupo`, `Contacto`) y excepciones de negocio | Sin dependencias de la web |
| `repositorio` | Interfaces de Spring Data JPA | Toda consulta de datos personales recibe el id del dueño |
| `servicio` | Reglas: registro, perfil, contactos, grupos, importación y exportación | Cada método recibe el id del usuario de la sesión |
| `formulario` | DTO de los formularios, con Bean Validation | Nunca se enlaza una entidad a un formulario |
| `seguridad` | Configuración de Spring Security, usuario en sesión, bloqueo de login, límite por IP y CAPTCHA | Las rutas privadas piden sesión por defecto |
| `web` | Controladores y manejo de errores | Solo reciben, llaman al servicio y eligen la vista |

Las plantillas están en `src/main/resources/templates`. Todas usan los
fragmentos de `layout/base.html` (cabecera, menú, mensajes, pie, scripts y
paginación). No hay scripts ni estilos en línea: la CSP solo permite archivos
propios (`static/js/app.js`, `static/css/app.css` y `static/vendor/`).

## Decisiones principales

- **Autorización por dueño en el servicio y en la consulta.** No existe un
  método que lea un contacto o un grupo solo por su id. Lo ajeno y lo que no
  existe responden igual (404), para no revelar qué ids existen.
  ([ADR 0003](adr/0003-autorizacion-por-dueno.md))
- **Flyway para el esquema.** Hibernate no crea tablas (`ddl-auto: none`); en
  las pruebas valida que las entidades coincidan con las migraciones
  (`ddl-auto: validate`). ([ADR 0002](adr/0002-spring-boot-4-y-flyway.md))
- **Grupos por usuario.** En la versión 1 los grupos eran globales y
  mezclaban contactos de varias personas. Ahora cada cuenta empieza con
  Familia, Amigos, Trabajo y Estudio y puede crear, renombrar y borrar los
  suyos (hasta 50).
- **Sin servicios externos.** Materialize y Material Icons se sirven desde
  la app. Así la CSP es estricta y ningún tercero recibe la IP de quien usa
  la agenda.
- **Fechas en la zona de la app.** Un `Clock` con `app.zona-horaria`
  (por defecto `America/Bogota`) da la fecha de hoy para los cumpleaños y
  las fechas de auditoría; las pruebas pueden fijarlo.
- **Fotos en la base, no en disco.** Son miniaturas pequeñas: así no hay
  carpetas públicas, entran en las copias de la base y se borran en cascada.
- **Registro de sesiones.** `SessionRegistry` de Spring Security permite
  cerrar las demás sesiones de una cuenta al cambiar la contraseña.
- **Bloqueo de login, límites y sesiones en memoria.** Sirven para una sola instancia.
  Con varias réplicas hay que moverlos a Redis o a la base.
- **Funciones que se encienden con variables.** El CAPTCHA (Turnstile) y la
  recuperación por correo solo se activan si están sus variables; sin ellas
  la app funciona igual, sin servicios externos.
- **Términos con versión.** Un interceptor (`InterceptorTerminos`) lleva a
  `/terminos/aceptar` a quien aceptó una versión anterior; la versión
  aceptada se recuerda en la sesión para no consultar la base en cada página.

## Límites

| Límite | Valor | Dónde |
| --- | --- | --- |
| Contactos por cuenta | 5.000 | `ContactoService.MAX_CONTACTOS` |
| Grupos por cuenta | 50 | `GrupoService.MAX_GRUPOS` |
| Archivo de importación | 1 MB y 1.000 filas | `application.yml`, `ImportacionService.MAX_FILAS` |
| Intentos de login | 5 por usuario e IP, 20 por IP, bloqueo de 15 min | `app.login.*` |
| Registros y recuperaciones | 5 por IP cada hora | `app.limites.*` |
| Enlace de recuperación | 30 min, un solo uso | `RecuperacionService.VIGENCIA` |
| Foto de contacto | 1 MB al subir, 6.000 px por lado; se guarda a 256 × 256 y ≤ 60 KB | `FotoService`, `FotoContacto.MAX_BYTES` |
| Sesión | 30 min sin actividad | `server.servlet.session.timeout` |
