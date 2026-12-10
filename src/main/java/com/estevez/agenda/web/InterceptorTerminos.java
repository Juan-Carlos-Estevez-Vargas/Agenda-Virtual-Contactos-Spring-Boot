package com.estevez.agenda.web;

import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Si la política o los términos cambiaron de versión, lleva a la persona a
 * aceptarlos antes de seguir. La versión aceptada se recuerda en la sesión
 * para no consultar la base en cada página.
 *
 * <p>Las páginas legales, la salida, la exportación de contactos y el borrado
 * de cuenta quedan libres: quien no acepte puede llevarse sus datos e irse.
 */
@Component
public class InterceptorTerminos implements HandlerInterceptor {

    static final String ATRIBUTO = "terminosAceptados";

    private final UsuarioService usuarios;

    public InterceptorTerminos(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UsuarioAutenticado yo)) {
            return true;
        }
        String vigente = usuarios.versionTerminos();
        HttpSession sesion = request.getSession();
        if (vigente.equals(sesion.getAttribute(ATRIBUTO))) {
            return true;
        }
        if (vigente.equals(usuarios.buscar(yo.getId()).getTerminosVersion())) {
            sesion.setAttribute(ATRIBUTO, vigente);
            return true;
        }
        response.sendRedirect(request.getContextPath() + "/terminos/aceptar");
        return false;
    }
}
