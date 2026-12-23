package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.DatoContacto;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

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

    /** Claves de todos los teléfonos del contacto (principal y adicionales). */
    public static List<String> telefonos(Contacto c) {
        List<String> todos = new ArrayList<>();
        todos.add(c.getTelefono());
        c.getOtrosTelefonos().stream().map(DatoContacto::getValor).forEach(todos::add);
        return todos.stream()
                .map(Claves::telefono)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    /** Claves de todos los correos del contacto (principal y adicionales). */
    public static List<String> correos(Contacto c) {
        List<String> todos = new ArrayList<>();
        todos.add(c.getEmail());
        c.getOtrosCorreos().stream().map(DatoContacto::getValor).forEach(todos::add);
        return todos.stream()
                .map(Claves::email)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }
}
