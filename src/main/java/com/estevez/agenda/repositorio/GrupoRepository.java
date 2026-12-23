package com.estevez.agenda.repositorio;

import com.estevez.agenda.dominio.Grupo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Toda consulta recibe el id del dueño: nunca se lee un grupo ajeno. */
public interface GrupoRepository extends JpaRepository<Grupo, Long> {

    List<Grupo> findByUsuarioIdOrderByNombreAsc(Long usuarioId);

    Optional<Grupo> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<Grupo> findByUsuarioIdAndNombreIgnoreCase(Long usuarioId, String nombre);

    boolean existsByUsuarioIdAndNombreIgnoreCase(Long usuarioId, String nombre);

    boolean existsByUsuarioIdAndNombreIgnoreCaseAndIdNot(Long usuarioId, String nombre, Long id);

    long countByUsuarioId(Long usuarioId);

    /** Grupos del usuario con cuántos contactos tiene cada uno. */
    @Query("""
            select g as grupo,
                   (select count(c) from Contacto c join c.grupos cg where cg = g) as total
            from Grupo g
            where g.usuario.id = :usuarioId
            order by g.nombre
            """)
    List<GrupoConTotal> resumen(Long usuarioId);

    interface GrupoConTotal {
        Grupo getGrupo();

        long getTotal();
    }
}
