package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.Grupo;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.repositorio.ContactoRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import com.estevez.agenda.servicio.ContactoService;
import com.estevez.agenda.servicio.GrupoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Autorización por dueño (IDOR), CSRF, rutas protegidas y cabeceras. Cada
 * prueba intenta tocar datos de otra persona y espera un 404.
 */
class SeguridadTest extends PruebaIntegracion {

    @Autowired
    ContactoService contactoService;

    @Autowired
    GrupoService grupoService;

    @Autowired
    ContactoRepository contactoRepository;

    @Autowired
    UsuarioRepository usuarioRepository;

    Usuario ana;
    Usuario beto;
    Contacto contactoDeAna;
    Grupo grupoDeAna;

    @BeforeEach
    void preparar() {
        ana = nuevoUsuario();
        beto = nuevoUsuario();
        grupoDeAna = grupoService.listar(ana.getId()).getFirst();
        ContactoForm form = new ContactoForm();
        form.setNombre("Carla Privada");
        form.setTelefono("3001234567");
        form.setGrupoId(grupoDeAna.getId());
        contactoDeAna = contactoService.crear(ana.getId(), form);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/login", "/registro", "/acerca", "/privacidad", "/terminos", "/robots.txt"})
    void paginasPublicasSinSesion(String ruta) throws Exception {
        mvc.perform(get(ruta)).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/inicio", "/contactos", "/grupos", "/perfil", "/contactos/exportar.csv"})
    void paginasPrivadasPidenSesion(String ruta) throws Exception {
        mvc.perform(get(ruta)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void otroUsuarioNoVeNiEditaNiBorraElContacto() throws Exception {
        String url = "/contactos/" + contactoDeAna.getId();
        mvc.perform(get(url).with(como(beto))).andExpect(status().isNotFound());
        mvc.perform(get(url + "/editar").with(como(beto))).andExpect(status().isNotFound());
        mvc.perform(post(url).with(como(beto)).with(csrf()).param("nombre", "Hackeado"))
                .andExpect(status().isNotFound());
        mvc.perform(post(url + "/favorito").with(como(beto)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post(url + "/eliminar").with(como(beto)).with(csrf())).andExpect(status().isNotFound());

        Contacto intacto = contactoRepository.findById(contactoDeAna.getId()).orElseThrow();
        assertThat(intacto.getNombre()).isEqualTo("Carla Privada");
        assertThat(intacto.isFavorito()).isFalse();
    }

    @Test
    void laDuenaSiPuedeVerElContacto() throws Exception {
        mvc.perform(get("/contactos/" + contactoDeAna.getId()).with(como(ana))).andExpect(status().isOk());
    }

    @Test
    void otroUsuarioNoUsaNiTocaGruposAjenos() throws Exception {
        String grupo = grupoDeAna.getId().toString();
        mvc.perform(get("/contactos").param("grupo", grupo).with(como(beto))).andExpect(status().isNotFound());
        mvc.perform(post("/contactos")
                        .with(como(beto))
                        .with(csrf())
                        .param("nombre", "Nuevo")
                        .param("grupoId", grupo))
                .andExpect(status().isNotFound());
        mvc.perform(post("/grupos/" + grupo).with(como(beto)).with(csrf()).param("nombre", "Robado"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/grupos/" + grupo + "/eliminar").with(como(beto)).with(csrf()))
                .andExpect(status().isNotFound());
        assertThat(grupoService.buscar(ana.getId(), grupoDeAna.getId()).getNombre())
                .isEqualTo(grupoDeAna.getNombre());
    }

    @Test
    void elListadoSoloMuestraContactosPropios() throws Exception {
        String html = mvc.perform(get("/contactos").with(como(beto)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(html).doesNotContain("Carla Privada");

        String exportado = mvc.perform(get("/contactos/exportar.csv").with(como(beto)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(exportado).doesNotContain("Carla Privada");
    }

    @Test
    void sinTokenCsrfSeRechaza() throws Exception {
        mvc.perform(post("/contactos/" + contactoDeAna.getId() + "/eliminar").with(como(ana)))
                .andExpect(status().isForbidden());
        assertThat(contactoRepository.existsById(contactoDeAna.getId())).isTrue();
    }

    @Test
    void elPerfilNoMuestraElHashDeLaContrasena() throws Exception {
        String html = mvc.perform(get("/perfil").with(como(ana)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String hash = usuarioRepository.findById(ana.getId()).orElseThrow().getPassword();
        assertThat(html).doesNotContain(hash).doesNotContain("{bcrypt}");
    }

    @Test
    void borrarLaCuentaPideLaContrasena() throws Exception {
        mvc.perform(post("/perfil/eliminar").with(como(ana)).with(csrf()).param("password", "equivocada"))
                .andExpect(redirectedUrl("/perfil"));
        assertThat(usuarioRepository.existsById(ana.getId())).isTrue();

        mvc.perform(post("/perfil/eliminar").with(como(ana)).with(csrf()).param("password", CLAVE))
                .andExpect(redirectedUrl("/login?cuentaEliminada"));
        assertThat(usuarioRepository.existsById(ana.getId())).isFalse();
        assertThat(contactoRepository.existsById(contactoDeAna.getId())).isFalse();
    }

    @Test
    void cabecerasDeSeguridad() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(header().string(
                                "Content-Security-Policy", org.hamcrest.Matchers.containsString("script-src 'self'")))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().exists("Permissions-Policy"));
    }

    @Test
    void elLogoutEsPorPost() throws Exception {
        mvc.perform(post("/logout").with(como(ana)).with(csrf())).andExpect(redirectedUrl("/login?salida"));
    }
}
