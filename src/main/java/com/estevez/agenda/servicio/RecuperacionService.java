package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.TokenRecuperacion;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.TokenRecuperacionRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recuperación de contraseña por correo.
 *
 * <ul>
 *   <li>Solo se activa si el correo está configurado (ver {@link Correo}).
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

    private final UsuarioRepository usuarios;
    private final TokenRecuperacionRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final Correo correo;
    private final Clock reloj;

    public RecuperacionService(
            UsuarioRepository usuarios,
            TokenRecuperacionRepository tokens,
            PasswordEncoder passwordEncoder,
            Correo correo,
            Clock reloj) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.correo = correo;
        this.reloj = reloj;
    }

    public boolean activo() {
        return correo.activo();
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

        String token = correo.nuevoToken();
        LocalDateTime ahora = LocalDateTime.now(reloj);
        tokens.save(new TokenRecuperacion(usuario, Correo.hash(token), ahora, ahora.plus(VIGENCIA)));

        correo.enviar(
                usuario.getEmail(),
                "AgendeX: cambia tu contraseña",
                "Hola, " + usuario.getNombre() + ".\n\n"
                        + "Alguien pidió cambiar la contraseña de tu cuenta de AgendeX. Si fuiste tú, abre este enlace"
                        + " en los próximos 30 minutos:\n\n"
                        + correo.enlace("/recuperar/" + token) + "\n\n"
                        + "Si no lo pediste, ignora este correo: tu contraseña sigue igual.\n",
                usuario.getId());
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
        if (!activo() || !Correo.formatoValido(token)) {
            return Optional.empty();
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return tokens.findByTokenHash(Correo.hash(token)).filter(t -> t.vigente(ahora));
    }
}
