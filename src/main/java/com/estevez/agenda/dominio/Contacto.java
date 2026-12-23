package com.estevez.agenda.dominio;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.SQLRestriction;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Contacto de la agenda. Siempre pertenece a un único usuario.
 *
 * <p>Los contactos en la papelera ({@code eliminado_en} con fecha) no existen
 * para JPA: {@link SQLRestriction} los filtra en toda consulta. Solo las
 * consultas nativas de la papelera los ven.
 */
@Entity
@Table(name = "contactos")
@SQLRestriction("eliminado_en is null")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class Contacto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    @ManyToMany
    @JoinTable(
            name = "contacto_grupos",
            joinColumns = @JoinColumn(name = "contacto_id"),
            inverseJoinColumns = @JoinColumn(name = "grupo_id"))
    @OrderBy("nombre")
    @BatchSize(size = 50)
    private Set<Grupo> grupos = new LinkedHashSet<>();

    /** Teléfonos además del principal. */
    @ElementCollection
    @CollectionTable(name = "contacto_telefonos", joinColumns = @JoinColumn(name = "contacto_id"))
    @OrderColumn(name = "posicion")
    @BatchSize(size = 50)
    private List<DatoContacto> otrosTelefonos = new ArrayList<>();

    /** Correos además del principal. */
    @ElementCollection
    @CollectionTable(name = "contacto_correos", joinColumns = @JoinColumn(name = "contacto_id"))
    @OrderColumn(name = "posicion")
    @BatchSize(size = 50)
    private List<DatoContacto> otrosCorreos = new ArrayList<>();

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(length = 20)
    private String telefono;

    @Column(length = 120)
    private String email;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    @Column(length = 150)
    private String direccion;

    @Column(length = 500)
    private String notas;

    @Column(nullable = false)
    private boolean favorito;

    /** Si tiene foto en {@code fotos_contacto}; evita consultarla en cada listado. */
    @Column(name = "con_foto", nullable = false)
    private boolean conFoto;

    @CreatedDate
    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @LastModifiedDate
    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    /** Cuándo se envió a la papelera; {@code null} si está activo. */
    @Column(name = "eliminado_en")
    private LocalDateTime eliminadoEn;

    public Contacto(Usuario usuario) {
        this.usuario = usuario;
    }

    /** Iniciales para el avatar (máximo dos letras). */
    public String getIniciales() {
        StringBuilder sb = new StringBuilder();
        for (String parte : nombre.trim().split("\\s+")) {
            if (!parte.isEmpty() && sb.length() < 2) {
                sb.appendCodePoint(Character.toUpperCase(parte.codePointAt(0)));
            }
        }
        return sb.toString();
    }
}
