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
 * Una cuenta que no ha confirmado su correo solo ve la página que se lo
 * pide. Cuando ya lo confirmó, se recuerda en la sesión para no consultar la
 * base en cada página.
 */
@Component
public class InterceptorVerificacion implements HandlerInterceptor {

    static final String ATRIBUTO = "correoVerificado";

    private final UsuarioService usuarios;

    public InterceptorVerificacion(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UsuarioAutenticado yo)) {
            return true;
        }
        HttpSession sesion = request.getSession();
        if (Boolean.TRUE.equals(sesion.getAttribute(ATRIBUTO))) {
            return true;
        }
        if (usuarios.buscar(yo.getId()).isEmailVerificado()) {
            sesion.setAttribute(ATRIBUTO, Boolean.TRUE);
            return true;
        }
        response.sendRedirect(request.getContextPath() + "/verificar");
        return false;
    }
}
