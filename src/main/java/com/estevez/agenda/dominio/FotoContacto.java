package com.estevez.agenda.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Miniatura JPEG de un contacto. Va en su propia tabla para que el listado de
 * contactos no cargue los bytes de las fotos.
 */
@Entity
@Table(name = "fotos_contacto")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FotoContacto {

    /** Tope de la miniatura ya comprimida, igual al de la columna. */
    public static final int MAX_BYTES = 60_000;

    @Id
    @Column(name = "contacto_id")
    private Long contactoId;

    @Column(nullable = false, length = MAX_BYTES)
    private byte[] contenido;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    public FotoContacto(Long contactoId, byte[] contenido, LocalDateTime actualizadoEn) {
        this.contactoId = contactoId;
        reemplazar(contenido, actualizadoEn);
    }

    public final void reemplazar(byte[] nuevo, LocalDateTime cuando) {
        this.contenido = nuevo.clone();
        this.actualizadoEn = cuando;
    }

    public byte[] getContenido() {
        return contenido.clone();
    }
}
