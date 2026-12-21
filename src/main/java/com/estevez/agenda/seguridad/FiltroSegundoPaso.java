package com.estevez.agenda.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Mientras falte el código de la verificación en dos pasos, la sesión solo
 * puede ver la página que lo pide (y salir). Va en la cadena de seguridad,
 * así cubre todas las rutas, también las descargas.
 */
public class FiltroSegundoPaso extends OncePerRequestFilter {

    /** Atributo de sesión: la contraseña fue correcta pero falta el código. */
    public static final String PENDIENTE = "segundoPasoPendiente";

    public static final String RUTA = "/login/codigo";

    private static final List<String> LIBRES =
            List.of(RUTA, "/logout", "/error", "/favicon.ico", "/css/", "/js/", "/vendor/", "/images/");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        HttpSession sesion = request.getSession(false);
        if (sesion != null && Boolean.TRUE.equals(sesion.getAttribute(PENDIENTE)) && !libre(request)) {
            response.sendRedirect(request.getContextPath() + RUTA);
            return;
        }
        chain.doFilter(request, response);
    }

    private static boolean libre(HttpServletRequest request) {
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        return LIBRES.stream().anyMatch(l -> l.endsWith("/") ? ruta.startsWith(l) : ruta.equals(l));
    }
}
