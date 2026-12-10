# Guía de contribución

¡Gracias por tu interés! Los cambios grandes conviene conversarlos primero en
un issue. Al participar aceptas el [código de conducta](CODE_OF_CONDUCT.md).

## Reportar errores o proponer ideas

- Busca antes en los [issues](https://github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot/issues) para no duplicar.
- Usa la plantilla que corresponda (error o mejora).
- Las vulnerabilidades **no** van en issues: sigue la [política de seguridad](SECURITY.md).

## Flujo de trabajo

1. Crea una rama corta desde la rama principal: `feat/...`, `fix/...`, `docs/...`.
2. Haz cambios pequeños y enfocados.
3. Corre las pruebas y el build en local, más las revisiones de la base:
   ```bash
   node scripts/check-secrets.mjs
   node scripts/check-links.mjs
   node --test "scripts/*.test.mjs"
   ```
4. Actualiza en el mismo PR los diagramas afectados (`docs/DIAGRAMAS.md`),
   el README y, si es una decisión importante, su ADR en `docs/adr/`.
5. Abre el PR, completa la plantilla y espera CI en verde.
6. Se fusiona con **squash merge**: un commit limpio por PR.

## Mensajes de commit

[Conventional Commits](https://www.conventionalcommits.org/es/):
`<tipo>(<ámbito opcional>): <descripción en minúsculas>`.

| Tipo | Cuándo | Efecto en la versión |
| --- | --- | --- |
| `feat` | Funcionalidad nueva | Sube la versión menor |
| `fix` | Corrección de un error | Sube el parche |
| `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`, `chore` | Lo demás | Sube el parche |
| `feat!` o `BREAKING CHANGE:` | Cambio incompatible | Sube la versión mayor |

## Autoría de los commits

- Todo commit va a nombre de la persona dueña del proyecto (o de quien lo hizo),
  con su correo `noreply` de GitHub.
- La coautoría de una IA o de otra persona (`Co-Authored-By:` y líneas como
  `Claude-Session:`) **no va en todos los commits**: solo en los que esa
  persona o herramienta escribió una parte importante del cambio, por ejemplo
  una funcionalidad o una corrección con su prueba.
- No llevan coautoría los cambios pequeños o mecánicos: configuración,
  versiones de dependencias, formato, textos y documentación corta.
- Con squash merge, el commit final del PR conserva la coautoría solo si
  algún commit del PR la tenía y se justifica; si no, se borra del mensaje al
  fusionar.

## Reglas que no se negocian

- Nada de claves ni datos personales en el repo: van en `.env` (ignorado) o
  en los secretos del proveedor. CI revisa también el historial.
- Toda entrada del usuario se valida en el servidor y las consultas a la base
  van siempre parametrizadas.
- Cada cambio de base de datos es una migración nueva de Flyway
  (`src/main/resources/db/migration/V<n>__descripcion.sql`) con el número
  siguiente al último fusionado. Nunca se edita una migración ya publicada.
- Toda consulta de datos de una persona filtra por su id de usuario
  (`findByIdAndUsuarioId`), y cada ruta nueva trae una prueba que intenta
  usarla con otra cuenta y espera un 404.
- Interfaz accesible: etiquetas en los campos, foco visible, `alt` en las
  imágenes y nada que dependa solo del color.
- Sin scripts ni estilos en línea: la CSP solo permite archivos propios. El
  JavaScript va en `static/js/app.js` y los estilos en `static/css/app.css`.
- Antes de subir: `./mvnw spotless:apply verify` (formato, pruebas y cobertura).
