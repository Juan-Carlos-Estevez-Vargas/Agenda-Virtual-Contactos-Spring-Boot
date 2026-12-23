package com.estevez.agenda.repositorio;

import com.estevez.agenda.dominio.CodigoRespaldo;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CodigoRespaldoRepository extends JpaRepository<CodigoRespaldo, Long> {

    Optional<CodigoRespaldo> findByUsuarioIdAndCodigoHashAndUsadoEnIsNull(Long usuarioId, String codigoHash);

    long countByUsuarioIdAndUsadoEnIsNull(Long usuarioId);

    @Modifying
    @Query("delete from CodigoRespaldo c where c.usuario.id = :usuarioId")
    void borrarDeUsuario(Long usuarioId);
}
