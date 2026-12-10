package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.TokenRecuperacion;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.TokenRecuperacionRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recuperación de contraseña por correo.
 *
 * <ul>
 *   <li>Solo se activa si hay servidor de correo ({@code SPRING_MAIL_HOST}),
 *       remitente ({@code CORREO_REMITENTE}) y URL pública ({@code URL_BASE}).
 *   <li>La respuesta es la misma exista o no el correo, para no revelar
 *       quién tiene cuenta.
 *   <li>El enlace lleva un token aleatorio de 256 bits; en la base solo queda
 *       su SHA-256. Vence en 30 minutos, sirve una vez y pedir otro anula el
 *       anterior.
 *   <li>El enlace se arma con {@code URL_BASE}, nunca con la cabecera
 *       {@code Host} de la solicitud (evita el envenenamiento del enlace).
 * </ul>
 */
@Service
public class RecuperacionService {

    static final Duration VIGENCIA = Duration.ofMinutes(30);

    /** 32 bytes en Base64 URL sin relleno = 43 caracteres. */
    private static final Pattern FORMATO_TOKEN = Pattern.compile("^[A-Za-z0-9_-]{43}$");

    private static final Logger LOG = LoggerFactory.getLogger(RecuperacionService.class);

    private final UsuarioRepository usuarios;
    private final TokenRecuperacionRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<JavaMailSender> correo;
    private final String remitente;
    private final String urlBase;
    private final boolean hayServidor;
    private final Clock reloj;
    private final SecureRandom aleatorio = new SecureRandom();

    public RecuperacionService(
            UsuarioRepository usuarios,
            TokenRecuperacionRepository tokens,
            PasswordEncoder passwordEncoder,
            ObjectProvider<JavaMailSender> correo,
            @Value("${app.correo.remitente:}") String remitente,
            @Value("${app.url-base:}") String urlBase,
            @Value("${spring.mail.host:}") String servidorCorreo,
            Clock reloj) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.correo = correo;
        this.remitente = remitente == null ? "" : remitente.trim();
        this.urlBase = urlBase == null ? "" : urlBase.trim().replaceAll("/+$", "");
        this.hayServidor = servidorCorreo != null && !servidorCorreo.isBlank();
        this.reloj = reloj;
    }

    public boolean activo() {
        return hayServidor && correo.getIfAvailable() != null && !remitente.isEmpty() && !urlBase.isEmpty();
    }

    /** Envía el enlace si el correo tiene cuenta. No dice si la tiene. */
    @Transactional
    public void solicitar(String email) {
        if (!activo() || email == null || email.isBlank()) {
            return;
        }
        Optional<Usuario> encontrado = usuarios.findByEmailIgnoreCase(Texto.normalizarEmail(email));
        if (encontrado.isEmpty()) {
            return;
        }
        Usuario usuario = encontrado.get();
        tokens.borrarDeUsuario(usuario.getId());

        String token = nuevoToken();
        LocalDateTime ahora = LocalDateTime.now(reloj);
        tokens.save(new TokenRecuperacion(usuario, hash(token), ahora, ahora.plus(VIGENCIA)));

        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(usuario.getEmail());
        mensaje.setSubject("AgendeX: cambia tu contraseña");
        mensaje.setText("Hola, " + usuario.getNombre() + ".\n\n"
                + "Alguien pidió cambiar la contraseña de tu cuenta de AgendeX. Si fuiste tú, abre este enlace"
                + " en los próximos 30 minutos:\n\n"
                + urlBase + "/recuperar/" + token + "\n\n"
                + "Si no lo pediste, ignora este correo: tu contraseña sigue igual.\n");
        try {
            correo.getObject().send(mensaje);
        } catch (MailException e) {
            // Sin datos personales en el log: solo el id de la cuenta.
            LOG.warn("No se pudo enviar el correo de recuperación a la cuenta {}", usuario.getId());
        }
    }

    /** {@code true} si el enlace existe, no se usó y no ha vencido. */
    @Transactional(readOnly = true)
    public boolean enlaceValido(String token) {
        return buscarVigente(token).isPresent();
    }

    /** Cambia la contraseña, gasta el enlace y devuelve el id de la cuenta. */
    @Transactional
    public Long restablecer(String token, String nueva) {
        TokenRecuperacion t = buscarVigente(token)
                .orElseThrow(() -> new ReglaNegocioException(
                        null, "El enlace ya no sirve. Pide uno nuevo desde la página de recuperación."));
        t.getUsuario().setPassword(passwordEncoder.encode(nueva));
        t.marcarUsado(LocalDateTime.now(reloj));
        return t.getUsuario().getId();
    }

    private Optional<TokenRecuperacion> buscarVigente(String token) {
        if (!activo() || token == null || !FORMATO_TOKEN.matcher(token).matches()) {
            return Optional.empty();
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return tokens.findByTokenHash(hash(token)).filter(t -> t.vigente(ahora));
    }

    private String nuevoToken() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
