package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Usuario;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Envío de correos y enlaces de un solo uso, compartido por la recuperación
 * de contraseña y la verificación del correo.
 *
 * <ul>
 *   <li>Solo se activa si hay servidor de correo ({@code SPRING_MAIL_HOST}),
 *       remitente ({@code CORREO_REMITENTE}) y URL pública ({@code URL_BASE}).
 *   <li>Los enlaces se arman con {@code URL_BASE}, nunca con la cabecera
 *       {@code Host} de la solicitud (evita el envenenamiento del enlace).
 *   <li>Los tokens son aleatorios de 256 bits; en la base solo queda su SHA-256.
 * </ul>
 */
@Component
public class Correo {

    /** 32 bytes en Base64 URL sin relleno = 43 caracteres. */
    private static final Pattern FORMATO_TOKEN = Pattern.compile("^[A-Za-z0-9_-]{43}$");

    private static final Logger LOG = LoggerFactory.getLogger(Correo.class);

    private final ObjectProvider<JavaMailSender> correo;
    private final String remitente;
    private final String urlBase;
    private final boolean hayServidor;
    private final SecureRandom aleatorio = new SecureRandom();
    private final Mensajes mensajes;

    public Correo(
            ObjectProvider<JavaMailSender> correo,
            @Value("${app.correo.remitente:}") String remitente,
            @Value("${app.url-base:}") String urlBase,
            @Value("${spring.mail.host:}") String servidorCorreo,
            Mensajes mensajes) {
        this.correo = correo;
        this.mensajes = mensajes;
        this.remitente = remitente == null ? "" : remitente.trim();
        this.urlBase = urlBase == null ? "" : urlBase.trim().replaceAll("/+$", "");
        this.hayServidor = servidorCorreo != null && !servidorCorreo.isBlank();
    }

    public boolean activo() {
        return hayServidor && correo.getIfAvailable() != null && !remitente.isEmpty() && !urlBase.isEmpty();
    }

    /** URL pública de una ruta de la app, por ejemplo {@code /recuperar/abc}. */
    public String enlace(String ruta) {
        return urlBase + ruta;
    }

    /**
     * Envía un correo de texto. Un fallo del servidor no corta la operación:
     * se anota en el log (sin datos personales, solo el id de la cuenta).
     */
    public void enviar(String para, String asunto, String texto, long cuentaId) {
        if (!activo()) {
            return;
        }
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(para);
        mensaje.setSubject(asunto);
        mensaje.setText(texto);
        try {
            correo.getObject().send(mensaje);
        } catch (MailException e) {
            LOG.warn("No se pudo enviar un correo a la cuenta {}", cuentaId);
        }
    }

    /** Idioma en que se le escribe a la cuenta. */
    public static Locale idioma(Usuario usuario) {
        return Idiomas.admitido(usuario.getIdioma());
    }

    /** Texto de {@code messages*.properties} en el idioma de la cuenta. */
    public String texto(Usuario usuario, String clave, Object... argumentos) {
        return mensajes.t(idioma(usuario), clave, argumentos);
    }

    /** Envía un correo con asunto y cuerpo traducidos al idioma de la cuenta. */
    public void enviar(Usuario usuario, String para, String claveAsunto, String claveTexto, Object... argumentos) {
        enviar(para, texto(usuario, claveAsunto), texto(usuario, claveTexto, argumentos), usuario.getId());
    }

    public String nuevoToken() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static boolean formatoValido(String token) {
        return token != null && FORMATO_TOKEN.matcher(token).matches();
    }

    public static String hash(String token) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
