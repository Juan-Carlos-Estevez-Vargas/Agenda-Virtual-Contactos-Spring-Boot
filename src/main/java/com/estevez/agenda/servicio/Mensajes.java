package com.estevez.agenda.servicio;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.stereotype.Component;

/**
 * Textos traducidos de {@code messages*.properties}. Sin idioma explícito usa
 * el de la petición en curso (cookie de idioma o el del navegador).
 */
@Component
public class Mensajes {

    private final MessageSource fuente;

    public Mensajes(MessageSource fuente) {
        this.fuente = fuente;
    }

    public String t(String clave, Object... argumentos) {
        return t(LocaleContextHolder.getLocale(), clave, argumentos);
    }

    public String t(Locale idioma, String clave, Object... argumentos) {
        return fuente.getMessage(clave, argumentos, clave, idioma);
    }

    /** Errores de negocio y otros mensajes con clave y argumentos. */
    public String t(MessageSourceResolvable mensaje) {
        return fuente.getMessage(mensaje, LocaleContextHolder.getLocale());
    }

    /**
     * Para las vistas: los avisos ({@code msgExito}, {@code msgError}, {@code error})
     * llegan como clave con argumentos y se traducen al pintarlos.
     */
    public String texto(Object mensaje) {
        return mensaje instanceof MessageSourceResolvable m ? t(m) : String.valueOf(mensaje);
    }

    /** Aviso para guardar en el modelo o en un atributo flash; se traduce en la vista. */
    public static MessageSourceResolvable de(String clave, Object... argumentos) {
        return new DefaultMessageSourceResolvable(new String[] {clave}, argumentos.clone(), clave);
    }

    /** Copia serializable de un error de negocio, para guardarlo en un atributo flash. */
    public static MessageSourceResolvable de(MessageSourceResolvable mensaje) {
        return new DefaultMessageSourceResolvable(
                mensaje.getCodes(), mensaje.getArguments(), mensaje.getDefaultMessage());
    }
}
