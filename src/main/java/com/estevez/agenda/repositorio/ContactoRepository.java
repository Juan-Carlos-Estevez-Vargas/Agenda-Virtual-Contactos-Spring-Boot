package com.estevez.agenda.repositorio;

import com.estevez.agenda.dominio.Contacto;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/**
 * Toda consulta filtra por el dueño (autorización por fila). No hay método
 * que busque un contacto solo por su id. Las consultas JPA no ven la
 * papelera (ver {@link Contacto}); las nativas del final sí.
 */
public interface ContactoRepository extends JpaRepository<Contacto, Long> {

    @EntityGraph(attributePaths = {"grupos", "otrosTelefonos", "otrosCorreos"})
    Optional<Contacto> findByIdAndUsuarioId(Long id, Long usuarioId);

    /**
     * Búsqueda con filtros opcionales. {@code patron} ya viene en minúsculas,
     * con comodines escapados y entre {@code %}. Busca también en los
     * teléfonos y correos adicionales. Los grupos se cargan aparte (en lotes)
     * para no paginar en memoria.
     */
    @Query("""
            select c from Contacto c
            where c.usuario.id = :usuarioId
              and (:grupoId is null
                   or exists (select 1 from Contacto c2 join c2.grupos g where c2 = c and g.id = :grupoId))
              and (:soloFavoritos = false or c.favorito = true)
              and (:patron is null
                   or lower(c.nombre) like :patron escape '!'
                   or lower(c.email) like :patron escape '!'
                   or c.telefono like :patron escape '!'
                   or exists (select 1 from Contacto c3 join c3.otrosTelefonos t
                              where c3 = c and t.valor like :patron escape '!')
                   or exists (select 1 from Contacto c4 join c4.otrosCorreos e
                              where c4 = c and lower(e.valor) like :patron escape '!'))
            """)
    Page<Contacto> buscar(Long usuarioId, Long grupoId, boolean soloFavoritos, String patron, Pageable pageable);

    @EntityGraph(attributePaths = "grupos")
    List<Contacto> findByUsuarioId(Long usuarioId, Sort sort);

    List<Contacto> findByUsuarioIdAndFechaNacimientoIsNotNull(Long usuarioId);

    List<Contacto> findTop6ByUsuarioIdAndFavoritoTrueOrderByNombreAsc(Long usuarioId);

    long countByUsuarioId(Long usuarioId);

    long countByUsuarioIdAndFavoritoTrue(Long usuarioId);

    // --- Papelera (consultas nativas: ven los contactos borrados) ---

    @Query(
            value = "select * from contactos where usuario_id = :usuarioId and eliminado_en is not null"
                    + " order by eliminado_en desc",
            nativeQuery = true)
    List<Contacto> papelera(Long usuarioId);

    @Query(
            value = "select count(*) from contactos where usuario_id = :usuarioId and eliminado_en is not null",
            nativeQuery = true)
    long contarPapelera(Long usuarioId);

    @Modifying
    @Query(
            value = "update contactos set eliminado_en = null"
                    + " where id = :id and usuario_id = :usuarioId and eliminado_en is not null",
            nativeQuery = true)
    int restaurar(Long id, Long usuarioId);

    @Modifying
    @Query(
            value = "delete from contactos where id = :id and usuario_id = :usuarioId and eliminado_en is not null",
            nativeQuery = true)
    int borrarDeLaPapelera(Long id, Long usuarioId);

    @Modifying
    @Query(
            value = "delete from contactos where usuario_id = :usuarioId and eliminado_en is not null",
            nativeQuery = true)
    int vaciarPapelera(Long usuarioId);

    /** Borra de verdad lo que lleva en la papelera desde antes de {@code limite}. */
    @Modifying
    @Query(value = "delete from contactos where eliminado_en < :limite", nativeQuery = true)
    int purgarPapelera(LocalDateTime limite);
}
