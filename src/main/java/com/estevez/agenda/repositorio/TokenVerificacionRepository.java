package com.estevez.agenda.repositorio;

import com.estevez.agenda.dominio.TokenVerificacion;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TokenVerificacionRepository extends JpaRepository<TokenVerificacion, Long> {

    @EntityGraph(attributePaths = "usuario")
    Optional<TokenVerificacion> findByTokenHash(String tokenHash);

    /** Solo vale el último enlace de cada cuenta. */
    @Modifying
    @Query("delete from TokenVerificacion t where t.usuario.id = :usuarioId")
    void borrarDeUsuario(Long usuarioId);

    @Modifying
    @Query("delete from TokenVerificacion t where t.expiraEn < :ahora")
    int borrarVencidos(LocalDateTime ahora);
}
