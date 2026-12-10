// Pruebas de la auditoría de dependencias: node --test "scripts/*.test.mjs"
import assert from "node:assert/strict";
import { test } from "node:test";
import { graves, leerDependencias } from "./auditar-dependencias.mjs";

test("lee la salida de dependency:list y quita repetidos y pruebas", () => {
  const texto = [
    "The following files have been resolved:",
    "   org.springframework.boot:spring-boot-starter:jar:4.2.0:compile -- module spring.boot.starter [auto]",
    "   com.mysql:mysql-connector-j:jar:9.5.0:runtime -- module com.mysql.cj",
    "   io.netty:netty-transport-native-epoll:jar:linux-x86_64:4.2.1.Final:runtime",
    "   org.junit.jupiter:junit-jupiter:jar:6.0.0:test",
    "   com.mysql:mysql-connector-j:jar:9.5.0:runtime",
  ].join("\n");
  assert.deepEqual(leerDependencias(texto), [
    "com.mysql:mysql-connector-j@9.5.0",
    "io.netty:netty-transport-native-epoll@4.2.1.Final",
    "org.springframework.boot:spring-boot-starter@4.2.0",
  ]);
});

test("solo cuentan los avisos altos o críticos vigentes", () => {
  const avisos = [
    { ghsa_id: "A", severity: "critical" },
    { ghsa_id: "B", severity: "high", withdrawn_at: "2026-01-01" },
    { ghsa_id: "C", severity: "medium" },
    { ghsa_id: "D", severity: "high" },
  ];
  assert.deepEqual(graves(avisos).map((a) => a.ghsa_id), ["A", "D"]);
});
