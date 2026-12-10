package com.estevez.agenda.servicio;

import java.util.Locale;

/** Utilidades para limpiar texto antes de guardarlo. */
public final class Texto {

    private Texto() {}

    /** Quita espacios al inicio y al final; un texto vacío queda en {@code null}. */
    public static String limpiar(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.strip();
        return limpio.isEmpty() ? null : limpio;
    }

    public static String normalizarEmail(String email) {
        String limpio = limpiar(email);
        return limpio == null ? null : limpio.toLowerCase(Locale.ROOT);
    }

    /** Patrón para LIKE en minúsculas, con {@code %}, {@code _} y {@code !} escapados con {@code !}.
     * (No se usa la barra invertida porque MySQL la interpreta dentro de las
     * cadenas.) */
    public static String patronLike(String busqueda) {
        String limpio = limpiar(busqueda);
        if (limpio == null) {
            return null;
        }
        String escapado = limpio.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + escapado + "%";
    }
}
