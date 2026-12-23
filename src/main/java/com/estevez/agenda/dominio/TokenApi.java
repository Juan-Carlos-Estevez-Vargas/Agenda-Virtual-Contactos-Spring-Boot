package com.estevez.agenda.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Clave personal para usar la API REST. Solo se guarda su SHA-256. */
@Entity
@Table(name = "tokens_api")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TokenApi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 60, updatable = false)
    private String nombre;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64, updatable = false)
    private String tokenHash;

    /** Primeros caracteres de la clave, para reconocerla sin guardarla. */
    @Column(nullable = false, length = 12, updatable = false)
    private String prefijo;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @Setter
    @Column(name = "ultimo_uso_en")
    private LocalDateTime ultimoUsoEn;

    public TokenApi(Usuario usuario, String nombre, String tokenHash, String prefijo, LocalDateTime creadoEn) {
        this.usuario = usuario;
        this.nombre = nombre;
        this.tokenHash = tokenHash;
        this.prefijo = prefijo;
        this.creadoEn = creadoEn;
    }
}
