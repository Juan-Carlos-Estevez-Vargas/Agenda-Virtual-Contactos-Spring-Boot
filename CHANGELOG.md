# Cambios

Todos los cambios importantes del proyecto. Las notas de cada versión salen de
los commits ([Conventional Commits](https://www.conventionalcommits.org/es/))
y se publican en los
[releases](https://github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot/releases).

## [2.0.0] - 2026-12-10

### Cambios incompatibles

- Spring Boot 4.2 y Java 21. Esquema nuevo con Flyway: la versión 2 arranca
  con una base nueva ([cómo migrar](docs/DESPLIEGUE.md#pasar-de-la-versión-1-a-la-2)).
- Rutas nuevas: `/inicio`, `/contactos`, `/grupos`, `/perfil` (antes `/usuario/...`).

### Seguridad

- Autorización por dueño: nadie puede ver, editar ni borrar datos de otra cuenta.
- CSRF activo; borrar, editar y salir van por `POST`.
- El hash de la contraseña ya no aparece en el perfil; mínimo 8 caracteres.
- Bloqueo de 15 minutos tras 5 intentos fallidos de inicio de sesión.
- CSP estricta, HSTS y demás cabeceras; Materialize e iconos sin CDN.
- Cookie de sesión `HttpOnly`, `SameSite` y `Secure`; errores sin trazas.
- Configuración por variables de entorno.
- Límite de 5 registros y 5 solicitudes de recuperación por IP cada hora.
- CAPTCHA opcional con Cloudflare Turnstile en el registro y la recuperación.

### Novedades

- Búsqueda por nombre, teléfono o correo; orden; filtro por grupo y favoritos.
- Favoritos, grupos propios, ficha de contacto con dirección y notas.
- Exportar a CSV y vCard; importar CSV con validación por fila.
- Cumpleaños de los próximos 30 días en el inicio.
- Cambio de contraseña y borrado de cuenta con confirmación.
- Política de privacidad y términos, con consentimiento guardado; si cambian
  de versión, cada cuenta los acepta de nuevo antes de seguir.
- Recuperar la contraseña por correo con un enlace de un solo uso (opcional).
- `Dockerfile` y `compose.yaml` con MySQL para probarla en local.
- Foto de cada contacto, guardada en privado en la base.
- Cambiar o recuperar la contraseña cierra las demás sesiones; el perfil
  muestra cuántas hay y permite cerrarlas.
- Diseño adaptable a celular y mejoras de accesibilidad.

### Correcciones

- El registro fallaba por una condición invertida al asignar el rol.
- Los grupos mezclaban contactos de varias cuentas.

### Proyecto

- Base de la plantilla de proyectos: CI con Java fijado, CodeQL, Scorecard,
  Dependabot, licencia MIT, guías y plantillas.
- Cada despliegue publica su release solo: la versión sale de los commits y el
  release trae las notas agrupadas y el `.jar` que probó el CI.
- 80 pruebas automáticas (una contra MySQL real con Testcontainers) y cobertura mínima de 70 %.
- SpotBugs con Find Security Bugs como linter; el CI audita las dependencias
  y falla con un aviso de seguridad alto o crítico.
- Los PR de Dependabot se fusionan solos cuando su CI pasa y son menores o de
  parche (antes entraba un salto de imagen Docker sin ese dato: Java 21 -> 24,
  ya revertido).

## [1.0] - 2023

- Primera versión: registro, inicio de sesión, contactos y grupos fijos.
