package com.estevez.agenda.seguridad;

import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * CAPTCHA de Cloudflare Turnstile para el registro y la recuperación de
 * contraseña. Solo se activa cuando están las dos claves
 * ({@code TURNSTILE_SITE_KEY} y {@code TURNSTILE_SECRET_KEY}); sin ellas la
 * app funciona igual y no carga nada de Cloudflare.
 *
 * <p>El token que manda el navegador se valida siempre en el servidor. Si
 * Cloudflare no responde, la solicitud se rechaza (falla cerrado).
 */
@Component
public class VerificadorCaptcha {

    /** Nombre del campo que agrega el widget al formulario. */
    public static final String CAMPO = "cf-turnstile-response";

    static final String URL_VERIFICAR = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    /** Origen que la CSP debe permitir cuando el CAPTCHA está activo. */
    public static final String ORIGEN = "https://challenges.cloudflare.com";

    private static final Logger LOG = LoggerFactory.getLogger(VerificadorCaptcha.class);
    private static final int MAX_TOKEN = 2048;

    private final String siteKey;
    private final String secretKey;
    private final RestClient cliente;

    @Autowired
    public VerificadorCaptcha(
            @Value("${app.turnstile.site-key:}") String siteKey,
            @Value("${app.turnstile.secret-key:}") String secretKey,
            RestClient.Builder builder) {
        this(siteKey, secretKey, builder.clone().requestFactory(conTiempos()).build());
    }

    VerificadorCaptcha(String siteKey, String secretKey, RestClient cliente) {
        this.siteKey = siteKey == null ? "" : siteKey.trim();
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.cliente = cliente;
    }

    public boolean activo() {
        return !siteKey.isEmpty() && !secretKey.isEmpty();
    }

    /** Clave pública para el widget, o {@code null} si el CAPTCHA está apagado. */
    public String siteKeyPublica() {
        return activo() ? siteKey : null;
    }

    /** {@code true} si el CAPTCHA está apagado o si Cloudflare aprueba el token. */
    public boolean verificar(String token, String ip) {
        if (!activo()) {
            return true;
        }
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN) {
            return false;
        }
        MultiValueMap<String, String> datos = new LinkedMultiValueMap<>();
        datos.add("secret", secretKey);
        datos.add("response", token);
        if (ip != null) {
            datos.add("remoteip", ip);
        }
        try {
            Map<String, Object> respuesta = cliente.post()
                    .uri(URL_VERIFICAR)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(datos)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
            return respuesta != null && Boolean.TRUE.equals(respuesta.get("success"));
        } catch (RestClientException e) {
            LOG.warn(
                    "No se pudo validar el CAPTCHA con Cloudflare: {}",
                    e.getClass().getSimpleName());
            return false;
        }
    }

    private static SimpleClientHttpRequestFactory conTiempos() {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        return fabrica;
    }
}
