package com.estevez.agenda.servicio;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.StandardCharsets;
import java.nio.charset.UnsupportedCharsetException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lectura de archivos vCard (.vcf) 2.1, 3.0 y 4.0 sin dependencias externas.
 * Entiende lo que exportan Android, iPhone, Google Contacts y Outlook: líneas
 * dobladas, {@code QUOTED-PRINTABLE}, {@code CHARSET} y valores escapados.
 * Solo toma los campos que guarda la agenda.
 */
public final class Vcard {

    private Vcard() {}

    /** Un teléfono o correo con su etiqueta (Móvil, Casa, Trabajo u Otro). */
    public record Dato(String valor, String etiqueta) {}

    /**
     * Una tarjeta. De teléfonos, correos y categorías trae todos, en orden;
     * de lo demás, el primer valor.
     */
    public record Tarjeta(
            String nombre,
            List<Dato> telefonos,
            List<Dato> correos,
            String cumpleanos,
            String direccion,
            String notas,
            List<String> categorias) {

        public String telefono() {
            return telefonos.isEmpty() ? null : telefonos.getFirst().valor();
        }

        public String email() {
            return correos.isEmpty() ? null : correos.getFirst().valor();
        }

        public String categoria() {
            return categorias.isEmpty() ? null : categorias.getFirst();
        }
    }

    /** Un campo leído: sus parámetros (TYPE=CELL...) y su valor. */
    private record Campo(List<String> parametros, String valor) {}

    public static List<Tarjeta> leer(String texto) {
        List<String> lineas = desdoblar(texto);
        List<Tarjeta> tarjetas = new ArrayList<>();
        Map<String, List<Campo>> actual = null;
        for (String linea : lineas) {
            if (linea.isBlank()) {
                continue;
            }
            String mayus = linea.strip().toUpperCase(Locale.ROOT);
            if (mayus.equals("BEGIN:VCARD")) {
                actual = new LinkedHashMap<>();
                continue;
            }
            if (mayus.equals("END:VCARD")) {
                if (actual != null) {
                    tarjetas.add(tarjeta(actual));
                }
                actual = null;
                continue;
            }
            if (actual == null) {
                continue;
            }
            int dosPuntos = indiceDosPuntos(linea);
            if (dosPuntos < 0) {
                continue;
            }
            String[] partes = linea.substring(0, dosPuntos).split(";");
            // "item1.TEL" (iPhone) -> "TEL"
            String campo = partes[0].replaceFirst("^[^.]*\\.", "").toUpperCase(Locale.ROOT);
            String valor = linea.substring(dosPuntos + 1);
            boolean qp = false;
            Charset charset = StandardCharsets.UTF_8;
            for (int i = 1; i < partes.length; i++) {
                String p = partes[i].toUpperCase(Locale.ROOT);
                if (p.equals("ENCODING=QUOTED-PRINTABLE") || p.equals("QUOTED-PRINTABLE")) {
                    qp = true;
                } else if (p.startsWith("CHARSET=")) {
                    charset = charset(partes[i].substring(8), charset);
                }
            }
            if (qp) {
                valor = quotedPrintable(valor, charset);
            }
            List<String> parametros = new ArrayList<>();
            for (int i = 1; i < partes.length; i++) {
                parametros.add(partes[i].toUpperCase(Locale.ROOT));
            }
            actual.computeIfAbsent(campo, k -> new ArrayList<>()).add(new Campo(parametros, valor));
        }
        return tarjetas;
    }

    private static Tarjeta tarjeta(Map<String, List<Campo>> todos) {
        Map<String, String> campos = new LinkedHashMap<>();
        todos.forEach((k, v) -> campos.put(k, v.getFirst().valor()));
        String nombre = desescapar(campos.get("FN"));
        if (Texto.limpiar(nombre) == null && campos.containsKey("N")) {
            // N = apellidos;nombres;adicionales;prefijo;sufijo
            List<String> n = componentes(campos.get("N"));
            List<String> orden = new ArrayList<>();
            agregarSiHay(orden, n, 3);
            agregarSiHay(orden, n, 1);
            agregarSiHay(orden, n, 2);
            agregarSiHay(orden, n, 0);
            agregarSiHay(orden, n, 4);
            nombre = String.join(" ", orden);
        }
        if (Texto.limpiar(nombre) == null && campos.containsKey("ORG")) {
            nombre = String.join(" ", componentes(campos.get("ORG")));
        }
        String direccion = null;
        if (campos.containsKey("ADR")) {
            // ADR = apartado;extendida;calle;ciudad;región;código;país
            List<String> partes = componentes(campos.get("ADR")).stream()
                    .map(String::strip)
                    .filter(s -> !s.isEmpty())
                    .toList();
            direccion = partes.isEmpty() ? null : String.join(", ", partes);
        }
        List<String> categorias = new ArrayList<>();
        for (Campo c : todos.getOrDefault("CATEGORIES", List.of())) {
            for (String parte : dividir(c.valor(), ',')) {
                String limpia = Texto.limpiar(desescapar(parte));
                if (limpia != null && !categorias.contains(limpia)) {
                    categorias.add(limpia);
                }
            }
        }
        List<Dato> telefonos = new ArrayList<>();
        for (Campo c : todos.getOrDefault("TEL", List.of())) {
            String v = Texto.limpiar(telefono(desescapar(c.valor())));
            if (v != null) {
                telefonos.add(new Dato(v, etiqueta(c.parametros())));
            }
        }
        List<Dato> correos = new ArrayList<>();
        for (Campo c : todos.getOrDefault("EMAIL", List.of())) {
            String v = Texto.limpiar(desescapar(c.valor()));
            if (v != null) {
                correos.add(new Dato(v, etiqueta(c.parametros())));
            }
        }
        return new Tarjeta(
                Texto.limpiar(nombre),
                List.copyOf(telefonos),
                List.copyOf(correos),
                cumpleanos(campos.get("BDAY")),
                Texto.limpiar(direccion),
                Texto.limpiar(desescapar(campos.get("NOTE"))),
                List.copyOf(categorias));
    }

    /** CELL -> Móvil, HOME -> Casa, WORK -> Trabajo; lo demás, Otro. */
    static String etiqueta(List<String> parametros) {
        String todos = String.join(";", parametros);
        if (todos.contains("CELL") || todos.contains("MOBILE")) {
            return "Móvil";
        }
        if (todos.contains("WORK")) {
            return "Trabajo";
        }
        if (todos.contains("HOME")) {
            return "Casa";
        }
        return "Otro";
    }

    private static void agregarSiHay(List<String> destino, List<String> partes, int i) {
        if (i < partes.size() && !partes.get(i).isBlank()) {
            destino.add(partes.get(i).strip());
        }
    }

    /** Quita "tel:" (vCard 4.0) y cambia los puntos por espacios (300.123.4567). */
    static String telefono(String valor) {
        if (valor == null) {
            return null;
        }
        String v = valor.strip();
        if (v.regionMatches(true, 0, "tel:", 0, 4)) {
            v = v.substring(4);
        }
        return v.replace('.', ' ').replaceAll("\\s+", " ");
    }

    /**
     * Fecha de nacimiento en AAAA-MM-DD. Acepta 19900131, 1990-01-31 y
     * 1990-01-31T00:00:00Z; sin año (--0131) no se puede guardar y se omite.
     */
    static String cumpleanos(String valor) {
        String v = Texto.limpiar(valor);
        if (v == null || v.startsWith("--")) {
            return null;
        }
        int t = v.indexOf('T');
        if (t > 0) {
            v = v.substring(0, t);
        }
        if (v.matches("\\d{8}")) {
            return v.substring(0, 4) + "-" + v.substring(4, 6) + "-" + v.substring(6);
        }
        return v;
    }

    /** Une las líneas dobladas: una línea que empieza con espacio o tabulador sigue la anterior. */
    static List<String> desdoblar(String texto) {
        String limpio = texto.startsWith("\uFEFF") ? texto.substring(1) : texto;
        String[] crudas = limpio.split("\r\n|\n|\r", -1);
        List<String> lineas = new ArrayList<>();
        for (String linea : crudas) {
            if (!lineas.isEmpty() && (linea.startsWith(" ") || linea.startsWith("\t"))) {
                int ultima = lineas.size() - 1;
                lineas.set(ultima, lineas.get(ultima) + linea.substring(1));
            } else if (!lineas.isEmpty() && lineas.get(lineas.size() - 1).endsWith("=") && esQp(lineas)) {
                // En QUOTED-PRINTABLE (vCard 2.1) un "=" al final une con la línea siguiente.
                int ultima = lineas.size() - 1;
                String anterior = lineas.get(ultima);
                lineas.set(ultima, anterior.substring(0, anterior.length() - 1) + linea);
            } else {
                lineas.add(linea);
            }
        }
        return lineas;
    }

    private static boolean esQp(List<String> lineas) {
        String ultima = lineas.get(lineas.size() - 1);
        int dosPuntos = indiceDosPuntos(ultima);
        return dosPuntos > 0
                && ultima.substring(0, dosPuntos).toUpperCase(Locale.ROOT).contains("QUOTED-PRINTABLE");
    }

    /** Primer ":" fuera de comillas (los parámetros pueden llevar comillas). */
    private static int indiceDosPuntos(String linea) {
        boolean comillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char c = linea.charAt(i);
            if (c == '"') {
                comillas = !comillas;
            } else if (c == ':' && !comillas) {
                return i;
            }
        }
        return -1;
    }

    static String quotedPrintable(String valor, Charset charset) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int i = 0; i < valor.length(); i++) {
            char c = valor.charAt(i);
            if (c == '=' && esHex(valor, i + 1) && esHex(valor, i + 2)) {
                bytes.write(Integer.parseInt(valor.substring(i + 1, i + 3), 16));
                i += 2;
            } else {
                byte[] b = String.valueOf(c).getBytes(charset);
                bytes.write(b, 0, b.length);
            }
        }
        return bytes.toString(charset);
    }

    private static boolean esHex(String s, int i) {
        return i < s.length() && Character.digit(s.charAt(i), 16) >= 0;
    }

    private static Charset charset(String nombre, Charset porDefecto) {
        try {
            return Charset.forName(nombre.replace("\"", ""));
        } catch (IllegalCharsetNameException | UnsupportedCharsetException e) {
            return porDefecto;
        }
    }

    /** Partes separadas por ";" sin escapar, ya desescapadas. */
    static List<String> componentes(String valor) {
        return dividir(valor, ';').stream().map(Vcard::desescapar).toList();
    }

    private static List<String> dividir(String valor, char separador) {
        List<String> partes = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < valor.length(); i++) {
            char c = valor.charAt(i);
            if (c == '\\' && i + 1 < valor.length()) {
                sb.append(c).append(valor.charAt(++i));
            } else if (c == separador) {
                partes.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        partes.add(sb.toString());
        return partes;
    }

    /** Deshace los escapes de RFC 6350: \\n, \\, \\; y \\\\. */
    static String desescapar(String valor) {
        if (valor == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < valor.length(); i++) {
            char c = valor.charAt(i);
            if (c == '\\' && i + 1 < valor.length()) {
                char s = valor.charAt(++i);
                sb.append(s == 'n' || s == 'N' ? '\n' : s);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
