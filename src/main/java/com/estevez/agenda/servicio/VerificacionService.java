package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.TokenVerificacion;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.TokenVerificacionRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verificación del correo de cada cuenta.
 *
 * <ul>
 *   <li>Solo se pide si el correo está configurado (ver {@link Correo}); sin
 *       servidor de correo las cuentas nacen verificadas.
 *   <li>Una cuenta nueva sin verificar puede entrar, pero solo ve la página
 *       que le pide confirmar (ver {@code InterceptorVerificacion}). Si en
 *       {@link #DIAS_PARA_BORRAR} días no lo confirma, se borra: así nadie
 *       aparta el correo de otra persona.
 *   <li>Al cambiar el correo en el perfil, el nuevo queda pendiente y la cuenta
 *       sigue con el anterior hasta abrir el enlace. Un error al escribirlo no
 *       deja a nadie por fuera.
 *   <li>El enlace vence en 24 horas y solo vale el último.
 * </ul>
 */
@Service
@Transactional
public class VerificacionService {

    static final Duration VIGENCIA = Duration.ofHours(24);
    static final int DIAS_PARA_BORRAR = 7;

    private static final Logger LOG = LoggerFactory.getLogger(VerificacionService.class);

    private final UsuarioRepository usuarios;
    private final TokenVerificacionRepository tokens;
    private final Correo correo;
    private final Clock reloj;

    public VerificacionService(
            UsuarioRepository usuarios, TokenVerificacionRepository tokens, Correo correo, Clock reloj) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.correo = correo;
        this.reloj = reloj;
    }

    /** {@code true} si las cuentas nuevas deben confirmar su correo. */
    @Transactional(readOnly = true)
    public boolean activa() {
        return correo.activo();
    }

    /** Envía el enlace a una cuenta recién creada. */
    public void alRegistrar(Usuario usuario) {
        if (!usuario.isEmailVerificado()) {
            enviar(usuario, usuario.getEmail(), false);
        }
    }

    /** Vuelve a enviar el enlace pendiente (al correo sin verificar o al correo nuevo). */
    public void reenviar(Long usuarioId) {
        Usuario usuario = buscar(usuarioId);
        if (!usuario.isEmailVerificado()) {
            enviar(usuario, usuario.getEmail(), false);
        } else if (usuario.getEmailPendiente() != null) {
            enviar(usuario, usuario.getEmailPendiente(), true);
        }
    }

    /**
     * Corrige el correo de una cuenta que aún no lo confirmó (por ejemplo, si
     * lo escribió mal al registrarse) y envía el enlace a la dirección nueva.
     */
    public void corregir(Long usuarioId, String email) {
        Usuario usuario = buscar(usuarioId);
        if (usuario.isEmailVerificado()) {
            throw new ReglaNegocioException("email", "Tu correo ya está confirmado; cámbialo desde tu perfil.");
        }
        String nuevo = Texto.normalizarEmail(email);
        if (usuarios.existsByEmailIgnoreCaseAndIdNot(nuevo, usuarioId)) {
            throw new ReglaNegocioException("email", "Ya hay una cuenta con ese correo.");
        }
        usuario.setEmail(nuevo);
        enviar(usuario, nuevo, false);
    }

    /**
     * Pide confirmar un correo nuevo desde el perfil. Devuelve {@code true} si
     * queda pendiente (se envió el enlace) y {@code false} si se cambió de una
     * vez porque no hay correo configurado.
     */
    public boolean cambiar(Usuario usuario, String nuevo) {
        if (!correo.activo()) {
            usuario.setEmail(nuevo);
            usuario.setEmailPendiente(null);
            return false;
        }
        if (!usuario.isEmailVerificado()) {
            usuario.setEmail(nuevo);
            enviar(usuario, nuevo, false);
            return true;
        }
        usuario.setEmailPendiente(nuevo);
        enviar(usuario, nuevo, true);
        return true;
    }

    /** Cancela el cambio de correo pendiente. */
    public void cancelarCambio(Long usuarioId) {
        Usuario usuario = buscar(usuarioId);
        usuario.setEmailPendiente(null);
        tokens.borrarDeUsuario(usuarioId);
    }

    /**
     * Confirma el correo del enlace. Devuelve el id de la cuenta o vacío si el
     * enlace no existe, venció o ya no corresponde al correo de la cuenta.
     */
    public Optional<Long> confirmar(String token) {
        if (!Correo.formatoValido(token)) {
            return Optional.empty();
        }
        Optional<TokenVerificacion> encontrado = tokens.findByTokenHash(Correo.hash(token));
        if (encontrado.isEmpty() || !encontrado.get().vigente(LocalDateTime.now(reloj))) {
            return Optional.empty();
        }
        TokenVerificacion t = encontrado.get();
        Usuario usuario = t.getUsuario();
        String email = t.getEmail();
        // Los correos se guardan normalizados (minúsculas), así que basta equals.
        if (email.equals(usuario.getEmail())) {
            usuario.setEmailVerificado(true);
        } else if (email.equals(usuario.getEmailPendiente())) {
            if (usuarios.existsByEmailIgnoreCaseAndIdNot(email, usuario.getId())) {
                // Otra cuenta lo tomó mientras tanto.
                usuario.setEmailPendiente(null);
                tokens.delete(t);
                return Optional.empty();
            }
            usuario.setEmail(email);
            usuario.setEmailPendiente(null);
            usuario.setEmailVerificado(true);
        } else {
            return Optional.empty();
        }
        tokens.delete(t);
        return Optional.of(usuario.getId());
    }

    /** Cada día a las 3:00 borra las cuentas sin verificar viejas y los enlaces vencidos. */
    @Scheduled(cron = "0 0 3 * * *", zone = "${app.zona-horaria:America/Bogota}")
    public void limpiar() {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        List<Usuario> viejas = usuarios.findByEmailVerificadoFalseAndCreadoEnBefore(ahora.minusDays(DIAS_PARA_BORRAR));
        usuarios.deleteAll(viejas);
        int vencidos = tokens.borrarVencidos(ahora);
        if (!viejas.isEmpty() || vencidos > 0) {
            LOG.info("Limpieza: {} cuentas sin verificar y {} enlaces vencidos borrados", viejas.size(), vencidos);
        }
    }

    private void enviar(Usuario usuario, String email, boolean esCambio) {
        if (!correo.activo()) {
            return;
        }
        tokens.borrarDeUsuario(usuario.getId());
        String token = correo.nuevoToken();
        LocalDateTime ahora = LocalDateTime.now(reloj);
        tokens.save(new TokenVerificacion(usuario, Correo.hash(token), email, ahora, ahora.plus(VIGENCIA)));
        String motivo = esCambio
                ? "Pediste usar este correo en tu cuenta de AgendeX."
                : "Creaste una cuenta en AgendeX con este correo.";
        correo.enviar(
                email,
                "AgendeX: confirma tu correo",
                "Hola, " + usuario.getNombre() + ".\n\n"
                        + motivo + " Para confirmarlo, abre este enlace en las próximas 24 horas:\n\n"
                        + correo.enlace("/confirmar-correo/" + token) + "\n\n"
                        + "Si no fuiste tú, ignora este correo.\n",
                usuario.getId());
    }

    private Usuario buscar(Long usuarioId) {
        return usuarios.findById(usuarioId).orElseThrow(() -> new RecursoNoEncontradoException("Cuenta no encontrada"));
    }
}
