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

/**
 * Enlace para confirmar un correo. Guarda el correo que confirma: si la
 * persona lo cambia otra vez antes de abrirlo, el enlace viejo deja de valer.
 */
@Entity
@Table(name = "tokens_verificacion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TokenVerificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64, updatable = false)
    private String tokenHash;

    @Column(nullable = false, length = 120, updatable = false)
    private String email;

    @Column(name = "expira_en", nullable = false, updatable = false)
    private LocalDateTime expiraEn;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    public TokenVerificacion(
            Usuario usuario, String tokenHash, String email, LocalDateTime creadoEn, LocalDateTime expiraEn) {
        this.usuario = usuario;
        this.tokenHash = tokenHash;
        this.email = email;
        this.creadoEn = creadoEn;
        this.expiraEn = expiraEn;
    }

    public boolean vigente(LocalDateTime ahora) {
        return ahora.isBefore(expiraEn);
    }
}
