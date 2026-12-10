package com.estevez.agenda.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextoYVcardTest {

    @Test
    void limpiar() {
        assertThat(Texto.limpiar("  hola ")).isEqualTo("hola");
        assertThat(Texto.limpiar("   ")).isNull();
        assertThat(Texto.limpiar(null)).isNull();
        assertThat(Texto.normalizarEmail(" Ana@Correo.COM ")).isEqualTo("ana@correo.com");
    }

    @Test
    void patronLikeEscapaComodines() {
        assertThat(Texto.patronLike("Ana")).isEqualTo("%ana%");
        assertThat(Texto.patronLike("50%_!")).isEqualTo("%50!%!_!!%");
        assertThat(Texto.patronLike(" ")).isNull();
    }

    @Test
    void vcardEscapaCaracteresEspeciales() {
        assertThat(ExportacionService.escaparVcard("a,b;c\\d\ne")).isEqualTo("a\\,b\\;c\\\\d\\ne");
    }
}
