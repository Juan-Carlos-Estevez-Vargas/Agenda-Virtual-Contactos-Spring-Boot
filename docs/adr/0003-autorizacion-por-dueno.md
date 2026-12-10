# 0003. Autorización por dueño en cada consulta

- **Estado:** Aceptada
- **Fecha:** 2026-12-10

## Contexto

En la versión 1 cualquier persona con sesión podía editar o borrar contactos
y cuentas ajenas cambiando el id de la URL (IDOR, OWASP A01). Los grupos
eran globales y mostraban contactos de todas las cuentas.

## Decisión

- Los repositorios no tienen métodos que lean un contacto o un grupo solo
  por id: siempre `findByIdAndUsuarioId`.
- Los servicios reciben el id del usuario de la sesión
  (`UsuarioAutenticado.getId()`), nunca uno que venga del formulario.
- Lo ajeno y lo inexistente responden igual: 404.
- El perfil no lleva id en la URL.
- Cada ruta nueva trae una prueba que la intenta con otra cuenta.

## Alternativas descartadas

- **`@PreAuthorize` con expresiones por método:** funciona, pero deja la
  regla lejos de la consulta y es fácil olvidarla en un método nuevo.
- **Filtros de Hibernate por usuario:** potentes, pero ocultan la regla y
  complican las pruebas.

## Consecuencias

- Un olvido se nota en la firma del método (falta el id del dueño) y en las
  pruebas de `SeguridadTest`.
- Si algún día hay pantallas de administración, irán en servicios aparte con
  rol `ADMIN` y registro de auditoría.
