package com.estevez.agenda.repositorio;

import com.estevez.agenda.dominio.Usuario;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsername(String username);

    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    /** Cuentas que nunca confirmaron el correo, creadas antes de {@code limite}. */
    List<Usuario> findByEmailVerificadoFalseAndCreadoEnBefore(LocalDateTime limite);

    /** Cuentas que pidieron el aviso de cumpleaños y pueden recibirlo. */
    List<Usuario> findByAvisoCumpleanosDiasIsNotNullAndEmailVerificadoTrueAndSuspendidoFalse();

    /** Fila del panel de administración: la cuenta y cuántos contactos tiene (sin ver cuáles). */
    interface CuentaConTotal {
        Usuario getUsuario();

        long getContactos();
    }

    @Query(value = """
                    select u as usuario,
                           (select count(c) from Contacto c where c.usuario = u) as contactos
                    from Usuario u
                    where (:patron is null
                           or lower(u.username) like :patron escape '!'
                           or lower(u.email) like :patron escape '!')
                    order by u.creadoEn desc, u.id desc
                    """, countQuery = """
                    select count(u) from Usuario u
                    where (:patron is null
                           or lower(u.username) like :patron escape '!'
                           or lower(u.email) like :patron escape '!')
                    """)
    Page<CuentaConTotal> cuentas(String patron, Pageable pageable);

    long countByEmailVerificadoFalse();

    long countByTotpActivoTrue();

    long countBySuspendidoTrue();

    long countByCreadoEnAfter(java.time.LocalDateTime desde);
}
