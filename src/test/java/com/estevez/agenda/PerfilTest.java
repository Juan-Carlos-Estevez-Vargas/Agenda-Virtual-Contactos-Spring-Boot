package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

class PerfilTest extends PruebaIntegracion {

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    PasswordEncoder encoder;

    @Test
    void actualizarPerfilSinTocarUsuarioNiRol() throws Exception {
        Usuario yo = nuevoUsuario();
        mvc.perform(post("/perfil")
                        .with(como(yo))
                        .with(csrf())
                        .param("nombre", "Nuevo")
                        .param("apellido", "Apellido")
                        .param("email", "NUEVO@ejemplo.com")
                        .param("telefono", "")
                        .param("username", "otro")
                        .param("roles", "ROLE_ADMIN"))
                .andExpect(redirectedUrl("/perfil"));
        Usuario guardado = usuarios.findById(yo.getId()).orElseThrow();
        assertThat(guardado.getNombre()).isEqualTo("Nuevo");
        assertThat(guardado.getEmail()).isEqualTo("nuevo@ejemplo.com");
        assertThat(guardado.getTelefono()).isNull();
        assertThat(guardado.getUsername()).isEqualTo(yo.getUsername());
        assertThat(guardado.getRoles()).extracting("nombre").containsExactly("ROLE_USER");
    }

    @Test
    void noPermiteCorreoDeOtraCuenta() throws Exception {
        Usuario yo = nuevoUsuario();
        Usuario otro = nuevoUsuario();
        mvc.perform(post("/perfil")
                        .with(como(yo))
                        .with(csrf())
                        .param("nombre", "Yo")
                        .param("apellido", "Mismo")
                        .param("email", otro.getEmail()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("perfil", "email"));
    }

    @Test
    void cambiarContrasena() throws Exception {
        Usuario yo = nuevoUsuario();
        mvc.perform(post("/perfil/password")
                        .with(como(yo))
                        .with(csrf())
                        .param("actual", "incorrecta")
                        .param("nueva", "otra-clave-larga")
                        .param("confirmar", "otra-clave-larga"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cambio", "actual"));
        mvc.perform(post("/perfil/password")
                        .with(como(yo))
                        .with(csrf())
                        .param("actual", CLAVE)
                        .param("nueva", "otra-clave-larga")
                        .param("confirmar", "otra-clave-larga"))
                .andExpect(redirectedUrl("/perfil"));
        assertThat(encoder.matches(
                        "otra-clave-larga",
                        usuarios.findById(yo.getId()).orElseThrow().getPassword()))
                .isTrue();
        mvc.perform(get("/perfil").with(como(yo))).andExpect(status().isOk());
    }
}
