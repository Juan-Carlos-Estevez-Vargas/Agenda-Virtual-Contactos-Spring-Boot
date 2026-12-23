package com.estevez.agenda;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.servicio.Mensajes;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

/** Cerrar las sesiones abiertas de una cuenta. */
class SesionesTest extends PruebaIntegracion {

    private MockHttpSession entrar(Usuario u) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(u.getUsername()).password(CLAVE))
                .andExpect(redirectedUrl("/inicio"))
                .andReturn()
                .getRequest()
                .getSession(false);
    }

    @Test
    void cambiarLaContrasenaCierraLasDemasSesiones() throws Exception {
        Usuario u = nuevoUsuario();
        MockHttpSession computador = entrar(u);
        MockHttpSession celular = entrar(u);
        Usuario otra = nuevoUsuario();
        MockHttpSession deOtra = entrar(otra);

        mvc.perform(get("/perfil").session(computador))
                .andExpect(content().string(Matchers.containsString("2 sesiones abiertas")));

        mvc.perform(post("/perfil/password")
                        .session(computador)
                        .with(csrf())
                        .param("actual", CLAVE)
                        .param("nueva", "nueva-clave-99")
                        .param("confirmar", "nueva-clave-99"))
                .andExpect(redirectedUrl("/perfil"));

        // El celular queda fuera; el computador y la otra cuenta siguen.
        mvc.perform(get("/inicio").session(celular)).andExpect(redirectedUrl("/login?sesionCerrada"));
        mvc.perform(get("/inicio").session(computador)).andExpect(status().isOk());
        mvc.perform(get("/inicio").session(deOtra)).andExpect(status().isOk());
    }

    @Test
    void cerrarSesionEnLosDemasDispositivos() throws Exception {
        Usuario u = nuevoUsuario();
        MockHttpSession aqui = entrar(u);
        MockHttpSession alla = entrar(u);

        mvc.perform(post("/perfil/sesiones/cerrar").session(aqui).with(csrf()))
                .andExpect(redirectedUrl("/perfil"))
                .andExpect(flash().attribute("msgExito", Mensajes.de("aviso.sesionesCerradas", 1)));
        mvc.perform(get("/inicio").session(alla)).andExpect(redirectedUrl("/login?sesionCerrada"));
        mvc.perform(get("/login?sesionCerrada"))
                .andExpect(content().string(Matchers.containsString("Tu sesión se cerró")));

        mvc.perform(post("/perfil/sesiones/cerrar").session(aqui).with(csrf()))
                .andExpect(flash().attribute("msgExito", Mensajes.de("aviso.sinOtrasSesiones")));
    }
}
