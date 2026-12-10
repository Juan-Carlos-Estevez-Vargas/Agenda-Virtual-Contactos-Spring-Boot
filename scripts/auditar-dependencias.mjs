#!/usr/bin/env node
// Auditoría de dependencias de Maven contra la base de avisos de GitHub
// (GitHub Advisory Database). Falla si alguna dependencia que llega al .jar
// tiene un aviso de severidad alta o crítica.
//
//   ./mvnw -q dependency:list -DincludeScope=runtime -DoutputFile=target/dependencias.txt
//   GITHUB_TOKEN=... node scripts/auditar-dependencias.mjs target/dependencias.txt
//
// Solo usa la API pública de avisos; no envía nada del código.
import { readFileSync } from "node:fs";

const SEVERIDADES_QUE_FALLAN = new Set(["high", "critical"]);
const POR_CONSULTA = 100;

/** Lee la salida de `dependency:list` y devuelve "grupo:artefacto@versión" sin repetir. */
export function leerDependencias(texto) {
  const paquetes = new Set();
  for (const linea of texto.split("\n")) {
    const m = linea.trim().match(/^([\w.-]+):([\w.-]+):[\w-]+(?::[\w.-]+)?:([\w.+-]+):(compile|runtime|provided|system)\b/);
    if (m) {
      paquetes.add(`${m[1]}:${m[2]}@${m[3]}`);
    }
  }
  return [...paquetes].sort();
}

/** Avisos altos o críticos, sin los retirados. */
export function graves(avisos) {
  return avisos.filter((a) => SEVERIDADES_QUE_FALLAN.has(a.severity) && !a.withdrawn_at);
}

async function consultar(paquetes, token) {
  const avisos = [];
  for (let i = 0; i < paquetes.length; i += POR_CONSULTA) {
    const lote = paquetes.slice(i, i + POR_CONSULTA);
    for (let pagina = 1; ; pagina++) {
      const url = new URL("https://api.github.com/advisories");
      url.searchParams.set("ecosystem", "maven");
      url.searchParams.set("affects", lote.join(","));
      url.searchParams.set("per_page", "100");
      url.searchParams.set("page", String(pagina));
      const respuesta = await fetch(url, {
        headers: {
          Accept: "application/vnd.github+json",
          "X-GitHub-Api-Version": "2022-11-28",
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
      });
      if (!respuesta.ok) {
        throw new Error(`La API de avisos respondió ${respuesta.status}: ${await respuesta.text()}`);
      }
      const datos = await respuesta.json();
      avisos.push(...datos);
      if (datos.length < 100) {
        break;
      }
    }
  }
  return avisos;
}

async function main() {
  const archivo = process.argv[2] ?? "target/dependencias.txt";
  const paquetes = leerDependencias(readFileSync(archivo, "utf8"));
  if (paquetes.length === 0) {
    console.error(`No encontré dependencias en ${archivo}.`);
    process.exit(1);
  }
  const encontrados = graves(await consultar(paquetes, process.env.GITHUB_TOKEN));
  if (encontrados.length > 0) {
    console.error(`Hay ${encontrados.length} avisos altos o críticos:`);
    for (const a of encontrados) {
      const nombres = (a.vulnerabilities ?? []).map((v) => v.package?.name).join(", ");
      console.error(`  ${a.severity.toUpperCase()} ${a.ghsa_id} (${nombres}): ${a.summary}\n    ${a.html_url}`);
    }
    process.exit(1);
  }
  console.log(`Sin avisos altos o críticos en ${paquetes.length} dependencias ✔`);
}

if (process.argv[1] && import.meta.url === new URL(`file://${process.argv[1]}`).href) {
  main().catch((e) => {
    console.error(e.message);
    process.exit(1);
  });
}
