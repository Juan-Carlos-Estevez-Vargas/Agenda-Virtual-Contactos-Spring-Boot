package com.estevez.agenda.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import com.estevez.agenda.seguridad.IntentosLoginServiceTest.RelojMovible;
import com.estevez.agenda.seguridad.LimitadorSolicitudes.Accion;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LimitadorSolicitudesTest {

    @Test
    void cortaAlPasarElTopeYSeReiniciaConLaVentana() {
        RelojMovible reloj = new RelojMovible();
        LimitadorSolicitudes l = new LimitadorSolicitudes(
                Map.of(Accion.REGISTRO, 2, Accion.RECUPERACION, 1), Duration.ofHours(1), reloj);

        assertThat(l.permitir(Accion.REGISTRO, "1.1.1.1")).isTrue();
        assertThat(l.permitir(Accion.REGISTRO, "1.1.1.1")).isTrue();
        assertThat(l.permitir(Accion.REGISTRO, "1.1.1.1")).isFalse();

        // Otra IP y otra acción llevan su propia cuenta.
        assertThat(l.permitir(Accion.REGISTRO, "2.2.2.2")).isTrue();
        assertThat(l.permitir(Accion.RECUPERACION, "1.1.1.1")).isTrue();
        assertThat(l.permitir(Accion.RECUPERACION, "1.1.1.1")).isFalse();

        reloj.ahora = reloj.ahora.plus(Duration.ofMinutes(59));
        assertThat(l.permitir(Accion.REGISTRO, "1.1.1.1")).isFalse();
        reloj.ahora = reloj.ahora.plus(Duration.ofMinutes(1));
        assertThat(l.permitir(Accion.REGISTRO, "1.1.1.1")).isTrue();
    }
}
