# AgendeX · Agenda Virtual de Contactos

**Agenda web para guardar, organizar y exportar tus contactos de forma privada y segura.**

[![CI](https://github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot/actions/workflows/ci.yml/badge.svg)](https://github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot/actions/workflows/ci.yml)
[![CodeQL](https://github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot/actions/workflows/codeql.yml/badge.svg)](https://github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot/actions/workflows/codeql.yml)
[![OpenSSF Scorecard](https://api.scorecard.dev/projects/github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot/badge)](https://scorecard.dev/viewer/?uri=github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot)
[![Release](https://img.shields.io/github/v/release/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot?label=versi%C3%B3n)](https://github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot/releases)
[![Licencia: MIT](https://img.shields.io/badge/licencia-MIT-blue)](LICENSE)
[![Invítame un café en Ko-fi](https://img.shields.io/badge/Ko--fi-Inv%C3%ADtame%20un%20caf%C3%A9-ff5e5b?logo=kofi&logoColor=white)](https://ko-fi.com/juancarlosestevezvargas)

## Contenido

- [Descripción](#descripción)
- [Capturas](#capturas)
- [Funcionalidades](#funcionalidades)
- [Tecnologías](#tecnologías)
- [Inicio rápido](#inicio-rápido)
- [Scripts](#scripts)
- [Arquitectura](#arquitectura)
- [Seguridad y privacidad](#seguridad-y-privacidad)
- [Accesibilidad, idioma y SEO](#accesibilidad-idioma-y-seo)
- [Despliegue y versiones](#despliegue-y-versiones)
- [Documentación](#documentación)
- [Contribuir](#contribuir)
- [Apoyar el proyecto](#apoyar-el-proyecto)
- [Licencia](#licencia)

## Descripción

AgendeX es una aplicación web en Spring Boot para llevar tus contactos:
teléfono, correo, dirección, cumpleaños y notas, organizados en tus propios
grupos. Cada persona ve solo sus datos. Puedes buscarlos, marcar favoritos,
ver los cumpleaños que se acercan y llevarte todo a tu celular en vCard o a
una hoja de cálculo en CSV.

La versión 2 reescribe la app sobre Spring Boot 4.2 y Java 21, cierra las
fallas de seguridad de la versión 1 y agrega las funciones nuevas (ver el
[CHANGELOG](CHANGELOG.md)).

## Capturas

| Inicio | Contactos |
| --- | --- |
| ![Panel de inicio con totales, cumpleaños próximos y favoritos](docs/capturas/inicio.png) | ![Listado de contactos con búsqueda, filtros por grupo y favoritos](docs/capturas/contactos.png) |
| **Ficha de un contacto** | **En el celular** |
| ![Ficha de un contacto con teléfono, correo, cumpleaños, dirección, grupo y notas](docs/capturas/detalle.png) | ![Listado de contactos en la pantalla de un celular](docs/capturas/movil-contactos.png) |

Más pantallas en [`docs/capturas/`](docs/capturas/).

## Funcionalidades

| Área | Ruta | Acceso |
| --- | --- | --- |
| Portada, acerca de, privacidad y términos | `/`, `/acerca`, `/privacidad`, `/terminos` | Público |
| Registro con aceptación de la política | `/registro` | Público |
| Inicio de sesión (bloqueo tras 5 fallos) | `/login` | Público |
| Recuperar la contraseña por correo (si hay correo configurado) | `/recuperar` | Público |
| Confirmar el correo al registrarse o al cambiarlo (si hay correo configurado) | `/verificar`, `/confirmar-correo/{token}` | Con sesión / enlace del correo |
| Aceptar la política y los términos cuando cambian | `/terminos/aceptar` | Con sesión |
| Panel: totales, favoritos y cumpleaños de los próximos 30 días | `/inicio` | Con sesión |
| Contactos: buscar, filtrar por grupo o favoritos, ordenar, paginar | `/contactos` | Con sesión, solo los propios |
| Crear, ver, editar, borrar y marcar favorito; varios teléfonos, correos y grupos por contacto | `/contactos/nuevo`, `/contactos/{id}` | Con sesión, solo los propios |
| Papelera: deshacer, recuperar o borrar para siempre (se vacía sola a los 30 días) | `/contactos/papelera` | Con sesión, solo los propios |
| Foto del contacto (JPEG o PNG, guardada en privado) | `/contactos/{id}/foto` | Con sesión, solo los propios |
| Exportar a CSV o vCard | `/contactos/exportar.csv`, `/contactos/exportar.vcf` | Con sesión, solo los propios |
| Importar CSV o vCard del celular (1 MB, 1.000 contactos, validación por contacto, omite los repetidos) | `/contactos/importar` | Con sesión |
| Encontrar y fusionar contactos duplicados | `/contactos/duplicados` | Con sesión, solo los propios |
| Grupos propios: crear, renombrar y borrar | `/grupos` | Con sesión, solo los propios |
| Perfil, cambio de contraseña, cerrar sesión en los demás dispositivos y borrado de cuenta | `/perfil` | Con sesión, solo la propia |
| Verificación en dos pasos con app de códigos (TOTP) y códigos de respaldo | `/perfil/dos-pasos`, `/login/codigo` | Con sesión, solo la propia |
| Aviso de cumpleaños por correo (el mismo día, 1, 3 o 7 días antes; si hay correo configurado) | `/perfil` | Con sesión, solo la propia |
| Tutorial guiado la primera vez que se entra (se repite desde el pie de página) | `/inicio?tutorial=1` | Con sesión |
| Modo oscuro (sigue al sistema o se elige con el botón de la barra) | Todas | Todas |
| Español, inglés, portugués y francés: toda la app y los correos (enlace en el pie; se recuerda en una cookie y en la cuenta; sin elegir, el del navegador) | `?idioma=es`, `en`, `pt`, `fr` | Todas |
| App instalable (PWA) con página sin conexión | `/manifest.webmanifest`, `/sw.js` | Público |
| API REST de contactos y grupos con claves personales ([docs/API.md](docs/API.md)) | `/api/v1/contactos`, `/api/v1/grupos`, `/perfil/api` | Con clave, solo los propios |
| Panel de administración: cuentas, totales, suspender, reactivar y borrar (sin ver contactos) | `/admin` | Solo `ADMIN_USUARIOS` |

## Tecnologías

| Capa | Tecnología |
| --- | --- |
| Interfaz | Thymeleaf 3.1, Materialize 1.0 y Material Icons servidos desde la app |
| Backend | Java 21, Spring Boot 4.2, Spring MVC, Spring Security 7, Spring Data JPA (Hibernate 7) |
| Base de datos | MySQL 8 en producción, H2 en desarrollo y pruebas; migraciones con Flyway |
| Pruebas | JUnit 5, MockMvc, Spring Security Test, Testcontainers (MySQL real), JaCoCo (mínimo 70 %) |
| Calidad | Spotless (palantir-java-format), `-Xlint -Werror`, SpotBugs + Find Security Bugs, CodeQL, Dependabot con fusión automática si el CI pasa |
| Seguridad opcional | Cloudflare Turnstile (CAPTCHA) y correo SMTP para recuperar la contraseña |
| Publicación | `.jar` ejecutable o imagen Docker; release automático en cada despliegue, con la versión calculada desde los commits |

## Inicio rápido

Requisitos: Java 21. Maven no hace falta (viene el wrapper).

```bash
git clone https://github.com/Juan-Carlos-Estevez-Vargas/Agenda-Virtual-Contactos-Spring-Boot.git
cd Agenda-Virtual-Contactos-Spring-Boot
./mvnw spring-boot:run        # perfil dev: base H2 en ./data, sin instalar nada más
```

Abre <http://localhost:9090>, crea una cuenta y entra.

Con MySQL y Docker: copia [`.env.example`](.env.example) a `.env`, pon una
`DB_PASSWORD` y corre `docker compose up --build`. Sin Docker, arranca con el
perfil `prod` (paso a paso en [DESPLIEGUE.md](docs/DESPLIEGUE.md)).

## Scripts

| Comando | Qué hace |
| --- | --- |
| `./mvnw spring-boot:run` | Arranca en local con H2 (perfil `dev`) |
| `./mvnw verify` | Formato, compilación estricta, linter (SpotBugs), pruebas (con MySQL real si hay Docker) y cobertura mínima |
| `./mvnw spotless:apply` | Arregla el formato del código |
| `./mvnw package` | Arma `target/agenda-virtual-contactos-<versión>.jar` |
| `docker compose up --build` | App + MySQL 8.4 en local |
| `node scripts/check-secrets.mjs --history` | Busca claves en los archivos y en el historial |
| `node scripts/check-links.mjs` | Revisa los enlaces internos de la documentación |
| `node scripts/auditar-dependencias.mjs target/dependencias.txt` | Busca avisos de seguridad altos o críticos en las dependencias (ver `ci.yml`) |

## Arquitectura

Monolito web en capas: controladores (`web`) que solo reciben y responden,
servicios (`servicio`) con las reglas, repositorios JPA (`repositorio`) y
entidades (`dominio`). Los formularios usan objetos propios (`formulario`) y
nunca las entidades. Toda consulta filtra por el usuario de la sesión. El
detalle está en [ARQUITECTURA.md](docs/ARQUITECTURA.md) y los diagramas en
[DIAGRAMAS.md](docs/DIAGRAMAS.md).

## Seguridad y privacidad

- Autorización por dueño en cada consulta: lo ajeno responde 404.
- Contraseñas con bcrypt, mínimo 8 caracteres; el hash nunca llega a la vista.
- CSRF en todos los formularios; borrar, editar y salir van por `POST`.
- Cookie de sesión `HttpOnly`, `SameSite=Lax` y `Secure` en producción; 30 min.
- Bloqueo de 15 minutos tras 5 intentos fallidos por usuario e IP; máximo 5
  registros y 5 solicitudes de recuperación por IP cada hora.
- CAPTCHA de Cloudflare Turnstile opcional en el registro y la recuperación.
- Recuperación de contraseña con enlace de un solo uso que vence en 30 minutos.
- Cambiar o recuperar la contraseña cierra las demás sesiones abiertas.
- Fotos revisadas por sus bytes, redibujadas sin metadatos y visibles solo para su dueño.
- Si la política o los términos cambian, cada cuenta los acepta de nuevo.
- CSP estricta (solo archivos propios), HSTS, `X-Frame-Options`,
  `Referrer-Policy` y `Permissions-Policy`.
- Sin servicios externos por defecto: ni CDN, ni Google Fonts, ni analítica.
  Turnstile y el correo solo se usan si se configuran.
- Exportación CSV protegida contra inyección de fórmulas.

Estado de cada punto en [SEGURIDAD_OWASP.md](docs/SEGURIDAD_OWASP.md) y en
[LEGAL.md](docs/LEGAL.md). Para reportar una falla, lee [SECURITY.md](SECURITY.md).

## Accesibilidad, idioma y SEO

Se busca WCAG 2.2 AA: enlace para saltar al contenido, foco visible, etiquetas
en todos los campos, `alt` en las imágenes, botones con nombre accesible y
menos animación si el sistema lo pide. Hay modo oscuro con buen contraste.
Toda la app está en español, inglés, portugués y francés: pantallas, avisos,
errores de validación, correos y errores de la API (`messages*.properties`,
`lang` según el idioma). Sin elección se usa el idioma del navegador si es uno
de esos; si no, español. El idioma elegido se guarda en la cuenta para escribir
los correos en ese idioma. Para agregar un idioma: copia `messages_en.properties`
como `messages_<código>.properties`, tradúcelo (el apóstrofo se escribe `''`) y
súmalo a `Idiomas.ADMITIDOS`; `TraduccionTest` revisa que no falte ninguna clave. Solo se indexan la portada y las páginas informativas;
las privadas llevan `noindex` y `robots.txt` las excluye.

## Despliegue y versiones

Se publica como `.jar` o imagen Docker con MySQL 8 detrás de HTTPS. Variables, base de datos,
copias de seguridad y vuelta atrás en [DESPLIEGUE.md](docs/DESPLIEGUE.md).
Corre en Render con TiDB Cloud. Cada fusión a `master` con el CI en verde publica su release
`vX.Y.Z` solo: la versión sale de los commits (`feat!` mayor, `feat` menor, lo
demás parche), el release trae las notas y el `.jar`, y ese mismo commit se
despliega en Render. Resumen en el
[CHANGELOG](CHANGELOG.md).

## Documentación

| Documento | Contenido |
| --- | --- |
| [Arquitectura](docs/ARQUITECTURA.md) | Piezas del sistema y cómo se conectan |
| [API REST](docs/API.md) | Claves, rutas, parámetros, ejemplos con `curl` y errores |
| [Diagramas](docs/DIAGRAMAS.md) | Arquitectura, datos, sesión y permisos, capas de seguridad, recuperación, términos, importación, CI y despliegue |
| [Despliegue](docs/DESPLIEGUE.md) | Cómo montarlo desde cero, variables, copias y vuelta atrás |
| [Seguridad](docs/SEGURIDAD_OWASP.md) | Estado de cada punto de seguridad |
| [Legal](docs/LEGAL.md) | Privacidad, datos personales y licencias |
| [Decisiones (ADR)](docs/adr/README.md) | Por qué se eligió cada pieza importante |
| [Cambios](CHANGELOG.md) | Historial de versiones |
| [Política de seguridad](SECURITY.md) | Cómo reportar una vulnerabilidad |

## Contribuir

Lee la [guía de contribución](CONTRIBUTING.md) y el
[código de conducta](CODE_OF_CONDUCT.md). Los commits siguen
[Conventional Commits](https://www.conventionalcommits.org/es/).

## Apoyar el proyecto

Si este proyecto te sirvió o aprendiste algo del código, puedes invitarme un
café:

<a href="https://ko-fi.com/juancarlosestevezvargas"><img src="https://img.shields.io/badge/Ko--fi-Inv%C3%ADtame%20un%20caf%C3%A9-ff5e5b?style=for-the-badge&logo=kofi&logoColor=white" alt="Invítame un café en Ko-fi"></a>

## Licencia

[MIT](LICENSE) © Juan Carlos Estevez Vargas
