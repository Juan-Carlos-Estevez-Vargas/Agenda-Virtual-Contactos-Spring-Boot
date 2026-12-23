package com.estevez.agenda.dominio;

import java.io.Serial;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * El recurso no existe o pertenece a otra persona. Se responde igual en los
 * dos casos (404) para no revelar qué ids existen. El mensaje es una clave de
 * {@code messages*.properties}.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class RecursoNoEncontradoException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public RecursoNoEncontradoException(String clave) {
        super(clave);
    }
}
