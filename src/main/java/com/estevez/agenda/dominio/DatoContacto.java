package com.estevez.agenda.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.List;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Un teléfono o correo adicional de un contacto, con su etiqueta (Móvil, Casa...). */
@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DatoContacto {

    /** Etiquetas que se ofrecen en el formulario. */
    public static final List<String> ETIQUETAS = List.of("Móvil", "Casa", "Trabajo", "Otro");

    public static final String OTRO = "Otro";

    @Column(nullable = false, length = 120)
    private String valor;

    @Column(nullable = false, length = 20)
    private String etiqueta;

    public DatoContacto(String valor, String etiqueta) {
        this.valor = valor;
        this.etiqueta = ETIQUETAS.contains(etiqueta) ? etiqueta : OTRO;
    }

    /**
     * Clave de traducción de la etiqueta ({@code etiqueta.movil}, ...). La
     * etiqueta se guarda siempre en español y se traduce al mostrarla.
     */
    public static String claveDe(String etiqueta) {
        return switch (etiqueta == null ? OTRO : etiqueta) {
            case "Móvil" -> "movil";
            case "Casa" -> "casa";
            case "Trabajo" -> "trabajo";
            default -> "otro";
        };
    }

    public String getClaveEtiqueta() {
        return claveDe(etiqueta);
    }
}
