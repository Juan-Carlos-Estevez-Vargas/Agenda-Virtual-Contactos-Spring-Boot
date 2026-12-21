package com.estevez.agenda.seguridad;

import com.estevez.agenda.dominio.Usuario;
import java.io.Serial;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Usuario en la sesión. Guarda el id para que cada consulta filtre por el
 * dueño sin volver a buscarlo por nombre.
 */
public final class UsuarioAutenticado implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    private final String nombre;
    private String password;
    private final List<GrantedAuthority> roles;
    private final boolean dosPasos;
    private final boolean suspendido;

    public UsuarioAutenticado(Usuario usuario) {
        this.id = usuario.getId();
        this.username = usuario.getUsername();
        this.nombre = usuario.getNombre();
        this.password = usuario.getPassword();
        this.roles = usuario.getRoles().stream()
                .map(r -> (GrantedAuthority) new SimpleGrantedAuthority(r.getNombre()))
                .toList();
        this.dosPasos = usuario.isTotpActivo();
        this.suspendido = usuario.isSuspendido();
    }

    /** Si al iniciar sesión debe pedir el código de la app. */
    public boolean isDosPasos() {
        return dosPasos;
    }

    /** Una cuenta suspendida no puede iniciar sesión (Spring lo revisa aquí). */
    @Override
    public boolean isEnabled() {
        return !suspendido;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles;
    }

    /** Dos sesiones son de la misma persona si el id coincide (lo usa el registro de sesiones). */
    @Override
    public boolean equals(Object otro) {
        return otro instanceof UsuarioAutenticado u && id != null && id.equals(u.id);
    }

    @Override
    public int hashCode() {
        return id == null ? 0 : id.hashCode();
    }

    /** Spring la llama después del login: el hash no se queda en la sesión. */
    @Override
    public void eraseCredentials() {
        password = null;
    }
}
