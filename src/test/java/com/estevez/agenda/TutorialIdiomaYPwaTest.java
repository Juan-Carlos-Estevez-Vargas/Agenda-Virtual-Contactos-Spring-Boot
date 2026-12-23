package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Usuario;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Tutorial guiado, cambio de idioma y archivos de la app instalable (PWA). */
class TutorialIdiomaYPwaTest extends PruebaIntegracion {

    @Test
    void elTutorialSeMuestraSoloHastaQueSeMarcaComoVisto() throws Exception {
        Usuario u = nuevoUsuario();
        mvc.perform(get("/inicio").with(como(u))).andExpect(model().attribute("mostrarTutorial", true));

        mvc.perform(post("/tutorial/visto").with(como(u))).andExpect(status().isForbidden());
        mvc.perform(post("/tutorial/visto").with(como(u)).with(csrf())).andExpect(status().isNoContent());

        assertThat(usuarioRepository.findById(u.getId()).orElseThrow().isTutorialVisto())
                .isTrue();
        mvc.perform(get("/inicio").with(como(u))).andExpect(model().attribute("mostrarTutorial", false));
        mvc.perform(get("/inicio").param("tutorial", "1").with(como(u)))
                .andExpect(model().attribute("mostrarTutorial", true));
    }

    @Test
    void marcarElTutorialPideSesion() throws Exception {
        mvc.perform(post("/tutorial/visto").with(csrf())).andExpect(status().is3xxRedirection());
    }

    @Test
    void elIdiomaCambiaConElParametroYQuedaEnUnaCookie() throws Exception {
        String ingles = mvc.perform(get("/login").param("idioma", "en"))
                .andExpect(status().isOk())
                .andExpect(cookie().value("AGENDA_IDIOMA", "en"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(ingles).contains("lang=\"en\"").contains("Sign in");

        String conCookie = mvc.perform(get("/login").cookie(new Cookie("AGENDA_IDIOMA", "en")))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(conCookie).contains("lang=\"en\"");

        String espanol =
                mvc.perform(get("/login")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(espanol).contains("lang=\"es\"");
    }

    @Test
    void unIdiomaNoSoportadoSeIgnora() throws Exception {
        mvc.perform(get("/login").param("idioma", "xx"))
                .andExpect(status().isOk())
                .andExpect(cookie().doesNotExist("AGENDA_IDIOMA"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("lang=\"es\"")));
    }

    @Test
    void losArchivosDeLaAppInstalableSonPublicos() throws Exception {
        mvc.perform(get("/manifest.webmanifest"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("\"start_url\"")));
        mvc.perform(get("/sw.js")).andExpect(status().isOk());
        mvc.perform(get("/offline.html")).andExpect(status().isOk());
        mvc.perform(get("/images/icono-192.png")).andExpect(status().isOk());
    }
}
