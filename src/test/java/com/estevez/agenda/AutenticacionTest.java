package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.GrupoRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Registro, inicio de sesión y bloqueo por intentos fallidos. */
class AutenticacionTest extends PruebaIntegracion {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    GrupoRepository grupos;

    private static MockHttpServletRequestBuilder registro(String username) {
        return registro(username, CLAVE, "true");
    }

    private static MockHttpServletRequestBuilder registro(String username, String password, String acepta) {
        return post("/registro")
                .with(csrf())
                .param("nombre", "Laura")
                .param("apellido", "Gómez")
                .param("username", username)
                .param("email", username + "@ejemplo.com")
                .param("password", password)
                .param("confirmarPassword", password)
                .param("aceptaTerminos", acepta);
    }

    @Test
    void registroCreaCuentaConRolGruposYConsentimiento() throws Exception {
        mvc.perform(registro("laura")).andExpect(redirectedUrl("/login"));

        Usuario laura = usuarios.findByUsername("laura").orElseThrow();
        assertThat(laura.getPassword()).startsWith("{bcrypt}");
        assertThat(laura.getRoles()).extracting("nombre").containsExactly("ROLE_USER");
        assertThat(laura.getTerminosVersion()).isNotBlank();
        assertThat(laura.getTerminosAceptadosEn()).isNotNull();
        assertThat(grupos.findByUsuarioIdOrderByNombreAsc(laura.getId())).hasSize(4);
    }

    @Test
    void elSegundoRegistroTambienFunciona() throws Exception {
        // Antes la condición del rol estaba al revés y el segundo registro fallaba.
        mvc.perform(registro("primero")).andExpect(redirectedUrl("/login"));
        mvc.perform(registro("segundo")).andExpect(redirectedUrl("/login"));
        assertThat(usuarios.findByUsername("segundo")).isPresent();
    }

    @Test
    void registroRechazaUsuarioRepetidoYSinConsentimiento() throws Exception {
        mvc.perform(registro("repetido")).andExpect(redirectedUrl("/login"));
        mvc.perform(registro("repetido"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("registro", "username"));
        mvc.perform(registro("sinconsentimiento", CLAVE, "false"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("registro", "aceptaTerminos"));
        mvc.perform(registro("corta", "123", "true"))
                .andExpect(model().attributeHasFieldErrors("registro", "password"));
    }

    @Test
    void registroNoPermiteElegirRol() throws Exception {
        mvc.perform(registro("intruso").param("roles", "ROLE_ADMIN").param("roles[0].nombre", "ROLE_ADMIN"))
                .andExpect(redirectedUrl("/login"));
        assertThat(usuarios.findByUsername("intruso").orElseThrow().getRoles())
                .extracting("nombre")
                .containsExactly("ROLE_USER");
    }

    @Test
    void loginCorrectoEIncorrecto() throws Exception {
        Usuario u = nuevoUsuario();
        mvc.perform(post("/login")
                        .with(csrf())
                        .param("username", u.getUsername())
                        .param("password", CLAVE))
                .andExpect(redirectedUrl("/inicio"))
                .andExpect(authenticated());
        mvc.perform(post("/login")
                        .with(csrf())
                        .param("username", u.getUsername())
                        .param("password", "mala"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    @Test
    void bloqueaTrasCincoIntentosFallidos() throws Exception {
        Usuario u = nuevoUsuario();
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/login")
                            .with(csrf())
                            .with(r -> {
                                r.setRemoteAddr("10.9.9.9");
                                return r;
                            })
                            .param("username", u.getUsername())
                            .param("password", "mala"))
                    .andExpect(redirectedUrl("/login?error"));
        }
        // Aun con la contraseña correcta, queda bloqueado un rato.
        mvc.perform(post("/login")
                        .with(csrf())
                        .with(r -> {
                            r.setRemoteAddr("10.9.9.9");
                            return r;
                        })
                        .param("username", u.getUsername())
                        .param("password", CLAVE))
                .andExpect(redirectedUrl("/login?bloqueado"))
                .andExpect(unauthenticated());
    }
}
