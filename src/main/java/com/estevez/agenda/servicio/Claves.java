package com.estevez.agenda.servicio;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Claves para comparar contactos al buscar duplicados: el mismo nombre
 * escrito con o sin tildes, el mismo teléfono con o sin espacios o indicativo,
 * el mismo correo en mayúsculas o minúsculas.
 */
public final class Claves {

    private Claves() {}

    /** "  José   PÉREZ " -> "jose perez". */
    public static String nombre(String nombre) {
        String limpio = Texto.limpiar(nombre);
        if (limpio == null) {
            return null;
        }
        String sinTildes = Normalizer.normalize(limpio, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /**
     * Últimos 10 dígitos del teléfono: "+57 300 123 4567" y "3001234567" son
     * el mismo. Con menos de 7 dígitos no hay clave.
     */
    public static String telefono(String telefono) {
        if (telefono == null) {
            return null;
        }
        String digitos = telefono.replaceAll("\\D", "");
        if (digitos.length() < 7) {
            return null;
        }
        return digitos.length() > 10 ? digitos.substring(digitos.length() - 10) : digitos;
    }

    public static String email(String email) {
        return Texto.normalizarEmail(email);
    }
}
