package com.estevez.agenda.servicio;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Lectura y escritura de CSV (RFC 4180) sin dependencias externas. */
public final class Csv {

    /** Un teléfono como "+57 300 123" empieza con + pero no es una fórmula. */
    private static final Pattern TELEFONO = Pattern.compile("^\\+[0-9 ()-]+$");

    private Csv() {}

    /**
     * Escapa un valor para CSV. Si empieza con =, +, -, @, tabulador o retorno
     * se le antepone una comilla simple: así Excel no lo ejecuta como fórmula
     * (inyección CSV).
     */
    public static String celda(String valor) {
        if (valor == null || valor.isEmpty()) {
            return "";
        }
        String v = valor;
        char primero = v.charAt(0);
        if ((primero == '=' || primero == '+' || primero == '-' || primero == '@' || primero == '\t' || primero == '\r')
                && !TELEFONO.matcher(v).matches()) {
            v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r") || !v.equals(valor)) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    public static String linea(String... valores) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < valores.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(celda(valores[i]));
        }
        return sb.append("\r\n").toString();
    }

    /**
     * Lee todo el texto y devuelve las filas. Acepta comillas, comas y saltos
     * de línea dentro de comillas, y finales de línea LF o CRLF. El separador
     * es la coma, o el punto y coma si la primera línea solo usa ese (Excel en
     * español).
     *
     * @throws IllegalArgumentException si una comilla queda abierta.
     */
    public static List<List<String>> leer(String texto) {
        List<List<String>> filas = new ArrayList<>();
        List<String> fila = new ArrayList<>();
        StringBuilder celda = new StringBuilder();
        boolean enComillas = false;
        int i = texto.startsWith("\uFEFF") ? 1 : 0; // BOM de Excel
        char separador = separador(texto);
        while (i < texto.length()) {
            char c = texto.charAt(i);
            if (enComillas) {
                if (c == '"') {
                    if (i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
                        celda.append('"');
                        i++;
                    } else {
                        enComillas = false;
                    }
                } else {
                    celda.append(c);
                }
            } else if (c == '"') {
                enComillas = true;
            } else if (c == separador) {
                fila.add(celda.toString());
                celda.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < texto.length() && texto.charAt(i + 1) == '\n') {
                    i++;
                }
                fila.add(celda.toString());
                celda.setLength(0);
                agregarSiNoVacia(filas, fila);
                fila = new ArrayList<>();
            } else {
                celda.append(c);
            }
            i++;
        }
        if (enComillas) {
            throw new IllegalArgumentException("El archivo tiene una comilla sin cerrar.");
        }
        fila.add(celda.toString());
        agregarSiNoVacia(filas, fila);
        return filas;
    }

    static char separador(String texto) {
        int fin = texto.indexOf('\n');
        String primera = fin < 0 ? texto : texto.substring(0, fin);
        return primera.indexOf(';') >= 0 && primera.indexOf(',') < 0 ? ';' : ',';
    }

    private static void agregarSiNoVacia(List<List<String>> filas, List<String> fila) {
        boolean vacia = fila.stream().allMatch(String::isBlank);
        if (!vacia) {
            filas.add(fila);
        }
    }
}
