# Diagramas

Diagramas en [Mermaid](https://mermaid.js.org/); GitHub los dibuja solo. Cada
cambio en la app actualiza aquí el diagrama afectado o agrega uno nuevo.

- [Arquitectura general](#arquitectura-general)
- [Modelo de datos](#modelo-de-datos)
- [Inicio de sesión y permisos](#inicio-de-sesión-y-permisos)
- [Capas de seguridad](#capas-de-seguridad)
- [Recuperar la contraseña](#recuperar-la-contraseña)
- [Aceptar términos nuevos](#aceptar-términos-nuevos)
- [Importar contactos](#importar-contactos)
- [Subir una foto](#subir-una-foto)
- [Cerrar sesiones](#cerrar-sesiones)
- [Integración y despliegue](#integración-y-despliegue)
- [Versiones y releases](#versiones-y-releases)

## Arquitectura general

```mermaid
flowchart LR
  U["Navegador"] -- "HTTPS" --> P["Proxy / balanceador<br/>(TLS)"]
  U -. "widget, solo si está activo" .-> TS["Cloudflare Turnstile"]
  P --> SEC["Spring Security<br/>sesión · CSRF · cabeceras · bloqueo de login"]
  subgraph APP["Aplicación Spring Boot 4.2 (.jar)"]
    SEC --> WEB["web<br/>controladores + Thymeleaf"]
    WEB --> FORM["formulario<br/>DTO validados"]
    WEB --> SRV["servicio<br/>reglas y dueño de cada dato"]
    SRV --> REPO["repositorio<br/>Spring Data JPA"]
    REPO --> DOM["dominio<br/>entidades"]
  end
  REPO --> DB[("MySQL 8<br/>(H2 en dev y pruebas)")]
  FW["Flyway<br/>db/migration"] --> DB
  WEB --> EST["static/<br/>Materialize, iconos, app.js, app.css"]
  SRV -. "valida el token del CAPTCHA" .-> TS
  SRV -. "enlace de recuperación (SMTP)" .-> MAIL["Proveedor de correo<br/>(opcional)"]
```

## Modelo de datos

```mermaid
erDiagram
  USUARIOS ||--o{ CONTACTOS : "es dueño de"
  USUARIOS ||--o{ GRUPOS : "es dueño de"
  GRUPOS }o--o{ CONTACTOS : "contacto_grupos"
  CONTACTOS ||--o{ CONTACTO_TELEFONOS : "otros teléfonos"
  CONTACTOS ||--o{ CONTACTO_CORREOS : "otros correos"
  USUARIOS }o--o{ ROLES : "usuario_roles"
  USUARIOS ||--o{ TOKENS_RECUPERACION : "pide"
  USUARIOS ||--o{ TOKENS_VERIFICACION : "confirma"
  USUARIOS ||--o{ CODIGOS_RESPALDO : "guarda"
  USUARIOS ||--o{ TOKENS_API : "crea"
  USUARIOS {
    bigint id PK
    varchar username UK
    varchar email UK
    boolean email_verificado
    varchar email_pendiente "correo nuevo sin confirmar"
    int aviso_cumpleanos_dias "NULL = sin aviso"
    varchar totp_secreto "Base32"
    boolean totp_activo
    boolean suspendido
    boolean tutorial_visto
    varchar idioma "es, en, pt o fr"
    varchar password "bcrypt"
    varchar nombre
    varchar apellido
    varchar telefono
    varchar terminos_version
    datetime terminos_aceptados_en
    datetime creado_en
    datetime actualizado_en
  }
  TOKENS_RECUPERACION {
    bigint id PK
    bigint usuario_id FK "ON DELETE CASCADE"
    varchar token_hash UK "SHA-256, nunca el token"
    datetime expira_en "30 min"
    datetime usado_en "un solo uso"
    datetime creado_en
  }
  TOKENS_VERIFICACION {
    bigint id PK
    bigint usuario_id FK "ON DELETE CASCADE"
    varchar token_hash UK "SHA-256, nunca el token"
    varchar email "correo que confirma"
    datetime expira_en "24 h"
    datetime creado_en
  }
  CODIGOS_RESPALDO {
    bigint id PK
    bigint usuario_id FK "ON DELETE CASCADE"
    varchar codigo_hash "SHA-256"
    datetime usado_en "un solo uso"
  }
  TOKENS_API {
    bigint id PK
    bigint usuario_id FK "ON DELETE CASCADE"
    varchar nombre
    varchar token_hash UK "SHA-256"
    varchar prefijo "agx_ y 4 caracteres"
    datetime ultimo_uso_en
  }
  ROLES {
    bigint id PK
    varchar nombre UK "ROLE_USER, ROLE_ADMIN"
  }
  GRUPOS {
    bigint id PK
    bigint usuario_id FK "ON DELETE CASCADE"
    varchar nombre "único por usuario"
    datetime creado_en
  }
  CONTACTOS ||--o| FOTOS_CONTACTO : "tiene"
  FOTOS_CONTACTO {
    bigint contacto_id PK "FK ON DELETE CASCADE"
    varbinary contenido "JPEG 256x256 sin metadatos"
    datetime actualizado_en
  }
  CONTACTOS {
    bigint id PK
    bigint usuario_id FK "ON DELETE CASCADE"
    bigint grupo_id "sin uso desde V5 (varios grupos)"
    varchar nombre
    varchar telefono
    varchar email
    date fecha_nacimiento
    varchar direccion
    varchar notas
    boolean favorito
    boolean con_foto
    datetime eliminado_en "papelera: 30 días"
    datetime creado_en
    datetime actualizado_en
  }
  CONTACTO_TELEFONOS {
    bigint contacto_id PK "FK ON DELETE CASCADE"
    int posicion PK
    varchar valor
    varchar etiqueta "Móvil, Casa, Trabajo, Otro"
  }
  CONTACTO_CORREOS {
    bigint contacto_id PK "FK ON DELETE CASCADE"
    int posicion PK
    varchar valor
    varchar etiqueta "Móvil, Casa, Trabajo, Otro"
  }
```

## Inicio de sesión y permisos

```mermaid
sequenceDiagram
  actor U as Persona
  participant F as FiltroBloqueoLogin
  participant S as Spring Security
  participant C as Controlador
  participant SV as Servicio
  participant DB as Base de datos
  U->>F: POST /login (usuario, contraseña, token CSRF)
  alt 5 fallos seguidos en 15 min
    F-->>U: /login?bloqueado
  else
    F->>S: autenticar
    S->>DB: busca usuario, compara bcrypt
    S-->>U: cookie AGENDA_SESION (HttpOnly, SameSite=Lax, Secure)
  end
  U->>C: GET /contactos/42 con la sesión
  C->>SV: buscar(idDeLaSesion, 42)
  SV->>DB: WHERE id = 42 AND usuario_id = idDeLaSesion
  alt el contacto es de otra persona o no existe
    SV-->>U: 404
  else es suyo
    SV-->>U: ficha del contacto
  end
```

## Capas de seguridad

```mermaid
flowchart TB
  A["1. Transporte<br/>HTTPS + HSTS · redirección a HTTPS en prod"] --> B
  B["2. Navegador<br/>CSP solo 'self' · X-Frame-Options DENY · Referrer-Policy · Permissions-Policy · nosniff"] --> C
  C["3. Sesión<br/>cookie HttpOnly/SameSite/Secure · 30 min · nuevo id al entrar · logout por POST · cambiar la contraseña cierra las demás"] --> D
  D["4. Petición<br/>CSRF en cada POST · rutas privadas piden sesión · bloqueo tras 5 fallos de login · 5 registros o recuperaciones por IP y hora · CAPTCHA opcional"] --> E
  E["5. Entrada<br/>DTO validados (Bean Validation) · CSV de 1 MB y 1.000 filas · solo .csv UTF-8 · fotos JPEG/PNG revisadas y redibujadas"] --> F
  F["6. Datos<br/>autorización por dueño en cada consulta · JPA con parámetros · LIKE escapado"] --> G
  G["7. Salida<br/>Thymeleaf escapa todo (th:text) · CSV sin fórmulas · errores sin trazas"] --> H
  H["8. Repositorio y CI<br/>buscador de secretos · CodeQL · Dependabot · Scorecard · acciones e imágenes fijadas por SHA"] --> I
  I["9. Contenedor<br/>usuario sin root · sistema de archivos de solo lectura · base sin puerto publicado"]
```

## Recuperar la contraseña

Solo existe si hay servidor de correo, remitente y `URL_BASE`; si no, las
rutas responden 404 y el enlace no aparece en el login.

```mermaid
sequenceDiagram
  actor U as Persona
  participant C as RecuperacionController
  participant L as LimitadorSolicitudes
  participant T as Turnstile (opcional)
  participant S as RecuperacionService
  participant DB as Base de datos
  participant M as Correo
  U->>C: POST /recuperar (correo)
  C->>L: ¿menos de 5 en la última hora desde esta IP?
  C->>T: valida el token del CAPTCHA
  C->>S: solicitar(correo)
  alt el correo tiene cuenta
    S->>DB: borra los enlaces anteriores
    S->>DB: guarda SHA-256 del token, vence en 30 min
    S->>M: enlace URL_BASE/recuperar/{token}
  end
  C-->>U: el mismo mensaje exista o no la cuenta
  U->>C: GET /recuperar/{token}
  C->>S: ¿hash existe, sin usar y sin vencer?
  U->>C: POST /recuperar/{token} (contraseña nueva)
  S->>DB: bcrypt de la nueva y marca el token como usado
  C-->>U: /login
```

## Aceptar términos nuevos

```mermaid
flowchart TD
  A["Petición con sesión"] --> B{"¿La sesión ya tiene<br/>la versión vigente?"}
  B -- "sí" --> OK["Sigue"]
  B -- "no" --> C{"¿terminos_version de la cuenta<br/>= app.legal.version-terminos?"}
  C -- "sí" --> G["Guarda la versión en la sesión"] --> OK
  C -- "no" --> D["/terminos/aceptar"]
  D --> E{"¿Marca la casilla?"}
  E -- "sí" --> F["Guarda versión y fecha"] --> OK
  E -- "no" --> H["Puede leer los textos, exportar<br/>sus contactos, borrar la cuenta o salir"]
```

## Importar contactos

```mermaid
flowchart TD
  A["POST /contactos/importar"] --> B{"¿.csv y ≤ 1 MB?"}
  B -- "no" --> X["Mensaje de error"]
  B -- "sí" --> C{"¿UTF-8 válido?"}
  C -- "no" --> X
  C -- "sí" --> D["Csv.leer()<br/>coma o punto y coma, comillas, BOM"]
  D --> E{"¿Encabezado con «nombre»<br/>y ≤ 1.000 filas?"}
  E -- "no" --> X
  E -- "sí" --> F["Por cada fila"]
  F --> G["ContactoForm + Bean Validation"]
  G -- "inválida" --> H["Anota «Línea N: motivo»"]
  G -- "válida" --> I["Grupo: busca o crea<br/>(del mismo usuario)"]
  I --> J["Guarda el contacto<br/>(transacción propia)"]
  H --> F
  J --> F
  F -- "fin" --> R["Resumen: importados, con error y lista de errores"]
```

## Subir una foto

```mermaid
flowchart TD
  A["POST /contactos/{id}/foto"] --> B{"¿El contacto es de la sesión?"}
  B -- "no" --> N["404"]
  B -- "sí" --> C{"¿≤ 1 MB y empieza con<br/>bytes de JPEG o PNG?"}
  C -- "no" --> X["Mensaje de error"]
  C -- "sí" --> D{"¿≤ 6.000 px por lado?<br/>(se lee antes de decodificar)"}
  D -- "no" --> X
  D -- "sí" --> E["Recorta al centro y reduce a 256 × 256"]
  E --> F["JPEG nuevo ≤ 60 KB<br/>(sin EXIF ni GPS)"]
  F --> G[("fotos_contacto")]
  G --> H["GET /contactos/{id}/foto<br/>solo el dueño · Cache-Control private · ETag"]
```

## Cerrar sesiones

```mermaid
sequenceDiagram
  actor U as Persona
  participant P as PerfilController / RecuperacionController
  participant R as SessionRegistry
  participant F as ConcurrentSessionFilter
  U->>P: cambia o recupera la contraseña, o "cerrar en los demás"
  P->>R: vence las demás sesiones de la cuenta
  Note over R: en recuperación se vencen todas
  U->>F: otra pestaña o dispositivo hace una petición
  F-->>U: /login?sesionCerrada
```

## Integración y despliegue

```mermaid
flowchart LR
  B["Rama"] --> PR["Pull request"]
  PR --> CI["CI: secretos · enlaces · pruebas de scripts<br/>Java 21: formato · -Werror · SpotBugs · 80 pruebas (H2 + MySQL real) · JaCoCo ≥ 70 % · jar<br/>auditoría de dependencias (avisos de GitHub, falla con alta o crítica)"]
  PR --> CQ["CodeQL<br/>java-kotlin + actions"]
  CI -- "verde" --> M["Squash merge"]
  CQ -- "sin alertas" --> M
  M --> CIM["CI en master<br/>guarda el .jar"]
  CIM -- "verde" --> R["release.yml<br/>tag vX.Y.Z + release con notas y .jar"]
  R -- "deploy hook" --> D["Render: imagen Docker del mismo commit<br/>(DESPLIEGUE.md)"]
  D --> TIDB[("TiDB Cloud<br/>MySQL compatible")]
  M --> SC["Scorecard"]
  DB["Dependabot<br/>maven + actions + docker + compose"] -. "PR de dependencias" .-> PR
  CI -- "verde, de Dependabot<br/>y no es versión mayor" --> AM["dependabot-auto-merge.yml"]
  AM --> M
```

## Versiones y releases

```mermaid
flowchart LR
  F["Squash merge a master"] --> CI["CI en verde"]
  CI --> WF["release.yml<br/>scripts/siguiente-version.mjs"]
  C["Commits desde el último tag<br/>(Conventional Commits)"] --> WF
  WF --> Q{"¿Qué tipo?"}
  Q -- "feat! / BREAKING CHANGE" --> MA["Sube la mayor<br/>3.0.0"]
  Q -- "feat" --> MI["Sube la menor<br/>2.1.0"]
  Q -- "fix, docs, chore…" --> PA["Sube el parche<br/>2.0.1"]
  MA & MI & PA --> TAG["Tag vX.Y.Z<br/>(el primero usa la versión del pom.xml)"]
  TAG --> REL["Release con notas agrupadas<br/>y el .jar probado"]
  REL --> RD["Deploy hook de Render<br/>con ese commit"]
  REL --> CL["Resumen en CHANGELOG.md"]
```
