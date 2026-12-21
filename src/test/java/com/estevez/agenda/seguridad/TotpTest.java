package com.estevez.agenda.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TotpTest {

    /** Secreto del anexo B de RFC 6238 ("12345678901234567890" en Base32). */
    private static final String SECRETO_RFC = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test
    void base32IdaYVuelta() {
        assertThat(Totp.base32("12345678901234567890".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo(SECRETO_RFC);
        assertThat(new String(Totp.desdeBase32(SECRETO_RFC), StandardCharsets.US_ASCII))
                .isEqualTo("12345678901234567890");
        String nuevo = Totp.nuevoSecreto();
        assertThat(nuevo).hasSize(32).matches("[A-Z2-7]+");
        assertThat(Totp.base32(Totp.desdeBase32(nuevo))).isEqualTo(nuevo);
    }

    @Test
    void vectoresDelRfc6238() {
        // Los vectores del RFC son de 8 dígitos; los 6 últimos son el código de 6.
        assertThat(Totp.codigoActual(SECRETO_RFC, 59)).isEqualTo("287082");
        assertThat(Totp.codigoActual(SECRETO_RFC, 1111111109)).isEqualTo("081804");
        assertThat(Totp.codigoActual(SECRETO_RFC, 1234567890)).isEqualTo("005924");
        assertThat(Totp.codigoActual(SECRETO_RFC, 2000000000)).isEqualTo("279037");
    }

    @Test
    void aceptaUnPasoDeDesfaseYNadaMas() {
        long ahora = 1_700_000_000L;
        assertThat(Totp.verificar(SECRETO_RFC, Totp.codigoActual(SECRETO_RFC, ahora), ahora))
                .isTrue();
        assertThat(Totp.verificar(SECRETO_RFC, Totp.codigoActual(SECRETO_RFC, ahora - 30), ahora))
                .isTrue();
        assertThat(Totp.verificar(SECRETO_RFC, Totp.codigoActual(SECRETO_RFC, ahora + 30), ahora))
                .isTrue();
        assertThat(Totp.verificar(SECRETO_RFC, Totp.codigoActual(SECRETO_RFC, ahora - 90), ahora))
                .isFalse();
        assertThat(Totp.verificar(SECRETO_RFC, "12345", ahora)).isFalse();
        assertThat(Totp.verificar(SECRETO_RFC, "abcdef", ahora)).isFalse();
        assertThat(Totp.verificar(SECRETO_RFC, null, ahora)).isFalse();
    }

    @Test
    void enlaceOtpauth() {
        assertThat(Totp.enlace("AgendeX", "ana maría", "ABC"))
                .isEqualTo("otpauth://totp/AgendeX:ana%20mar%C3%ADa?secret=ABC&issuer=AgendeX"
                        + "&algorithm=SHA1&digits=6&period=30");
    }
}
