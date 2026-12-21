package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.TokenApi;
import com.estevez.agenda.repositorio.TokenApiRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Claves personales de la API REST. La clave completa se muestra una sola
 * vez, al crearla; después solo queda su SHA-256 y el prefijo.
 */
@Service
@Transactional
public class TokenApiService {

    /** Todas las claves empiezan así, para reconocerlas (y que los escáneres de secretos las vean). */
    public static final String PREFIJO = "agx_";

    public static final int MAX_POR_CUENTA = 10;

    /** El último uso se guarda como mucho una vez por minuto, para no escribir en cada petición. */
    private static final Duration PRECISION_ULTIMO_USO = Duration.ofMinutes(1);

    private final TokenApiRepository tokens;
    private final UsuarioRepository usuarios;
    private final Clock reloj;
    private final SecureRandom aleatorio = new SecureRandom();

    public TokenApiService(TokenApiRepository tokens, UsuarioRepository usuarios, Clock reloj) {
        this.tokens = tokens;
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    /** Clave recién creada: {@code clave} solo existe en esta respuesta. */
    public record Creado(TokenApi token, String clave) {}

    public Creado crear(Long usuarioId, String nombre) {
        String limpio = nombre == null ? "" : nombre.strip();
        if (limpio.isEmpty() || limpio.length() > 60) {
            throw new ReglaNegocioException("nombre", "Ponle un nombre de hasta 60 caracteres a la clave.");
        }
        if (tokens.countByUsuarioId(usuarioId) >= MAX_POR_CUENTA) {
            throw new ReglaNegocioException(
                    "nombre", "Puedes tener hasta " + MAX_POR_CUENTA + " claves. Revoca alguna que no uses.");
        }
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String clave = PREFIJO + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        TokenApi token = tokens.save(new TokenApi(
                usuarios.getReferenceById(usuarioId),
                limpio,
                Correo.hash(clave),
                clave.substring(0, PREFIJO.length() + 4),
                LocalDateTime.now(reloj)));
        return new Creado(token, clave);
    }

    @Transactional(readOnly = true)
    public List<TokenApi> listar(Long usuarioId) {
        return tokens.findByUsuarioIdOrderByCreadoEnDesc(usuarioId);
    }

    public void revocar(Long usuarioId, Long tokenId) {
        TokenApi token = tokens.findByIdAndUsuarioId(tokenId, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La clave no existe."));
        tokens.delete(token);
    }

    /**
     * Dueño de la clave, si es válida y la cuenta puede entrar (no suspendida y
     * con el correo confirmado). Anota el último uso.
     */
    public Optional<UsuarioAutenticado> autenticar(String clave) {
        if (!formatoValido(clave)) {
            return Optional.empty();
        }
        return tokens.findByTokenHash(Correo.hash(clave))
                .map(token -> {
                    LocalDateTime ahora = LocalDateTime.now(reloj);
                    if (token.getUltimoUsoEn() == null
                            || token.getUltimoUsoEn().plus(PRECISION_ULTIMO_USO).isBefore(ahora)) {
                        token.setUltimoUsoEn(ahora);
                    }
                    return token.getUsuario();
                })
                .filter(u -> !u.isSuspendido() && u.isEmailVerificado())
                .map(UsuarioAutenticado::new);
    }

    static boolean formatoValido(String clave) {
        if (clave == null || !clave.startsWith(PREFIJO) || clave.length() != PREFIJO.length() + 43) {
            return false;
        }
        for (int i = PREFIJO.length(); i < clave.length(); i++) {
            char c = clave.charAt(i);
            boolean valido =
                    (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '-' || c == '_';
            if (!valido) {
                return false;
            }
        }
        return true;
    }
}
