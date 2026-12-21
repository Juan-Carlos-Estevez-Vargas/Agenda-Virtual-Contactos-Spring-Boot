package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.repositorio.ContactoRepository;
import com.estevez.agenda.servicio.ContactoService;
import com.estevez.agenda.servicio.ContactoService.Filtro;
import com.estevez.agenda.servicio.ContactoService.Orden;
import com.estevez.agenda.servicio.GrupoService;
import com.estevez.agenda.servicio.ImportacionService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.mock.web.MockMultipartFile;

/** Flujos de contactos: crear, buscar, favoritos, grupos, exportar e importar. */
class ContactosTest extends PruebaIntegracion {

    @Autowired
    ContactoService contactos;

    @Autowired
    GrupoService grupos;

    @Autowired
    ContactoRepository repo;

    @Autowired
    ImportacionService importacion;

    Usuario yo;

    @BeforeEach
    void preparar() {
        yo = nuevoUsuario();
    }

    private Contacto crear(String nombre, String telefono, String email) {
        ContactoForm f = new ContactoForm();
        f.setNombre(nombre);
        f.setTelefono(telefono);
        f.setEmail(email);
        return contactos.crear(yo.getId(), f);
    }

    @Test
    void crearDesdeElFormularioYVerDetalle() throws Exception {
        mvc.perform(post("/contactos")
                        .with(como(yo))
                        .with(csrf())
                        .param("nombre", "  María José  ")
                        .param("telefono", "+57 300 111 2233")
                        .param("email", "MJ@Correo.com")
                        .param("fechaNacimiento", "1990-05-10")
                        .param("notas", "<script>alert(1)</script>"))
                .andExpect(redirectedUrlPattern("/contactos/*"));

        Contacto c = contactos.todos(yo.getId()).getFirst();
        assertThat(c.getNombre()).isEqualTo("María José");
        assertThat(c.getEmail()).isEqualTo("mj@correo.com");
        assertThat(c.getUsuario().getId()).isEqualTo(yo.getId());

        String html = mvc.perform(get("/contactos/" + c.getId()).with(como(yo)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        // Thymeleaf escapa el texto: no hay HTML crudo del usuario.
        assertThat(html).contains("&lt;script&gt;").doesNotContain("<script>alert(1)</script>");
    }

    @Test
    void validaElFormulario() throws Exception {
        mvc.perform(post("/contactos")
                        .with(como(yo))
                        .with(csrf())
                        .param("nombre", "")
                        .param("telefono", "abc")
                        .param("email", "no-es-correo")
                        .param("fechaNacimiento", LocalDate.now().plusDays(3).toString()))
                .andExpect(status().isOk())
                .andExpect(
                        model().attributeHasFieldErrors("contacto", "nombre", "telefono", "email", "fechaNacimiento"));
        assertThat(repo.countByUsuarioId(yo.getId())).isZero();
    }

    @Test
    void editarYEliminar() throws Exception {
        Contacto c = crear("Pedro", "3001112233", null);
        mvc.perform(get("/contactos/" + c.getId() + "/editar").with(como(yo))).andExpect(status().isOk());
        mvc.perform(post("/contactos/" + c.getId())
                        .with(como(yo))
                        .with(csrf())
                        .param("nombre", "Pedro Pérez")
                        .param("telefono", "3001112233"))
                .andExpect(redirectedUrl("/contactos/" + c.getId()));
        assertThat(contactos.buscar(yo.getId(), c.getId()).getNombre()).isEqualTo("Pedro Pérez");

        mvc.perform(post("/contactos/" + c.getId() + "/eliminar").with(como(yo)).with(csrf()))
                .andExpect(redirectedUrl("/contactos"));
        assertThat(repo.existsById(c.getId())).isFalse();
    }

    @Test
    void buscarFiltrarYOrdenar() throws Exception {
        crear("Andrea Ruiz", "3000000001", "andrea@ejemplo.com");
        Contacto bruno = crear("Bruno Díaz", "3105550000", "bruno@ejemplo.com");
        crear("Camila 100%_real", "3200000003", null);
        contactos.alternarFavorito(yo.getId(), bruno.getId());

        assertThat(nombres(new Filtro("bruno", null, false, Orden.NOMBRE))).containsExactly("Bruno Díaz");
        assertThat(nombres(new Filtro("555", null, false, Orden.NOMBRE))).containsExactly("Bruno Díaz");
        assertThat(nombres(new Filtro("ANDREA@", null, false, Orden.NOMBRE))).containsExactly("Andrea Ruiz");
        // % y _ se buscan como texto, no como comodines.
        assertThat(nombres(new Filtro("100%_", null, false, Orden.NOMBRE))).containsExactly("Camila 100%_real");
        assertThat(nombres(new Filtro("%", null, false, Orden.NOMBRE))).containsExactly("Camila 100%_real");
        assertThat(nombres(new Filtro(null, null, true, Orden.NOMBRE))).containsExactly("Bruno Díaz");
        // Favoritos primero y luego por nombre.
        assertThat(nombres(new Filtro(null, null, false, Orden.NOMBRE)))
                .containsExactly("Bruno Díaz", "Andrea Ruiz", "Camila 100%_real");
        assertThat(nombres(new Filtro(null, null, false, Orden.RECIENTES)).getFirst())
                .isEqualTo("Camila 100%_real");

        mvc.perform(get("/contactos")
                        .with(como(yo))
                        .param("q", "bruno")
                        .param("orden", "recientes")
                        .param("favoritos", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Bruno Díaz")));
    }

    @Test
    void favoritoDesdeElListadoVuelveAlListado() throws Exception {
        Contacto c = crear("Fabio", null, null);
        mvc.perform(post("/contactos/" + c.getId() + "/favorito")
                        .with(como(yo))
                        .with(csrf())
                        .param("volver", "/contactos?orden=nombre&page=0"))
                .andExpect(redirectedUrl("/contactos?orden=nombre&page=0"));
        assertThat(contactos.buscar(yo.getId(), c.getId()).isFavorito()).isTrue();

        // Una URL externa no se sigue (redirección abierta).
        mvc.perform(post("/contactos/" + c.getId() + "/favorito")
                        .with(como(yo))
                        .with(csrf())
                        .param("volver", "//malo.com"))
                .andExpect(redirectedUrl("/contactos/" + c.getId()));
    }

    @Test
    void gruposPropios() throws Exception {
        mvc.perform(post("/grupos").with(como(yo)).with(csrf()).param("nombre", "Vecinos"))
                .andExpect(redirectedUrl("/grupos"));
        mvc.perform(post("/grupos").with(como(yo)).with(csrf()).param("nombre", "vecinos"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("grupo", "nombre"));

        var vecinos = grupos.listar(yo.getId()).stream()
                .filter(g -> g.getNombre().equals("Vecinos"))
                .findFirst()
                .orElseThrow();
        ContactoForm f = new ContactoForm();
        f.setNombre("Doña Rosa");
        f.setGrupoId(vecinos.getId());
        Contacto rosa = contactos.crear(yo.getId(), f);

        mvc.perform(post("/grupos/" + vecinos.getId())
                        .with(como(yo))
                        .with(csrf())
                        .param("nombre", "Barrio"))
                .andExpect(redirectedUrl("/grupos"));
        assertThat(grupos.buscar(yo.getId(), vecinos.getId()).getNombre()).isEqualTo("Barrio");

        mvc.perform(get("/grupos").with(como(yo))).andExpect(status().isOk());
        mvc.perform(get("/contactos").param("grupo", vecinos.getId().toString()).with(como(yo)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Doña Rosa")));

        mvc.perform(post("/grupos/" + vecinos.getId() + "/eliminar")
                        .with(como(yo))
                        .with(csrf()))
                .andExpect(redirectedUrl("/grupos"));
        // El contacto se conserva, sin el grupo.
        assertThat(contactos.buscar(yo.getId(), rosa.getId()).getGrupos()).isEmpty();
    }

    @Test
    void inicioMuestraResumenYCumpleanos() throws Exception {
        ContactoForm f = new ContactoForm();
        f.setNombre("Cumpleañera");
        f.setFechaNacimiento(LocalDate.now().minusYears(30));
        contactos.crear(yo.getId(), f);
        mvc.perform(get("/inicio").with(como(yo)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Cumpleañera")));
    }

    @Test
    void exportarCsvYVcard() throws Exception {
        crear("Zoe, la de \"arriba\"", "+57 300 0000000", "zoe@ejemplo.com");
        crear("=HIPERVINCULO(\"x\")", null, null);

        String csv = mvc.perform(get("/contactos/exportar.csv").with(como(yo)))
                .andExpect(status().isOk())
                .andExpect(
                        header().string("Content-Disposition", org.hamcrest.Matchers.containsString("contactos.csv")))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("\"Zoe, la de \"\"arriba\"\"\"").contains("+57 300 0000000");
        assertThat(csv).contains("\"'=HIPERVINCULO(\"\"x\"\")\"");

        String vcf = mvc.perform(get("/contactos/exportar.vcf").with(como(yo)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(vcf)
                .contains("BEGIN:VCARD")
                .contains("FN:Zoe\\, la de \"arriba\"")
                .contains("EMAIL;TYPE=INTERNET:zoe@ejemplo.com");
    }

    @Test
    void importarCsvConFilasBuenasYMalas() throws Exception {
        String csv = """
                nombre,telefono,email,fecha_nacimiento,grupo,favorito
                Lucía,3001234567,lucia@ejemplo.com,1995-02-28,Amigos,si
                ,3000000000,,,,
                Mateo,abc,,,,
                Sara,,sara@ejemplo.com,2099-01-01,,
                Tomás,,,fecha-mala,Club de lectura,no
                Valeria,,,,club de LECTURA,
                """;
        String html = mvc.perform(multipart("/contactos/importar")
                        .file(new MockMultipartFile(
                                "archivo", "contactos.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)))
                        .with(como(yo))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(html)
                .contains("Línea 3")
                .contains("Línea 4")
                .contains("Línea 5")
                .contains("Línea 6");

        assertThat(contactos.todos(yo.getId()))
                .extracting(Contacto::getNombre)
                .containsExactlyInAnyOrder("Lucía", "Valeria");
        Contacto lucia = contactos.todos(yo.getId()).stream()
                .filter(c -> c.getNombre().equals("Lucía"))
                .findFirst()
                .orElseThrow();
        assertThat(lucia.isFavorito()).isTrue();
        assertThat(lucia.getGrupos()).extracting("nombre").containsExactly("Amigos");
        assertThat(grupos.listar(yo.getId())).extracting("nombre").contains("club de LECTURA");
    }

    @Test
    void importarExportadoEsIdempotenteEnContenido() {
        crear("Ida", "3001112222", "ida@ejemplo.com");
        Usuario otro = nuevoUsuario();
        String exportado = new com.estevez.agenda.servicio.ExportacionService(contactos).csv(yo.getId());
        var resultado = importacion.importar(otro.getId(), exportado);
        assertThat(resultado.importados()).isEqualTo(1);
        assertThat(contactos.todos(otro.getId()).getFirst().getEmail()).isEqualTo("ida@ejemplo.com");
    }

    @Test
    void importarRechazaArchivosNoCsvOVacios() throws Exception {
        mvc.perform(multipart("/contactos/importar")
                        .file(new MockMultipartFile("archivo", "foto.png", "image/png", new byte[] {1, 2, 3}))
                        .with(como(yo))
                        .with(csrf()))
                .andExpect(redirectedUrl("/contactos/importar"));
        mvc.perform(multipart("/contactos/importar")
                        .file(new MockMultipartFile("archivo", "c.csv", "text/csv", "telefono\n300".getBytes()))
                        .with(como(yo))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("msgError"));
        mvc.perform(get("/contactos/importar").with(como(yo))).andExpect(status().isOk());
    }

    private java.util.List<String> nombres(Filtro filtro) {
        Page<Contacto> page = contactos.buscar(yo.getId(), filtro, 0);
        return page.map(Contacto::getNombre).getContent();
    }
}
