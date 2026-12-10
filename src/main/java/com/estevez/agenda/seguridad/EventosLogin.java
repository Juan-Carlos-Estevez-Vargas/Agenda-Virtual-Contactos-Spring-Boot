package com.estevez.agenda.seguridad;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

/** Cuenta los fallos y aciertos de inicio de sesión para el bloqueo temporal. */
@Component
public class EventosLogin {

    private static final Logger log = LoggerFactory.getLogger(EventosLogin.class);

    private final IntentosLoginService intentos;

    public EventosLogin(IntentosLoginService intentos) {
        this.intentos = intentos;
    }

    @EventListener
    public void alFallar(AbstractAuthenticationFailureEvent evento) {
        intentos.registrarFallo(evento.getAuthentication().getName(), ip(evento.getAuthentication()));
        // Sin el usuario ni la IP en el log: son datos personales.
        log.info("Inicio de sesión fallido");
    }

    @EventListener
    public void alEntrar(AuthenticationSuccessEvent evento) {
        intentos.registrarExito(evento.getAuthentication().getName(), ip(evento.getAuthentication()));
    }

    /** IP de la petición, que Spring guarda en los detalles del intento. */
    private static String ip(Authentication auth) {
        if (auth.getDetails() instanceof WebAuthenticationDetails detalles) {
            return detalles.getRemoteAddress();
        }
        return "desconocida";
    }
}
