// Pruebas del cálculo de versión y notas: node --test "scripts/*.test.mjs"
import assert from "node:assert/strict";
import { test } from "node:test";
import {
  armarNotas,
  enlacesAbsolutos,
  leerCommit,
  nivelDeCambio,
  seccionDelChangelog,
  subirVersion,
  versionDelPom,
} from "./siguiente-version.mjs";

const c = (asunto, cuerpo = "", sha = "abcdef1234567") => ({ sha, asunto, cuerpo });

test("lee tipo, alcance y cambio incompatible", () => {
  assert.deepEqual(leerCommit("feat(fotos): foto por contacto (#6)"), {
    tipo: "feat",
    alcance: "fotos",
    incompatible: false,
    descripcion: "foto por contacto (#6)",
  });
  assert.equal(leerCommit("refactor!: rutas nuevas").incompatible, true);
  assert.equal(leerCommit("fix: algo", "detalle\n\nBREAKING CHANGE: quita /usuario").incompatible, true);
  assert.equal(leerCommit("Bump mysql from 8.4 to 26.7").tipo, "otro");
});

test("elige el nivel más alto de los commits", () => {
  assert.equal(nivelDeCambio([c("docs: readme"), c("chore: limpieza")]), "parche");
  assert.equal(nivelDeCambio([c("fix: error"), c("feat: búsqueda")]), "menor");
  assert.equal(nivelDeCambio([c("feat: búsqueda"), c("feat!: esquema nuevo")]), "mayor");
  assert.equal(nivelDeCambio([c("Bump x from 1 to 2")]), "parche");
});

test("sube la versión según el nivel", () => {
  assert.equal(subirVersion("2.0.0", "parche"), "2.0.1");
  assert.equal(subirVersion("2.3.4", "menor"), "2.4.0");
  assert.equal(subirVersion("2.3.4", "mayor"), "3.0.0");
  assert.throws(() => subirVersion("2.0", "parche"));
});

test("agrupa las notas por tipo y omite los grupos vacíos", () => {
  const notas = armarNotas([
    c("feat: exportar vCard (#7)", "", "1111111aaaa"),
    c("fix(login): bloqueo tras 5 intentos", "", "2222222bbbb"),
    c("chore(deps): bump spring-boot to 4.2.1", "", "3333333cccc"),
    c("Bump mysql from 8.4 to 26.7", "", "4444444dddd"),
    c("ci: release automático", "", "5555555eeee"),
  ]);
  assert.match(notas, /### ✨ Novedades\n\n- Exportar vCard \(#7\) \(1111111\)/);
  assert.match(notas, /### 🐛 Correcciones\n\n- Bloqueo tras 5 intentos \(2222222\)/);
  assert.match(notas, /### 📦 Dependencias\n\n- Bump spring-boot to 4.2.1 \(3333333\)\n- Bump mysql from 8.4 to 26.7 \(4444444\)/);
  assert.match(notas, /### 🔧 Otros cambios\n\n- Release automático \(5555555\)/);
  assert.doesNotMatch(notas, /Cambios incompatibles|Documentación/);
});

test("lee la versión del proyecto y no la del parent", () => {
  const pom = `<project><parent><artifactId>spring-boot-starter-parent</artifactId><version>4.2.0</version></parent>
    <artifactId>agenda</artifactId><version>2.0.0-SNAPSHOT</version></project>`;
  assert.equal(versionDelPom(pom), "2.0.0");
});

test("saca la sección de una versión del CHANGELOG", () => {
  const changelog = "# Cambios\n\n## [2.0.0] - 2026-12-10\n\n### Novedades\n\n- Fotos\n\n## [1.0.0] - 2023-01-01\n\n- Inicio\n";
  assert.equal(seccionDelChangelog(changelog, "2.0.0"), "### Novedades\n\n- Fotos\n");
  assert.equal(seccionDelChangelog(changelog, "3.0.0"), "");
});

test("vuelve absolutos solo los enlaces relativos", () => {
  const base = "https://github.com/dueño/repo/blob/abc";
  assert.equal(
    enlacesAbsolutos("[migrar](docs/DESPLIEGUE.md#paso) y [web](https://x.org) y [arriba](#inicio)", base),
    "[migrar](https://github.com/dueño/repo/blob/abc/docs/DESPLIEGUE.md#paso) y [web](https://x.org) y [arriba](#inicio)",
  );
  assert.equal(enlacesAbsolutos("[a](b.md)", ""), "[a](b.md)");
});
