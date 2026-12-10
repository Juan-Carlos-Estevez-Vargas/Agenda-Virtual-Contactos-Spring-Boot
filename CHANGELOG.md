# Cambios

Todos los cambios importantes del proyecto. Las notas de cada versión salen de
los commits ([Conventional Commits](https://www.conventionalcommits.org/es/))
y se publican en los
[releases](https://github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot/releases).

## [2.0.0] - Sin publicar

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

### Novedades

- Búsqueda por nombre, teléfono o correo; orden; filtro por grupo y favoritos.
- Favoritos, grupos propios, ficha de contacto con dirección y notas.
- Exportar a CSV y vCard; importar CSV con validación por fila.
- Cumpleaños de los próximos 30 días en el inicio.
- Cambio de contraseña y borrado de cuenta con confirmación.
- Política de privacidad y términos, con consentimiento guardado.
- Diseño adaptable a celular y mejoras de accesibilidad.

### Correcciones

- El registro fallaba por una condición invertida al asignar el rol.
- Los grupos mezclaban contactos de varias cuentas.

### Proyecto

- Base de la plantilla de proyectos: CI con Java fijado, CodeQL, Scorecard,
  Dependabot, release por tag, licencia MIT, guías y plantillas.
- 56 pruebas automáticas y cobertura mínima de 70 %.

## [1.0] - 2023

- Primera versión: registro, inicio de sesión, contactos y grupos fijos.
