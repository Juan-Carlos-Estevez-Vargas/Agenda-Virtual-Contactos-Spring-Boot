# Legal y privacidad

La agenda tiene cuentas y guarda datos personales de quien se registra y de
terceros (sus contactos). No hace cobros.

| Punto | Estado | Dónde |
| --- | --- | --- |
| Política de privacidad (Ley 1581 de 2012) | ✅ | `/privacidad` ([plantilla](../src/main/resources/templates/privacidad.html)), enlazada en el pie y en el registro |
| Términos y condiciones | ✅ | `/terminos` ([plantilla](../src/main/resources/templates/terminos.html)) |
| Consentimiento con prueba (casilla desmarcada, fecha y versión guardadas) | ✅ | Casilla obligatoria en el registro; se guardan `terminos_version` y `terminos_aceptados_en` |
| Aceptar de nuevo cuando cambia el texto | ✅ | Al subir `app.legal.version-terminos`, cada cuenta pasa por `/terminos/aceptar` (casilla desmarcada). Quien no acepte puede exportar sus contactos y borrar la cuenta desde ahí |
| Cookies y banner | ✅ | Solo las cookies de sesión y de idioma, que son necesarias: no requieren banner. Sin analítica ni rastreo. Turnstile, si se activa, es una medida de seguridad necesaria y solo carga en registro y recuperación |
| Borrado de cuenta | ✅ | Perfil → Eliminar cuenta (pide contraseña; borra contactos y grupos en cascada) |
| Portabilidad | ✅ | Exportación a CSV y vCard |
| Fotos de terceros | ✅ | Opcionales; los términos piden tener permiso de la persona. Se guardan reducidas, sin metadatos (EXIF, GPS) y solo las ve el dueño de la agenda |
| Logs sin datos personales | ✅ | El login fallido no registra usuario ni IP |
| Cobros claros y reembolsos | ➖ | No hay cobros |
| Texto alternativo en imágenes | ✅ | Todas las `<img>` tienen `alt`; los iconos decorativos llevan `aria-hidden` |
| Licencias de imágenes, fuentes y dependencias | 🟡 | Materialize (MIT) y Material Icons (Apache 2.0) con su licencia en `static/vendor/`. Falta confirmar el origen de las imágenes de `static/images/` |

## Servicios externos que reciben datos

| Servicio | Qué recibe | Para qué |
| --- | --- | --- |
| Cloudflare Turnstile (solo si se configuran sus claves) | IP y datos técnicos del navegador, solo en `/registro` y `/recuperar` | Comprobar que quien envía el formulario no es un bot |
| Proveedor de correo SMTP (solo si se configura) | Correo y nombre de quien pide recuperar la contraseña | Entregar el enlace de recuperación |

Sin esas variables la app no carga archivos de otros sitios ni envía datos a terceros.

El proveedor de hosting y el de la base de datos actúan como encargados del
tratamiento y deben nombrarse aquí al desplegar.

## Cuando cambie el texto legal

1. Editar `privacidad.html` o `terminos.html`.
2. Subir `app.legal.version-terminos` en `application.yml` a la fecha nueva.
3. Las cuentas nuevas guardan la versión nueva y las existentes deben
   aceptarla en `/terminos/aceptar` antes de seguir usando la agenda.
