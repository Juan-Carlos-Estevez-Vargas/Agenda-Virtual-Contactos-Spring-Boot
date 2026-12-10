package com.estevez.agenda.dominio;

/** Una acción válida en forma pero que rompe una regla (nombre repetido, etc.). */
public class ReglaNegocioException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String campo;

    public ReglaNegocioException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    /** Campo del formulario al que se refiere el error, o {@code null}. */
    public String getCampo() {
        return campo;
    }
}
