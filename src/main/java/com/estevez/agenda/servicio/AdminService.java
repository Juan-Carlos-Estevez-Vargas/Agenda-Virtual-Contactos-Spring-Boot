package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.Rol;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.ContactoRepository;
import com.estevez.agenda.repositorio.RolRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import com.estevez.agenda.repositorio.UsuarioRepository.CuentaConTotal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Panel de administración. Muestra las cuentas y sus totales, nunca los
 * contactos de nadie. Permite suspender, reactivar y borrar cuentas (nunca la
 * propia).
 *
 * <p>Quién es administrador se define con {@code ADMIN_USUARIOS} (nombres de
 * usuario separados por comas): al arrancar, esas cuentas reciben el rol.
 */
@Service
@Transactional
public class AdminService {

    public static final int TAMANO_PAGINA = 20;

    private static final Logger LOG = LoggerFactory.getLogger(AdminService.class);

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final ContactoRepository contactos;
    private final String administradores;
    private final Clock reloj;

    public AdminService(
            UsuarioRepository usuarios,
            RolRepository roles,
            ContactoRepository contactos,
            @Value("${app.admin.usuarios:}") String administradores,
            Clock reloj) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.contactos = contactos;
        this.administradores = administradores == null ? "" : administradores;
        this.reloj = reloj;
    }

    /** Números generales del panel. */
    public record Estadisticas(
            long cuentas,
            long nuevasUltimaSemana,
            long sinVerificar,
            long conDosPasos,
            long suspendidas,
            long contactos) {}

    @Transactional(readOnly = true)
    public Estadisticas estadisticas() {
        return new Estadisticas(
                usuarios.count(),
                usuarios.countByCreadoEnAfter(LocalDateTime.now(reloj).minusDays(7)),
                usuarios.countByEmailVerificadoFalse(),
                usuarios.countByTotpActivoTrue(),
                usuarios.countBySuspendidoTrue(),
                contactos.count());
    }

    @Transactional(readOnly = true)
    public Page<CuentaConTotal> cuentas(String busqueda, int pagina) {
        return usuarios.cuentas(Texto.patronLike(busqueda), PageRequest.of(Math.max(pagina, 0), TAMANO_PAGINA));
    }

    public Usuario suspender(Long adminId, Long usuarioId, boolean suspender) {
        Usuario u = otraCuenta(adminId, usuarioId);
        u.setSuspendido(suspender);
        return u;
    }

    public Usuario eliminar(Long adminId, Long usuarioId) {
        Usuario u = otraCuenta(adminId, usuarioId);
        usuarios.delete(u);
        return u;
    }

    private Usuario otraCuenta(Long adminId, Long usuarioId) {
        if (adminId.equals(usuarioId)) {
            throw new ReglaNegocioException(null, "No puedes hacer esto con tu propia cuenta desde el panel.");
        }
        return usuarios.findById(usuarioId).orElseThrow(() -> new RecursoNoEncontradoException("Cuenta no encontrada"));
    }

    /** Al arrancar, da el rol de administrador a las cuentas de {@code ADMIN_USUARIOS}. */
    @EventListener(ApplicationReadyEvent.class)
    public void asignarAdministradores() {
        List<String> nombres = Arrays.stream(administradores.split(","))
                .map(String::strip)
                .filter(s -> !s.isEmpty())
                .toList();
        if (nombres.isEmpty()) {
            return;
        }
        Rol admin = roles.findByNombre(Rol.ADMIN).orElseThrow();
        for (String username : nombres) {
            usuarios.findByUsername(username).ifPresent(u -> {
                if (!u.esAdmin()) {
                    Set<Rol> nuevos = new HashSet<>(u.getRoles());
                    nuevos.add(admin);
                    u.setRoles(nuevos);
                    LOG.info("Rol de administrador asignado a la cuenta {}", u.getId());
                }
            });
        }
    }
}
