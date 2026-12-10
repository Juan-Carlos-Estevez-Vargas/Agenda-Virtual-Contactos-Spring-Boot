#!/usr/bin/env node
// Calcula la siguiente versión (SemVer) y las notas del release a partir de
// los commits en Conventional Commits desde el último tag vX.Y.Z.
//
//   node scripts/siguiente-version.mjs target/notas.md
//
// - feat! / BREAKING CHANGE  -> sube la mayor
// - feat                     -> sube la menor
// - cualquier otro commit    -> sube el parche (cada despliegue tiene release)
// - sin tags todavía         -> usa la versión del pom.xml y, si existe, su
//                               sección del CHANGELOG como notas
// - sin commits nuevos, o el commit ya está en un tag -> no publica nada
//
// Escribe las notas en el archivo indicado e imprime "version=X.Y.Z" (o
// "version=" si no hay nada que publicar). En GitHub Actions también deja
// esa línea en $GITHUB_OUTPUT. No usa la red: solo git y archivos del repo.
import { execFileSync } from "node:child_process";
import { appendFileSync, readFileSync, writeFileSync } from "node:fs";

const PATRON_TAG = /^v(\d+)\.(\d+)\.(\d+)$/;
const CABECERA = /^(\w+)(?:\(([^)]*)\))?(!)?:\s*(.+)$/;

/** Lee "tipo(alcance)!: descripción" de un commit. */
export function leerCommit(asunto, cuerpo = "") {
  const m = asunto.match(CABECERA);
  const incompatible = /^BREAKING[ -]CHANGE:/m.test(cuerpo);
  if (!m) {
    return { tipo: "otro", alcance: "", incompatible, descripcion: asunto.trim() };
  }
  return {
    tipo: m[1].toLowerCase(),
    alcance: (m[2] ?? "").toLowerCase(),
    incompatible: incompatible || m[3] === "!",
    descripcion: m[4].trim(),
  };
}

/** Qué parte de la versión sube un conjunto de commits: "mayor", "menor" o "parche". */
export function nivelDeCambio(commits) {
  const leidos = commits.map((c) => leerCommit(c.asunto, c.cuerpo));
  if (leidos.some((c) => c.incompatible)) return "mayor";
  if (leidos.some((c) => c.tipo === "feat")) return "menor";
  return "parche";
}

/** Sube la versión "X.Y.Z" según el nivel. */
export function subirVersion(version, nivel) {
  const m = version.match(/^(\d+)\.(\d+)\.(\d+)$/);
  if (!m) throw new Error(`Versión no válida: ${version}`);
  const [mayor, menor, parche] = m.slice(1).map(Number);
  if (nivel === "mayor") return `${mayor + 1}.0.0`;
  if (nivel === "menor") return `${mayor}.${menor + 1}.0`;
  return `${mayor}.${menor}.${parche + 1}`;
}

const GRUPOS = [
  ["incompatible", "💥 Cambios incompatibles"],
  ["feat", "✨ Novedades"],
  ["fix", "🐛 Correcciones"],
  ["perf", "⚡ Rendimiento"],
  ["deps", "📦 Dependencias"],
  ["docs", "📚 Documentación"],
  ["otros", "🔧 Otros cambios"],
];

function grupoDe(c, asunto) {
  if (c.incompatible) return "incompatible";
  if (c.tipo === "feat" || c.tipo === "fix" || c.tipo === "perf" || c.tipo === "docs") return c.tipo;
  if (c.alcance === "deps" || /^bump /i.test(asunto)) return "deps";
  return "otros";
}

/** Notas en Markdown agrupadas por tipo de commit. */
export function armarNotas(commits) {
  const porGrupo = new Map(GRUPOS.map(([clave]) => [clave, []]));
  for (const commit of commits) {
    const c = leerCommit(commit.asunto, commit.cuerpo);
    const texto = c.descripcion.charAt(0).toUpperCase() + c.descripcion.slice(1);
    porGrupo.get(grupoDe(c, commit.asunto)).push(`- ${texto} (${commit.sha.slice(0, 7)})`);
  }
  const partes = [];
  for (const [clave, titulo] of GRUPOS) {
    const lineas = porGrupo.get(clave);
    if (lineas.length > 0) partes.push(`### ${titulo}\n\n${lineas.join("\n")}`);
  }
  return partes.join("\n\n") + "\n";
}

/** Versión del proyecto en el pom.xml (la primera <version> fuera de <parent>). */
export function versionDelPom(pom) {
  const sinParent = pom.replace(/<parent>[\s\S]*?<\/parent>/, "");
  const m = sinParent.match(/<version>([^<]+)<\/version>/);
  if (!m) throw new Error("No encontré la versión en pom.xml");
  return m[1].trim().replace(/-SNAPSHOT$/, "");
}

/** Sección "## [X.Y.Z]" del CHANGELOG, sin su título; vacía si no existe. */
export function seccionDelChangelog(changelog, version) {
  const lineas = changelog.split("\n");
  const inicio = lineas.findIndex((l) => l.startsWith(`## [${version}]`));
  if (inicio < 0) return "";
  const resto = lineas.slice(inicio + 1);
  const fin = resto.findIndex((l) => l.startsWith("## ["));
  return (fin < 0 ? resto : resto.slice(0, fin)).join("\n").trim() + "\n";
}

/** Vuelve absolutos los enlaces relativos de Markdown (los del CHANGELOG apuntan a archivos del repo). */
export function enlacesAbsolutos(markdown, base) {
  if (!base) return markdown;
  return markdown.replace(/\]\((?!https?:|#|mailto:)([^)]+)\)/g, (_, ruta) => `](${base}/${ruta.replace(/^\.\//, "")})`);
}

function git(...args) {
  return execFileSync("git", args, { encoding: "utf8" }).trim();
}

function ultimoTag() {
  const tags = git("tag", "--merged", "HEAD", "--list", "v*")
    .split("\n")
    .filter((t) => PATRON_TAG.test(t))
    .map((t) => ({ t, n: t.match(PATRON_TAG).slice(1).map(Number) }))
    .sort((a, b) => b.n[0] - a.n[0] || b.n[1] - a.n[1] || b.n[2] - a.n[2]);
  return tags[0]?.t ?? null;
}

function commitsDesde(tag) {
  const rango = tag ? [`${tag}..HEAD`] : ["HEAD"];
  const salida = execFileSync("git", ["log", "--no-merges", "--format=%H%x1f%s%x1f%b%x1e", ...rango], {
    encoding: "utf8",
  });
  return salida
    .split("\x1e")
    .map((r) => r.trim())
    .filter(Boolean)
    .map((r) => {
      const [sha, asunto, cuerpo = ""] = r.split("\x1f");
      return { sha, asunto, cuerpo };
    });
}

function main(archivoNotas) {
  if (!archivoNotas) {
    console.error("Uso: node scripts/siguiente-version.mjs <archivo-de-notas>");
    process.exit(2);
  }
  // Este commit ya está en un release (por ejemplo, un CI viejo que terminó tarde).
  if (git("tag", "--contains", "HEAD", "--list", "v*")) {
    writeFileSync(archivoNotas, "");
    console.log("version=");
    if (process.env.GITHUB_OUTPUT) appendFileSync(process.env.GITHUB_OUTPUT, "version=\n");
    return;
  }
  const tag = ultimoTag();
  const commits = commitsDesde(tag);
  let version = "";
  let notas = "";
  if (!tag) {
    version = versionDelPom(readFileSync("pom.xml", "utf8"));
    const base = process.env.GITHUB_REPOSITORY
      ? `${process.env.GITHUB_SERVER_URL ?? "https://github.com"}/${process.env.GITHUB_REPOSITORY}/blob/${git("rev-parse", "HEAD")}`
      : "";
    const seccion = seccionDelChangelog(readFileSync("CHANGELOG.md", "utf8"), version);
    notas = seccion ? enlacesAbsolutos(seccion, base) : armarNotas(commits);
  } else if (commits.length > 0) {
    version = subirVersion(tag.slice(1), nivelDeCambio(commits));
    notas = armarNotas(commits);
  }
  writeFileSync(archivoNotas, notas);
  console.log(`version=${version}`);
  if (process.env.GITHUB_OUTPUT) appendFileSync(process.env.GITHUB_OUTPUT, `version=${version}\n`);
}

if (import.meta.url === `file://${process.argv[1]}`) {
  main(process.argv[2]);
}
