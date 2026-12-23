package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;

import io.sentry.Sentry;
import io.sentry.SentryOptions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.test.context.TestPropertySource;

/** Con SENTRY_DSN, Sentry arranca sin datos personales y sin los errores esperados (404, validación). */
@TestPropertySource(properties = "sentry.dsn=https://clave-de-prueba@o0.ingest.sentry.io/0")
class MonitoreoErroresTest extends PruebaIntegracion {

    @Autowired
    SentryOptions opciones;

    @Autowired
    Environment entorno;

    /** Sentry es global: se apaga para que las demás pruebas no intenten enviar nada. */
    @AfterAll
    static void apagarSentry() {
        Sentry.close();
    }

    @Test
    void sentrySeActivaConElDsnYNoEnviaDatosPersonales() {
        assertThat(Sentry.isEnabled()).isTrue();
        assertThat(entorno.getProperty("sentry.send-default-pii", Boolean.class))
                .isFalse();
        assertThat(opciones.getInAppIncludes()).contains("com.estevez.agenda");
        assertThat(opciones.getIgnoredExceptionsForType())
                .contains(com.estevez.agenda.dominio.RecursoNoEncontradoException.class);
    }
}
