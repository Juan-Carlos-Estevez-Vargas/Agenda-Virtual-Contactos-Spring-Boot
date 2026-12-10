package com.estevez.agenda.formulario;

/** Reglas de validación compartidas por varios formularios. */
public final class Validaciones {

    /** Vacío, o de 7 a 20 caracteres con dígitos, espacios, +, -, ( y ). */
    public static final String TELEFONO = "^$|^\\+?[0-9 ()-]{7,20}$";

    public static final String TELEFONO_MENSAJE =
            "El teléfono debe tener de 7 a 20 caracteres: dígitos, espacios, +, - o paréntesis.";

    private Validaciones() {}
}
