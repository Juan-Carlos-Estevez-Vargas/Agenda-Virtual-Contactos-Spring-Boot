package com.estevez.agenda.web;

import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.Idiomas;
import com.estevez.agenda.servicio.UsuarioService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

/**
 * {@code ?idioma=en} cambia el idioma de la interfaz (solo a uno de los
 * admitidos) y, con la sesión iniciada, lo guarda en la cuenta para que los
 * correos lleguen en ese idioma.
 */
@Component
public final class InterceptorIdioma extends LocaleChangeInterceptor {

    private final UsuarioService usuarios;

    public InterceptorIdioma(UsuarioService usuarios) {
        this.usuarios = usuarios;
        setParamName("idioma");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws ServletException {
        String pedido = request.getParameter(getParamName());
        if (pedido == null || !Idiomas.esAdmitido(pedido)) {
            return true;
        }
        boolean seguir = super.preHandle(request, response, handler);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado yo) {
            usuarios.cambiarIdioma(yo.getId(), Idiomas.admitido(pedido));
        }
        return seguir;
    }
}
