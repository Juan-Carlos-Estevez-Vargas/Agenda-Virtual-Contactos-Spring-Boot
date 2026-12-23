package com.estevez.agenda.dominio;

import java.io.Serial;
import java.io.Serializable;
import java.util.Arrays;
import org.springframework.context.MessageSourceResolvable;

/**
 * Una acción válida en forma pero que rompe una regla (nombre repetido, etc.).
 * El mensaje es una clave de {@code messages*.properties}: se traduce al
 * idioma de quien ve el error.
 */
public class ReglaNegocioException extends RuntimeException implements MessageSourceResolvable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String campo;
    private final Serializable[] argumentos;

    public ReglaNegocioException(String campo, String clave, Object... argumentos) {
        super(clave);
        this.campo = campo;
        // Números y textos: se guardan tal cual; cualquier otra cosa, como texto.
        this.argumentos = Arrays.stream(argumentos)
                .map(a -> a instanceof Serializable s ? s : String.valueOf(a))
                .toArray(Serializable[]::new);
    }

    /** Campo del formulario al que se refiere el error, o {@code null}. */
    public String getCampo() {
        return campo;
    }

    public String getClave() {
        return getMessage();
    }

    @Override
    public String[] getCodes() {
        return new String[] {getMessage()};
    }

    @Override
    public Object[] getArguments() {
        return argumentos.clone();
    }

    @Override
    public String getDefaultMessage() {
        return getMessage();
    }
}
