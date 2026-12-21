package com.estevez.agenda.seguridad;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Códigos de un solo uso por tiempo (TOTP, RFC 6238): HMAC-SHA1, 6 dígitos,
 * pasos de 30 segundos. Es lo que usan Google Authenticator, Microsoft
 * Authenticator, Authy, 1Password y similares. Sin dependencias externas.
 */
public final class Totp {

    static final int PASO_SEGUNDOS = 30;
    static final int DIGITOS = 6;
    private static final String ALFABETO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Totp() {}

    /** Secreto nuevo de 160 bits en Base32 (32 caracteres). */
    public static String nuevoSecreto() {
        byte[] bytes = new byte[20];
        ALEATORIO.nextBytes(bytes);
        return base32(bytes);
    }

    /**
     * Revisa un código aceptando un paso antes y uno después (relojes un poco
     * desfasados). Compara en tiempo constante.
     */
    public static boolean verificar(String secreto, String codigo, long epochSegundos) {
        if (secreto == null || codigo == null) {
            return false;
        }
        String limpio = codigo.replace(" ", "");
        if (limpio.length() != DIGITOS || !limpio.chars().allMatch(Character::isDigit)) {
            return false;
        }
        long paso = epochSegundos / PASO_SEGUNDOS;
        boolean valido = false;
        for (long p = paso - 1; p <= paso + 1; p++) {
            valido |= MessageDigest.isEqual(
                    codigo(secreto, p).getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                    limpio.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        }
        return valido;
    }

    /** Código para un paso de tiempo (público para las pruebas). */
    public static String codigo(String secreto, long paso) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(desdeBase32(secreto), "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(paso).array());
            int desplazamiento = hash[hash.length - 1] & 0x0f;
            int binario = ((hash[desplazamiento] & 0x7f) << 24)
                    | ((hash[desplazamiento + 1] & 0xff) << 16)
                    | ((hash[desplazamiento + 2] & 0xff) << 8)
                    | (hash[desplazamiento + 3] & 0xff);
            return String.format(Locale.ROOT, "%06d", binario % 1_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA1 no disponible", e);
        }
    }

    public static String codigoActual(String secreto, long epochSegundos) {
        return codigo(secreto, epochSegundos / PASO_SEGUNDOS);
    }

    /** Enlace otpauth:// que leen las apps al escanear el código QR. */
    public static String enlace(String emisor, String cuenta, String secreto) {
        String e = codificar(emisor);
        return "otpauth://totp/" + e + ":" + codificar(cuenta) + "?secret=" + secreto + "&issuer=" + e
                + "&algorithm=SHA1&digits=6&period=30";
    }

    private static String codificar(String texto) {
        return java.net.URLEncoder.encode(texto, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    static String base32(byte[] datos) {
        StringBuilder sb = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte b : datos) {
            buffer = (buffer << 8) | (b & 0xff);
            bits += 8;
            while (bits >= 5) {
                sb.append(ALFABETO.charAt((buffer >> (bits - 5)) & 31));
                bits -= 5;
            }
            buffer &= (1 << bits) - 1;
        }
        if (bits > 0) {
            sb.append(ALFABETO.charAt((buffer << (5 - bits)) & 31));
        }
        return sb.toString();
    }

    static byte[] desdeBase32(String texto) {
        String limpio = texto.replace("=", "").replace(" ", "");
        ByteBuffer salida = ByteBuffer.allocate(limpio.length() * 5 / 8);
        int buffer = 0;
        int bits = 0;
        for (int i = 0; i < limpio.length(); i++) {
            char c = limpio.charAt(i);
            // Minúsculas ASCII a mayúsculas sin depender del idioma.
            int valor = ALFABETO.indexOf(c >= 'a' && c <= 'z' ? (char) (c - 'a' + 'A') : c);
            if (valor < 0) {
                throw new IllegalArgumentException("Secreto Base32 inválido");
            }
            buffer = (buffer << 5) | valor;
            bits += 5;
            if (bits >= 8) {
                salida.put((byte) (buffer >> (bits - 8)));
                bits -= 8;
            }
            buffer &= (1 << bits) - 1;
        }
        return java.util.Arrays.copyOf(salida.array(), salida.position());
    }
}
