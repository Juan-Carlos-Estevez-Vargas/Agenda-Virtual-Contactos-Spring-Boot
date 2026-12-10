package com.estevez.agenda.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import com.estevez.agenda.dominio.Contacto;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CumpleanosTest {

    private static Contacto nacido(LocalDate fecha) {
        Contacto c = new Contacto();
        c.setNombre("Ana María López");
        c.setFechaNacimiento(fecha);
        return c;
    }

    @Test
    void cumpleanosHoyEnUnosDiasYElProximoAno() {
        LocalDate hoy = LocalDate.of(2026, 12, 10);
        assertThat(ContactoService.cumpleanos(nacido(LocalDate.of(1990, 12, 10)), hoy)
                        .dias())
                .isZero();
        var pronto = ContactoService.cumpleanos(nacido(LocalDate.of(2000, 12, 25)), hoy);
        assertThat(pronto.dias()).isEqualTo(15);
        assertThat(pronto.edad()).isEqualTo(26);
        var enero = ContactoService.cumpleanos(nacido(LocalDate.of(2000, 1, 2)), hoy);
        assertThat(enero.fecha()).isEqualTo(LocalDate.of(2027, 1, 2));
        assertThat(enero.edad()).isEqualTo(27);
    }

    @Test
    void veintinueveDeFebreroEnAnoNoBisiesto() {
        var c = ContactoService.cumpleanos(nacido(LocalDate.of(2000, 2, 29)), LocalDate.of(2027, 2, 1));
        assertThat(c.fecha()).isEqualTo(LocalDate.of(2027, 2, 28));
    }

    @Test
    void iniciales() {
        assertThat(nacido(LocalDate.now()).getIniciales()).isEqualTo("AM");
    }
}
