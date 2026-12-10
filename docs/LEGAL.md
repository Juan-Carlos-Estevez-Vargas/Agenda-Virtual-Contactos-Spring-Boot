# Legal y privacidad

La agenda tiene cuentas y guarda datos personales de quien se registra y de
terceros (sus contactos). No hace cobros.

| Punto | Estado | Dónde |
| --- | --- | --- |
| Política de privacidad (Ley 1581 de 2012) | ✅ | `/privacidad` ([plantilla](../src/main/resources/templates/privacidad.html)), enlazada en el pie y en el registro |
| Términos y condiciones | ✅ | `/terminos` ([plantilla](../src/main/resources/templates/terminos.html)) |
| Consentimiento con prueba (casilla desmarcada, fecha y versión guardadas) | ✅ | Casilla obligatoria en el registro; se guardan `terminos_version` y `terminos_aceptados_en` |
| Cookies y banner | ✅ | Solo la cookie de sesión, que es necesaria: no requiere banner. Sin analítica ni rastreo |
| Borrado de cuenta | ✅ | Perfil → Eliminar cuenta (pide contraseña; borra contactos y grupos en cascada) |
| Portabilidad | ✅ | Exportación a CSV y vCard |
| Logs sin datos personales | ✅ | El login fallido no registra usuario ni IP |
| Cobros claros y reembolsos | ➖ | No hay cobros |
| Texto alternativo en imágenes | ✅ | Todas las `<img>` tienen `alt`; los iconos decorativos llevan `aria-hidden` |
| Licencias de imágenes, fuentes y dependencias | 🟡 | Materialize (MIT) y Material Icons (Apache 2.0) con su licencia en `static/vendor/`. Falta confirmar el origen de las imágenes de `static/images/` |

## Servicios externos que reciben datos

| Servicio | Qué recibe | Para qué |
| --- | --- | --- |
| Ninguno | — | La app no carga archivos de otros sitios ni envía datos a terceros |

El proveedor de hosting y el de la base de datos actúan como encargados del
tratamiento y deben nombrarse aquí al desplegar.

## Cuando cambie el texto legal

1. Editar `privacidad.html` o `terminos.html`.
2. Subir `app.legal.version-terminos` en `application.yml` a la fecha nueva.
3. Las cuentas nuevas guardan la versión nueva; para las existentes, pedir
   aceptación de nuevo es una mejora pendiente.
