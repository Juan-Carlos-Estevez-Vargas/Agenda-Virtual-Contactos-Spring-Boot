package com.estevez.agenda.servicio;

import java.util.List;
import java.util.Locale;

/** Idiomas de la interfaz y de los correos. El primero es el predeterminado. */
public final class Idiomas {

    public static final List<Locale> ADMITIDOS =
            List.of(Locale.forLanguageTag("es"), Locale.ENGLISH, Locale.forLanguageTag("pt"), Locale.FRENCH);

    public static final Locale POR_DEFECTO = ADMITIDOS.getFirst();

    private Idiomas() {}

    /** El idioma admitido que corresponde (por su código), o español. */
    public static Locale admitido(Locale idioma) {
        return idioma == null ? POR_DEFECTO : admitido(idioma.getLanguage());
    }

    /** Igual, desde el código guardado en la cuenta ({@code es}, {@code en}...). */
    public static Locale admitido(String codigo) {
        return ADMITIDOS.stream()
                .filter(l -> l.getLanguage().equals(codigo))
                .findFirst()
                .orElse(POR_DEFECTO);
    }

    public static boolean esAdmitido(String codigo) {
        return ADMITIDOS.stream().anyMatch(l -> l.getLanguage().equals(codigo));
    }
}
