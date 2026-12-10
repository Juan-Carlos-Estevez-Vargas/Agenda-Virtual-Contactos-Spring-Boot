package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.UsuarioRepository;
import com.estevez.agenda.seguridad.LimitadorSolicitudes;
import com.estevez.agenda.seguridad.LimitadorSolicitudes.Accion;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

/** Aceptar de nuevo los términos, límite de registros y recuperación apagada. */
class TerminosYLimitesTest extends PruebaIntegracion {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    LimitadorSolicitudes limitador;

    private Usuario conTerminosViejos() {
        Usuario u = nuevoUsuario();
        Usuario guardado = usuarios.findById(u.getId()).orElseThrow();
        guardado.setTerminosVersion("2020-01-01");
        return usuarios.save(guardado);
    }

    @Test
    void conTerminosViejosPideAceptarAntesDeSeguir() throws Exception {
        Usuario u = conTerminosViejos();
        MockHttpSession sesion = new MockHttpSession();

        mvc.perform(get("/inicio").with(como(u)).session(sesion)).andExpect(redirectedUrl("/terminos/aceptar"));
        mvc.perform(get("/contactos").with(como(u)).session(sesion)).andExpect(redirectedUrl("/terminos/aceptar"));
        // Las páginas legales y la exportación siguen abiertas.
        mvc.perform(get("/privacidad").with(como(u)).session(sesion)).andExpect(status().isOk());
        mvc.perform(get("/contactos/exportar.csv").with(como(u)).session(sesion))
                .andExpect(status().isOk());
        mvc.perform(get("/terminos/aceptar").with(como(u)).session(sesion)).andExpect(view().name("terminos-aceptar"));

        mvc.perform(post("/terminos/aceptar").with(como(u)).with(csrf()).session(sesion))
                .andExpect(content().string(Matchers.containsString("Marca la casilla")));
        mvc.perform(post("/terminos/aceptar")
                        .with(como(u))
                        .with(csrf())
                        .session(sesion)
                        .param("acepta", "true"))
                .andExpect(redirectedUrl("/inicio"));

        Usuario despues = usuarios.findById(u.getId()).orElseThrow();
        assertThat(despues.getTerminosVersion()).isEqualTo(usuarioService.versionTerminos());
        mvc.perform(get("/inicio").with(como(u)).session(sesion)).andExpect(status().isOk());
        // En una sesión nueva también pasa, porque quedó guardado en la base.
        mvc.perform(get("/inicio").with(como(u))).andExpect(status().isOk());
        mvc.perform(get("/terminos/aceptar").with(como(u))).andExpect(redirectedUrl("/inicio"));
    }

    @Test
    void conTerminosViejosPuedeBorrarSuCuenta() throws Exception {
        Usuario u = conTerminosViejos();
        mvc.perform(post("/perfil/eliminar")
                        .with(como(u))
                        .with(csrf())
                        .param("password", "mala")
                        .param("volver", "terminos"))
                .andExpect(redirectedUrl("/terminos/aceptar"));
        mvc.perform(post("/perfil/eliminar")
                        .with(como(u))
                        .with(csrf())
                        .param("password", CLAVE)
                        .param("volver", "terminos"))
                .andExpect(redirectedUrl("/login?cuentaEliminada"));
        assertThat(usuarios.findById(u.getId())).isEmpty();
    }

    @Test
    void registroConLimitePorIp() throws Exception {
        String ip = "203.0.113.7";
        while (limitador.permitir(Accion.REGISTRO, ip)) {
            // Agota el cupo de esa IP.
        }
        mvc.perform(post("/registro")
                        .with(csrf())
                        .with(r -> {
                            r.setRemoteAddr(ip);
                            return r;
                        })
                        .param("nombre", "Muchos")
                        .param("apellido", "Registros")
                        .param("username", "limite-ip")
                        .param("email", "limite-ip@ejemplo.com")
                        .param("password", CLAVE)
                        .param("confirmarPassword", CLAVE)
                        .param("aceptaTerminos", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("demasiadas solicitudes")));
        assertThat(usuarios.findByUsername("limite-ip")).isEmpty();
    }

    @Test
    void sinCorreoConfiguradoNoHayRecuperacion() throws Exception {
        mvc.perform(get("/recuperar")).andExpect(status().isNotFound());
        mvc.perform(get("/recuperar/" + "A".repeat(43))).andExpect(status().isNotFound());
        mvc.perform(get("/login"))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Olvidaste"))))
                .andExpect(content().string(Matchers.not(Matchers.containsString("challenges.cloudflare.com"))));
    }
}
