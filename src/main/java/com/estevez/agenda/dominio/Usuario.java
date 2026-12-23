package com.estevez.agenda.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Persona registrada en la agenda. El usuario, los roles y las fechas los
 * controla el servidor: ningún formulario los enlaza directamente.
 */
@Entity
@Table(name = "usuarios")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String nombre;

    @Column(nullable = false, length = 50)
    private String apellido;

    @Column(length = 20)
    private String telefono;

    @Column(nullable = false, unique = true, length = 50, updatable = false)
    private String username;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Column(nullable = false, length = 100)
    private String password;

    /** Si la persona confirmó que el correo es suyo (o la cuenta es anterior a la verificación). */
    @Column(name = "email_verificado", nullable = false)
    private boolean emailVerificado = true;

    /** Correo nuevo que espera confirmación; mientras tanto vale {@link #email}. */
    @Column(name = "email_pendiente", length = 120)
    private String emailPendiente;

    /** Días antes del cumpleaños para avisar por correo; {@code null} = sin aviso. */
    @Column(name = "aviso_cumpleanos_dias")
    private Integer avisoCumpleanosDias;

    /** Secreto TOTP en Base32 (también mientras se configura, antes de activarlo). */
    @Column(name = "totp_secreto", length = 64)
    private String totpSecreto;

    @Column(name = "totp_activo", nullable = false)
    private boolean totpActivo;

    /** Suspendida por un administrador: no puede iniciar sesión. */
    @Column(nullable = false)
    private boolean suspendido;

    /** Ya vio (o saltó) el tutorial guiado del inicio. */
    @Column(name = "tutorial_visto", nullable = false)
    private boolean tutorialVisto;

    /** Idioma de la interfaz y de los correos ({@code es}, {@code en}, {@code pt}, {@code fr}). */
    @Column(nullable = false, length = 5)
    private String idioma = "es";

    @Column(name = "terminos_version", nullable = false, length = 20)
    private String terminosVersion;

    @Column(name = "terminos_aceptados_en", nullable = false)
    private LocalDateTime terminosAceptadosEn;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "usuario_roles",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "rol_id"))
    private Set<Rol> roles = new HashSet<>();

    @CreatedDate
    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @LastModifiedDate
    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    public boolean esAdmin() {
        return roles.stream().anyMatch(r -> Rol.ADMIN.equals(r.getNombre()));
    }

    public String getNombreCompleto() {
        return nombre + " " + apellido;
    }
}
