# 0002. Spring Boot 4.2, Java 21 y Flyway

- **Estado:** Aceptada
- **Fecha:** 2026-12-10

## Contexto

La versión 1 usaba Spring Boot 3.0.2 (de 2023) y toda la rama 3.x ya no
recibe parches gratuitos. El esquema lo generaba Hibernate al arrancar, sin
historial, y no coincidía del todo con el código (por ejemplo, `Grupo`
mapeaba sus contactos con `mappedBy = "id"`).

## Decisión

- Spring Boot 4.2 con Java 21 (LTS), fijados en `pom.xml` y en el CI.
- Flyway maneja el esquema (`db/migration/V<n>__*.sql`). Hibernate no crea
  tablas en ningún entorno y en las pruebas valida que las entidades
  coincidan con las migraciones.
- H2 en modo MySQL para desarrollo y pruebas; MySQL 8 en producción.

## Alternativas descartadas

- **Quedarse en 3.5:** es la última 3.x, pero ya está fuera de soporte gratuito.
- **Liquibase:** sirve igual, pero SQL plano con Flyway es más fácil de leer.
- **Testcontainers con MySQL:** más fiel, pero pide Docker en cada máquina y
  en CI; se puede sumar después para las migraciones.

## Consecuencias

- La versión 2 necesita una base nueva (ver [DESPLIEGUE.md](../DESPLIEGUE.md#pasar-de-la-versión-1-a-la-2)).
- Cada cambio de esquema es una migración nueva con su número.
- Los saltos mayores de dependencias se hacen a mano; Dependabot propone
  solo menores y parches.
