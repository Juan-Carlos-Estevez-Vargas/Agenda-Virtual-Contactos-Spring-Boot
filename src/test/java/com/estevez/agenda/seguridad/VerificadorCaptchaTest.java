package com.estevez.agenda.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class VerificadorCaptchaTest {

    RestClient.Builder builder;
    MockRestServiceServer servidor;
    VerificadorCaptcha captcha;

    @BeforeEach
    void preparar() {
        builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).build();
        captcha = new VerificadorCaptcha("clave-sitio", "clave-servidor", builder.build());
    }

    @Test
    void apagadoSinClavesYDejaPasar() {
        VerificadorCaptcha apagado = new VerificadorCaptcha("", " ", builder.build());
        assertThat(apagado.activo()).isFalse();
        assertThat(apagado.siteKeyPublica()).isNull();
        assertThat(apagado.verificar(null, "1.1.1.1")).isTrue();
    }

    @Test
    void apruebaSoloSiCloudflareDiceQueSi() {
        servidor.expect(requestTo(VerificadorCaptcha.URL_VERIFICAR))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(java.util.Map.of("response", "tok-ok", "remoteip", "1.1.1.1")))
                .andRespond(withSuccess("{\"success\":true}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo(VerificadorCaptcha.URL_VERIFICAR))
                .andRespond(withSuccess(
                        "{\"success\":false,\"error-codes\":[\"invalid-input-response\"]}",
                        MediaType.APPLICATION_JSON));

        assertThat(captcha.activo()).isTrue();
        assertThat(captcha.siteKeyPublica()).isEqualTo("clave-sitio");
        assertThat(captcha.verificar("tok-ok", "1.1.1.1")).isTrue();
        assertThat(captcha.verificar("tok-malo", "1.1.1.1")).isFalse();
        servidor.verify();
    }

    @Test
    void fallaCerradoSinTokenOSiCloudflareNoResponde() {
        assertThat(captcha.verificar(null, "1.1.1.1")).isFalse();
        assertThat(captcha.verificar(" ", "1.1.1.1")).isFalse();
        assertThat(captcha.verificar("x".repeat(3000), "1.1.1.1")).isFalse();

        servidor.expect(requestTo(VerificadorCaptcha.URL_VERIFICAR)).andRespond(withServerError());
        assertThat(captcha.verificar("tok", "1.1.1.1")).isFalse();
        servidor.verify();
    }

    @Test
    void laCspSoloAbreCloudflareConCaptcha() {
        assertThat(SeguridadConfig.csp(false)).doesNotContain("cloudflare").contains("frame-src 'none'");
        assertThat(SeguridadConfig.csp(true))
                .contains("script-src 'self' https://challenges.cloudflare.com")
                .contains("frame-src https://challenges.cloudflare.com");
    }
}
