# Diagramas

Diagramas en [Mermaid](https://mermaid.js.org/); GitHub los dibuja solo. Cada
cambio en la app actualiza aquí el diagrama afectado o agrega uno nuevo.

- [Arquitectura general](#arquitectura-general)
- [Modelo de datos](#modelo-de-datos)
- [Inicio de sesión y permisos](#inicio-de-sesión-y-permisos)
- [Capas de seguridad](#capas-de-seguridad)
- [Importar contactos](#importar-contactos)
- [Integración y despliegue](#integración-y-despliegue)
- [Versiones y releases](#versiones-y-releases)

## Arquitectura general

```mermaid
flowchart LR
  U["Navegador"] -- "HTTPS" --> P["Proxy / balanceador<br/>(TLS)"]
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
```

## Modelo de datos

```mermaid
erDiagram
  USUARIOS ||--o{ CONTACTOS : "es dueño de"
  USUARIOS ||--o{ GRUPOS : "es dueño de"
  GRUPOS |o--o{ CONTACTOS : agrupa
  USUARIOS }o--o{ ROLES : "usuario_roles"
  USUARIOS {
    bigint id PK
    varchar username UK
    varchar email UK
    varchar password "bcrypt"
    varchar nombre
    varchar apellido
    varchar telefono
    varchar terminos_version
    datetime terminos_aceptados_en
    datetime creado_en
    datetime actualizado_en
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
  CONTACTOS {
    bigint id PK
    bigint usuario_id FK "ON DELETE CASCADE"
    bigint grupo_id FK "ON DELETE SET NULL"
    varchar nombre
    varchar telefono
    varchar email
    date fecha_nacimiento
    varchar direccion
    varchar notas
    boolean favorito
    datetime creado_en
    datetime actualizado_en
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
  C["3. Sesión<br/>cookie HttpOnly/SameSite/Secure · 30 min · nuevo id al entrar · logout por POST"] --> D
  D["4. Petición<br/>CSRF en cada POST · rutas privadas piden sesión · bloqueo tras 5 fallos"] --> E
  E["5. Entrada<br/>DTO validados (Bean Validation) · CSV de 1 MB y 1.000 filas · solo .csv UTF-8"] --> F
  F["6. Datos<br/>autorización por dueño en cada consulta · JPA con parámetros · LIKE escapado"] --> G
  G["7. Salida<br/>Thymeleaf escapa todo (th:text) · CSV sin fórmulas · errores sin trazas"] --> H
  H["8. Repositorio y CI<br/>buscador de secretos · CodeQL · Dependabot · Scorecard · acciones fijadas por SHA"]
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

## Integración y despliegue

```mermaid
flowchart LR
  B["Rama"] --> PR["Pull request"]
  PR --> CI["CI: secretos · enlaces · pruebas de scripts<br/>Java 21: formato · -Werror · 56 pruebas · JaCoCo ≥ 70 % · jar"]
  PR --> CQ["CodeQL<br/>java-kotlin + actions"]
  CI -- "verde" --> M["Squash merge"]
  CQ -- "sin alertas" --> M
  M --> T["Tag vX.Y.Z"]
  T --> R["Release con notas<br/>(release.yml)"]
  R --> D["Despliegue del .jar<br/>(DESPLIEGUE.md)"]
  M --> SC["Scorecard"]
  DB["Dependabot<br/>maven + actions"] -. "PR de dependencias" .-> PR
```

## Versiones y releases

```mermaid
flowchart LR
  C["Commits en Conventional Commits"] --> Q{"¿Qué tipo?"}
  Q -- "feat! / BREAKING CHANGE" --> MA["Sube la mayor<br/>2.0.0"]
  Q -- "feat" --> MI["Sube la menor<br/>2.1.0"]
  Q -- "fix, docs, chore…" --> PA["Sube el parche<br/>2.0.1"]
  MA & MI & PA --> V["Versión en pom.xml"]
  V --> TAG["git tag vX.Y.Z<br/>git push origin vX.Y.Z"]
  TAG --> WF["release.yml"]
  WF --> REL["Release con notas agrupadas<br/>(.github/release.yml)"]
  REL --> CL["Línea en CHANGELOG.md"]
```
