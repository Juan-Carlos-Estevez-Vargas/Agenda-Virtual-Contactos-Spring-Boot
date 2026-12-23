package com.estevez.agenda;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.RegistroForm;
import com.estevez.agenda.repositorio.UsuarioRepository;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.UsuarioService;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Base de las pruebas de integración: app completa con H2 en memoria. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class PruebaIntegracion {

    private static final AtomicInteger SECUENCIA = new AtomicInteger();

    public static final String CLAVE = "clave-segura-1";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected UsuarioService usuarioService;

    @Autowired
    protected UsuarioRepository usuarioRepository;

    /** Registra un usuario nuevo con nombre único y el correo ya confirmado. */
    protected Usuario nuevoUsuario() {
        Usuario u = nuevoUsuarioSinVerificar();
        if (!u.isEmailVerificado()) {
            u.setEmailVerificado(true);
            u = usuarioRepository.save(u);
        }
        return u;
    }

    /** Registra un usuario nuevo tal como queda al registrarse (con correo configurado, sin verificar). */
    protected Usuario nuevoUsuarioSinVerificar() {
        int n = SECUENCIA.incrementAndGet();
        RegistroForm form = new RegistroForm();
        form.setNombre("Persona");
        form.setApellido("Prueba" + n);
        form.setUsername("persona" + n);
        form.setEmail("persona" + n + "@ejemplo.com");
        form.setPassword(CLAVE);
        form.setConfirmarPassword(CLAVE);
        form.setAceptaTerminos(true);
        return usuarioService.registrar(form);
    }

    /** Sesión iniciada como ese usuario. */
    protected static RequestPostProcessor como(Usuario usuario) {
        return SecurityMockMvcRequestPostProcessors.user(new UsuarioAutenticado(usuario));
    }
}
