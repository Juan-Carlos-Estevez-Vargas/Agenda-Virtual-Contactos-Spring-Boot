package com.estevez.agenda.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class IntentosLoginServiceTest {

    static class RelojMovible extends Clock {
        Instant ahora = Instant.parse("2026-12-10T12:00:00Z");

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }

    @Test
    void bloqueaYDesbloqueaConElTiempo() {
        RelojMovible reloj = new RelojMovible();
        IntentosLoginService s = new IntentosLoginService(3, Duration.ofMinutes(15), reloj);
        for (int i = 0; i < 3; i++) {
            assertThat(s.estaBloqueado("Ana", "1.1.1.1")).isFalse();
            s.registrarFallo("ana", "1.1.1.1");
        }
        assertThat(s.estaBloqueado("ANA", "1.1.1.1")).isTrue();
        // Otra IP para la misma cuenta no queda bloqueada.
        assertThat(s.estaBloqueado("ana", "2.2.2.2")).isFalse();

        reloj.ahora = reloj.ahora.plus(Duration.ofMinutes(16));
        assertThat(s.estaBloqueado("ana", "1.1.1.1")).isFalse();
    }

    @Test
    void elExitoReiniciaElConteo() {
        IntentosLoginService s = new IntentosLoginService(2, Duration.ofMinutes(15), new RelojMovible());
        s.registrarFallo("ana", "1.1.1.1");
        s.registrarExito("ana", "1.1.1.1");
        s.registrarFallo("ana", "1.1.1.1");
        assertThat(s.estaBloqueado("ana", "1.1.1.1")).isFalse();
    }

    @Test
    void unaIpQueBarreMuchasCuentasTambienSeBloquea() {
        IntentosLoginService s = new IntentosLoginService(2, Duration.ofMinutes(15), new RelojMovible());
        for (int i = 0; i < 8; i++) {
            s.registrarFallo("cuenta" + i, "6.6.6.6");
        }
        assertThat(s.estaBloqueado("otra", "6.6.6.6")).isTrue();
    }
}
