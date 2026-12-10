package com.estevez.agenda.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class CsvTest {

    @Test
    void escapaComasComillasYSaltos() {
        assertThat(Csv.celda("simple")).isEqualTo("simple");
        assertThat(Csv.celda("a,b")).isEqualTo("\"a,b\"");
        assertThat(Csv.celda("di \"hola\"")).isEqualTo("\"di \"\"hola\"\"\"");
        assertThat(Csv.celda("dos\nlíneas")).isEqualTo("\"dos\nlíneas\"");
        assertThat(Csv.celda(null)).isEmpty();
    }

    @Test
    void neutralizaFormulas() {
        assertThat(Csv.celda("=1+1")).isEqualTo("\"'=1+1\"");
        assertThat(Csv.celda("@SUMA(A1)")).isEqualTo("\"'@SUMA(A1)\"");
        assertThat(Csv.celda("-2")).isEqualTo("\"'-2\"");
        // Un teléfono internacional no es una fórmula.
        assertThat(Csv.celda("+57 300 123 4567")).isEqualTo("+57 300 123 4567");
        assertThat(Csv.celda("+cmd|' /C calc'!A0")).startsWith("\"'+");
    }

    @Test
    void leeComillasSaltosYBom() {
        List<List<String>> filas =
                Csv.leer("﻿nombre,notas\r\n\"Ana, la \"\"grande\"\"\",\"línea 1\nlínea 2\"\r\n\r\nBeto,\n");
        assertThat(filas).hasSize(3);
        assertThat(filas.get(0)).containsExactly("nombre", "notas");
        assertThat(filas.get(1)).containsExactly("Ana, la \"grande\"", "línea 1\nlínea 2");
        assertThat(filas.get(2)).containsExactly("Beto", "");
    }

    @Test
    void aceptaPuntoYComaDeExcelEnEspanol() {
        List<List<String>> filas = Csv.leer("nombre;telefono\nAna;300\n");
        assertThat(filas.get(1)).containsExactly("Ana", "300");
        // Con comas, el punto y coma es texto.
        assertThat(Csv.leer("nombre,notas\nAna,a;b\n").get(1)).containsExactly("Ana", "a;b");
    }

    @Test
    void comillaSinCerrarEsError() {
        assertThatThrownBy(() -> Csv.leer("nombre\n\"sin cerrar\n")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void lineaTerminaEnCrlf() {
        assertThat(Csv.linea("a", "b,c")).isEqualTo("a,\"b,c\"\r\n");
    }
}
