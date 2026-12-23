package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Grupo;
import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.Rol;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.CambioPasswordForm;
import com.estevez.agenda.formulario.PerfilForm;
import com.estevez.agenda.formulario.RegistroForm;
import com.estevez.agenda.repositorio.GrupoRepository;
import com.estevez.agenda.repositorio.RolRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registro, perfil, contraseña y borrado de cuenta. */
@Service
@Transactional
public class UsuarioService {

    /** Grupos con los que empieza cada cuenta nueva. */
    static final List<String> GRUPOS_INICIALES = List.of("Familia", "Amigos", "Trabajo", "Estudio");

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final GrupoRepository grupos;
    private final PasswordEncoder passwordEncoder;
    private final VerificacionService verificacion;
    private final String versionTerminos;
    private final Clock reloj;

    public UsuarioService(
            UsuarioRepository usuarios,
            RolRepository roles,
            GrupoRepository grupos,
            PasswordEncoder passwordEncoder,
            VerificacionService verificacion,
            @Value("${app.legal.version-terminos}") String versionTerminos,
            Clock reloj) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.grupos = grupos;
        this.passwordEncoder = passwordEncoder;
        this.verificacion = verificacion;
        this.versionTerminos = versionTerminos;
        this.reloj = reloj;
    }

    /** Crea la cuenta con el rol de usuario y los grupos iniciales. */
    public Usuario registrar(RegistroForm form) {
        String username = form.getUsername().trim();
        String email = Texto.normalizarEmail(form.getEmail());
        if (usuarios.existsByUsernameIgnoreCase(username)) {
            throw new ReglaNegocioException("username", "Ese nombre de usuario ya está en uso.");
        }
        if (usuarios.existsByEmailIgnoreCase(email)) {
            throw new ReglaNegocioException("email", "Ya hay una cuenta con ese correo.");
        }
        Rol rolUsuario = roles.findByNombre(Rol.USUARIO)
                .orElseThrow(() -> new IllegalStateException("Falta el rol " + Rol.USUARIO + " en la base"));

        Usuario usuario = new Usuario();
        usuario.setNombre(form.getNombre().trim());
        usuario.setApellido(form.getApellido().trim());
        usuario.setTelefono(Texto.limpiar(form.getTelefono()));
        usuario.setUsername(username);
        usuario.setEmail(email);
        usuario.setEmailVerificado(!verificacion.activa());
        usuario.setPassword(passwordEncoder.encode(form.getPassword()));
        usuario.setRoles(Set.of(rolUsuario));
        usuario.setTerminosVersion(versionTerminos);
        usuario.setTerminosAceptadosEn(LocalDateTime.now(reloj));
        Usuario guardado = usuarios.save(usuario);

        GRUPOS_INICIALES.forEach(nombre -> grupos.save(new Grupo(guardado, nombre)));
        verificacion.alRegistrar(guardado);
        return guardado;
    }

    @Transactional(readOnly = true)
    public Usuario buscar(Long usuarioId) {
        return usuarios.findById(usuarioId).orElseThrow(() -> new RecursoNoEncontradoException("Cuenta no encontrada"));
    }

    /**
     * Guarda el perfil. Devuelve {@code true} si el correo cambió y quedó
     * pendiente de confirmar (se envió un enlace a la dirección nueva).
     */
    public boolean actualizarPerfil(Long usuarioId, PerfilForm form) {
        Usuario usuario = buscar(usuarioId);
        String email = Texto.normalizarEmail(form.getEmail());
        if (usuarios.existsByEmailIgnoreCaseAndIdNot(email, usuarioId)) {
            throw new ReglaNegocioException("email", "Ya hay una cuenta con ese correo.");
        }
        usuario.setNombre(form.getNombre().trim());
        usuario.setApellido(form.getApellido().trim());
        usuario.setTelefono(Texto.limpiar(form.getTelefono()));
        if (email.equals(usuario.getEmail())) {
            return false;
        }
        if (email.equals(usuario.getEmailPendiente())) {
            return true; // ya está pendiente: no reenvía en cada guardado
        }
        return verificacion.cambiar(usuario, email);
    }

    /** Versión vigente de la política de privacidad y los términos. */
    public String versionTerminos() {
        return versionTerminos;
    }

    /** Guarda que la persona aceptó la versión vigente, y cuándo. */
    public void aceptarTerminos(Long usuarioId) {
        Usuario usuario = buscar(usuarioId);
        usuario.setTerminosVersion(versionTerminos);
        usuario.setTerminosAceptadosEn(LocalDateTime.now(reloj));
    }

    /** Marca el tutorial guiado como visto para no mostrarlo solo otra vez. */
    public void marcarTutorialVisto(Long usuarioId) {
        buscar(usuarioId).setTutorialVisto(true);
    }

    public void cambiarPassword(Long usuarioId, CambioPasswordForm form) {
        Usuario usuario = buscar(usuarioId);
        verificarPassword(usuario, form.getActual(), "actual");
        usuario.setPassword(passwordEncoder.encode(form.getNueva()));
    }

    /** Borra la cuenta y, en cascada, sus contactos y grupos. Pide la contraseña. */
    public void eliminarCuenta(Long usuarioId, String password) {
        Usuario usuario = buscar(usuarioId);
        verificarPassword(usuario, password, "password");
        usuarios.delete(usuario);
    }

    private void verificarPassword(Usuario usuario, String password, String campo) {
        if (password == null || !passwordEncoder.matches(password, usuario.getPassword())) {
            throw new ReglaNegocioException(campo, "La contraseña no es correcta.");
        }
    }
}
