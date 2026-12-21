package com.estevez.agenda.seguridad;

import com.estevez.agenda.seguridad.LimitadorSolicitudes.Accion;
import com.estevez.agenda.servicio.TokenApiService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentica las peticiones a {@code /api/**} con la cabecera
 * {@code Authorization: Bearer agx_...}. No usa la sesión ni las cookies,
 * así que la API no necesita CSRF. Cuentas suspendidas o con el correo sin
 * confirmar no entran.
 */
public class FiltroTokenApi extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final TokenApiService tokens;
    private final LimitadorSolicitudes limitador;

    public FiltroTokenApi(TokenApiService tokens, LimitadorSolicitudes limitador) {
        this.tokens = tokens;
        this.limitador = limitador;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain cadena)
            throws ServletException, IOException {
        if (!limitador.permitir(Accion.API, request.getRemoteAddr())) {
            response.setStatus(429);
            response.setHeader("Retry-After", "3600");
            response.setContentType("application/problem+json");
            response.getWriter()
                    .write("{\"status\":429,\"title\":\"Too Many Requests\","
                            + "\"detail\":\"Hiciste demasiadas peticiones. Intenta más tarde.\"}");
            return;
        }
        String cabecera = request.getHeader("Authorization");
        if (cabecera != null && cabecera.startsWith(BEARER)) {
            tokens.autenticar(cabecera.substring(BEARER.length()).strip()).ifPresent(yo -> {
                SecurityContext contexto = SecurityContextHolder.createEmptyContext();
                contexto.setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(yo, null, yo.getAuthorities()));
                SecurityContextHolder.setContext(contexto);
            });
        }
        cadena.doFilter(request, response);
    }
}
