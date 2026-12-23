package com.estevez.agenda.repositorio;

import com.estevez.agenda.dominio.Usuario;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsername(String username);

    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    /** Cuentas que nunca confirmaron el correo, creadas antes de {@code limite}. */
    List<Usuario> findByEmailVerificadoFalseAndCreadoEnBefore(LocalDateTime limite);
}
