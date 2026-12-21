# API REST

La API permite leer y editar tus contactos y grupos desde otras apps o
scripts. Es la misma información que ves en la web, y cada clave solo llega a
los datos de su cuenta.

## Claves

1. Entra a **Perfil → Acceso por API → Administrar claves** (`/perfil/api`).
2. Ponle un nombre (por ejemplo, "Script de respaldo") y crea la clave.
3. Cópiala: empieza por `agx_` y **solo se muestra una vez**. La app guarda su
   SHA-256, no la clave.

Puedes tener hasta 10 claves y revocar cualquiera en el mismo lugar. Trátalas
como contraseñas. Una cuenta suspendida o con el correo sin confirmar no puede
usar la API.

Cada petición lleva la clave en la cabecera `Authorization`:

```bash
curl -H "Authorization: Bearer agx_tu_clave" https://tu-agenda/api/v1/contactos
```

La API no usa la sesión ni las cookies del navegador, así que no necesita token
CSRF. Hay un límite de peticiones por IP y por hora (`LIMITE_API`, 1000 por
defecto); al pasarlo responde `429`.

## Contactos

| Método | Ruta | Qué hace | Respuesta |
| --- | --- | --- | --- |
| `GET` | `/api/v1/contactos` | Busca y lista, por páginas | `200` con una página |
| `GET` | `/api/v1/contactos/{id}` | Un contacto | `200` o `404` |
| `POST` | `/api/v1/contactos` | Crea un contacto | `201` con `Location` |
| `PUT` | `/api/v1/contactos/{id}` | Reemplaza el contacto entero | `200` o `404` |
| `DELETE` | `/api/v1/contactos/{id}` | Lo manda a la papelera (30 días) | `204` o `404` |

Parámetros de `GET /api/v1/contactos`, todos opcionales:

| Parámetro | Ejemplo | Qué hace |
| --- | --- | --- |
| `q` | `q=lucía` | Busca por nombre, teléfono o correo |
| `grupo` | `grupo=3` | Solo los de ese grupo |
| `favoritos` | `favoritos=true` | Solo los favoritos |
| `orden` | `orden=recientes` | `recientes` o, por defecto, favoritos primero y luego por nombre |
| `pagina` | `pagina=0` | Página, desde 0 |
| `tamano` | `tamano=50` | Contactos por página, de 1 a 100 (20 por defecto) |

Ejemplo de respuesta:

```json
{
  "contenido": [
    {
      "id": 12,
      "nombre": "Lucía Gómez",
      "telefono": "3001234567",
      "email": "lucia@example.com",
      "fechaNacimiento": "1990-05-04",
      "direccion": null,
      "notas": null,
      "favorito": true,
      "conFoto": false,
      "grupos": [{ "id": 3, "nombre": "Familia" }],
      "otrosTelefonos": [{ "valor": "6011234567", "etiqueta": "Casa" }],
      "otrosCorreos": [],
      "creadoEn": "2026-12-01T10:15:00",
      "actualizadoEn": "2026-12-01T10:15:00"
    }
  ],
  "pagina": 0,
  "tamano": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

Para crear o editar se mandan los mismos campos (sin `id`, `conFoto` ni las
fechas), con `Content-Type: application/json`. Los grupos van por id en
`grupoIds`:

```bash
curl -X POST https://tu-agenda/api/v1/contactos \
  -H "Authorization: Bearer agx_tu_clave" \
  -H "Content-Type: application/json" \
  -d '{"nombre": "Lucía Gómez", "telefono": "3001234567", "grupoIds": [3],
       "otrosCorreos": [{"valor": "lucia@trabajo.com", "etiqueta": "Trabajo"}]}'
```

`PUT` reemplaza todo: lo que no se manda queda vacío. Las reglas son las mismas
de la web: nombre obligatorio, hasta 5 teléfonos y 5 correos adicionales, y
etiquetas `Móvil`, `Casa`, `Trabajo` u `Otro`.

## Grupos

| Método | Ruta | Qué hace | Respuesta |
| --- | --- | --- | --- |
| `GET` | `/api/v1/grupos` | Tus grupos con cuántos contactos tienen | `200` |
| `POST` | `/api/v1/grupos` | Crea un grupo: `{"nombre": "Fútbol"}` | `201` |

## Errores

Los errores siguen el formato `application/problem+json` (RFC 9457):

```json
{
  "status": 400,
  "title": "Bad Request",
  "detail": "Revisa los datos enviados.",
  "errores": { "nombre": "Escribe el nombre del contacto." }
}
```

| Código | Cuándo |
| --- | --- |
| `400` | JSON mal formado o datos que no pasan la validación (`errores` dice cuáles) |
| `401` | Falta la clave, es inválida o fue revocada |
| `404` | No existe o es de otra cuenta |
| `422` | Una regla de la agenda, como el máximo de contactos o un grupo repetido |
| `429` | Demasiadas peticiones; vuelve a intentar más tarde |
