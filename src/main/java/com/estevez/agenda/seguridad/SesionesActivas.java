package com.estevez.agenda.seguridad;

import java.util.List;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;

/**
 * Sesiones abiertas de cada cuenta, para cerrarlas cuando cambia la
 * contraseña o cuando la persona pide "cerrar sesión en todos lados".
 *
 * <p>Una sesión cerrada aquí queda vencida: en su próxima petición
 * {@code ConcurrentSessionFilter} la invalida y lleva a
 * {@code /login?sesionCerrada}. El registro vive en memoria, igual que el
 * bloqueo de login: sirve para una sola instancia.
 */
@Component
public class SesionesActivas {

    private final SessionRegistry registro;

    public SesionesActivas(SessionRegistry registro) {
        this.registro = registro;
    }

    /** Cuántas sesiones abiertas tiene la cuenta. */
    public int contar(Long usuarioId) {
        return sesionesDe(usuarioId).size();
    }

    /** Cierra todas las sesiones de la cuenta menos la indicada (puede ser {@code null}). */
    public int cerrarOtras(Long usuarioId, String sesionActual) {
        int cerradas = 0;
        for (SessionInformation s : sesionesDe(usuarioId)) {
            if (!s.getSessionId().equals(sesionActual)) {
                s.expireNow();
                cerradas++;
            }
        }
        return cerradas;
    }

    /** Cierra todas las sesiones de la cuenta. */
    public int cerrarTodas(Long usuarioId) {
        return cerrarOtras(usuarioId, null);
    }

    private List<SessionInformation> sesionesDe(Long usuarioId) {
        return registro.getAllPrincipals().stream()
                .filter(p -> p instanceof UsuarioAutenticado u && u.getId().equals(usuarioId))
                .flatMap(p -> registro.getAllSessions(p, false).stream())
                .toList();
    }
}
