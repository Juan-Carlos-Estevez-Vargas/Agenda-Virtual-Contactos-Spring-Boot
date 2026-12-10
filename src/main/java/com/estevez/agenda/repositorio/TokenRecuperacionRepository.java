package com.estevez.agenda.repositorio;

import com.estevez.agenda.dominio.TokenRecuperacion;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TokenRecuperacionRepository extends JpaRepository<TokenRecuperacion, Long> {

    @EntityGraph(attributePaths = "usuario")
    Optional<TokenRecuperacion> findByTokenHash(String tokenHash);

    /** Invalida los enlaces anteriores de la persona (solo vale el último). */
    @Modifying
    @Query("delete from TokenRecuperacion t where t.usuario.id = :usuarioId")
    void borrarDeUsuario(Long usuarioId);
}
