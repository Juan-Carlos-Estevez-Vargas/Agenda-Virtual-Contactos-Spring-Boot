package com.estevez.agenda.repositorio;

import com.estevez.agenda.dominio.Contacto;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Toda consulta filtra por el dueño (autorización por fila). No hay método
 * que busque un contacto solo por su id.
 */
public interface ContactoRepository extends JpaRepository<Contacto, Long> {

    @EntityGraph(attributePaths = "grupo")
    Optional<Contacto> findByIdAndUsuarioId(Long id, Long usuarioId);

    /**
     * Búsqueda con filtros opcionales. {@code patron} ya viene en minúsculas,
     * con comodines escapados y entre {@code %}.
     */
    @EntityGraph(attributePaths = "grupo")
    @Query("""
            select c from Contacto c
            where c.usuario.id = :usuarioId
              and (:grupoId is null or c.grupo.id = :grupoId)
              and (:soloFavoritos = false or c.favorito = true)
              and (:patron is null
                   or lower(c.nombre) like :patron escape '!'
                   or lower(c.email) like :patron escape '!'
                   or c.telefono like :patron escape '!')
            """)
    Page<Contacto> buscar(Long usuarioId, Long grupoId, boolean soloFavoritos, String patron, Pageable pageable);

    @EntityGraph(attributePaths = "grupo")
    List<Contacto> findByUsuarioId(Long usuarioId, Sort sort);

    List<Contacto> findByUsuarioIdAndFechaNacimientoIsNotNull(Long usuarioId);

    List<Contacto> findTop6ByUsuarioIdAndFavoritoTrueOrderByNombreAsc(Long usuarioId);

    long countByUsuarioId(Long usuarioId);

    long countByUsuarioIdAndFavoritoTrue(Long usuarioId);
}
