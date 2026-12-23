package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.repositorio.ContactoRepository;
import com.estevez.agenda.repositorio.FotoContactoRepository;
import com.estevez.agenda.servicio.ContactoService;
import com.estevez.agenda.servicio.FotoServiceTest;
import com.estevez.agenda.servicio.Mensajes;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

/** Fotos de contactos: subir, ver, quitar y permisos. */
class FotosTest extends PruebaIntegracion {

    @Autowired
    ContactoService contactos;

    @Autowired
    ContactoRepository contactoRepository;

    @Autowired
    FotoContactoRepository fotos;

    Usuario duena;
    Usuario otra;
    Contacto contacto;

    @BeforeEach
    void preparar() {
        duena = nuevoUsuario();
        otra = nuevoUsuario();
        ContactoForm f = new ContactoForm();
        f.setNombre("Con Foto");
        contacto = contactos.crear(duena.getId(), f);
    }

    private MockMultipartFile foto(byte[] bytes) {
        return new MockMultipartFile("foto", "foto.png", "image/png", bytes);
    }

    @Test
    void subirVerYQuitarLaFoto() throws Exception {
        String ruta = "/contactos/" + contacto.getId() + "/foto";
        mvc.perform(multipart(ruta)
                        .file(foto(FotoServiceTest.imagen("png", 640, 480)))
                        .with(como(duena))
                        .with(csrf()))
                .andExpect(redirectedUrl("/contactos/" + contacto.getId()))
                .andExpect(flash().attribute("msgExito", Mensajes.de("aviso.fotoGuardada")));
        assertThat(contactoRepository.findById(contacto.getId()).orElseThrow().isConFoto())
                .isTrue();

        String etag = mvc.perform(get(ruta).with(como(duena)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", Matchers.containsString("private")))
                .andReturn()
                .getResponse()
                .getHeader("ETag");
        mvc.perform(get(ruta).with(como(duena)).header("If-None-Match", etag)).andExpect(status().isNotModified());

        mvc.perform(get("/contactos/" + contacto.getId()).with(como(duena)))
                .andExpect(content().string(Matchers.containsString("alt=\"Foto de Con Foto\"")));
        mvc.perform(get("/contactos").with(como(duena))).andExpect(content().string(Matchers.containsString(ruta)));

        mvc.perform(post(ruta + "/eliminar").with(como(duena)).with(csrf()))
                .andExpect(flash().attribute("msgExito", Mensajes.de("aviso.fotoQuitada")));
        mvc.perform(get(ruta).with(como(duena))).andExpect(status().isNotFound());
        assertThat(fotos.findById(contacto.getId())).isEmpty();
    }

    @Test
    void otraCuentaNoVeNiCambiaLaFoto() throws Exception {
        String ruta = "/contactos/" + contacto.getId() + "/foto";
        mvc.perform(multipart(ruta)
                        .file(foto(FotoServiceTest.imagen("png", 100, 100)))
                        .with(como(duena))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get(ruta).with(como(otra))).andExpect(status().isNotFound());
        mvc.perform(multipart(ruta)
                        .file(foto(FotoServiceTest.imagen("png", 100, 100)))
                        .with(como(otra))
                        .with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post(ruta + "/eliminar").with(como(otra)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get(ruta)).andExpect(status().is3xxRedirection());
        assertThat(fotos.findById(contacto.getId())).isPresent();
    }

    @Test
    void archivoQueNoEsImagenMuestraError() throws Exception {
        mvc.perform(multipart("/contactos/" + contacto.getId() + "/foto")
                        .file(new MockMultipartFile("foto", "foto.png", "image/png", "<script>".getBytes()))
                        .with(como(duena))
                        .with(csrf()))
                .andExpect(flash().attribute("msgError", Mensajes.de("regla.fotoFormato")));
        assertThat(fotos.findById(contacto.getId())).isEmpty();
    }

    @Test
    void borrarElContactoParaSiempreBorraSuFoto() throws Exception {
        mvc.perform(multipart("/contactos/" + contacto.getId() + "/foto")
                .file(foto(FotoServiceTest.imagen("jpeg", 300, 300)))
                .with(como(duena))
                .with(csrf()));
        assertThat(fotos.findById(contacto.getId())).isPresent();
        mvc.perform(post("/contactos/" + contacto.getId() + "/eliminar")
                        .with(como(duena))
                        .with(csrf()))
                .andExpect(redirectedUrl("/contactos"));
        // En la papelera la foto se conserva (por si se recupera)...
        assertThat(fotos.findById(contacto.getId())).isPresent();
        // ...y se borra al borrar el contacto para siempre.
        mvc.perform(post("/contactos/papelera/" + contacto.getId() + "/eliminar")
                        .with(como(duena))
                        .with(csrf()))
                .andExpect(redirectedUrl("/contactos/papelera"));
        assertThat(fotos.findById(contacto.getId())).isEmpty();
    }
}
