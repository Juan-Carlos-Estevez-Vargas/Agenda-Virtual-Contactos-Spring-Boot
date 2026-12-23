package com.estevez.agenda.repositorio;

import com.estevez.agenda.dominio.TokenApi;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TokenApiRepository extends JpaRepository<TokenApi, Long> {

    @EntityGraph(attributePaths = "usuario")
    Optional<TokenApi> findByTokenHash(String tokenHash);

    List<TokenApi> findByUsuarioIdOrderByCreadoEnDesc(Long usuarioId);

    long countByUsuarioId(Long usuarioId);

    Optional<TokenApi> findByIdAndUsuarioId(Long id, Long usuarioId);
}
