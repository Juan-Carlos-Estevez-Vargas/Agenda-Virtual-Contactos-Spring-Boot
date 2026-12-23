package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.DatoContacto;
import com.estevez.agenda.dominio.Grupo;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.servicio.ContactoService;
import com.estevez.agenda.servicio.ContactoService.Filtro;
import com.estevez.agenda.servicio.ContactoService.Orden;
import com.estevez.agenda.servicio.ExportacionService;
import com.estevez.agenda.servicio.GrupoService;
import com.estevez.agenda.servicio.ImportacionService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

/** Varios teléfonos, correos y grupos por contacto, y la papelera. */
class ContactosMultiplesYPapeleraTest extends PruebaIntegracion {

    @Autowired
    ContactoService contactos;

    @Autowired
    GrupoService grupos;

    @Autowired
    ExportacionService exportacion;

    @Autowired
    ImportacionService importacion;

    @Autowired
    JdbcTemplate jdbc;

    Usuario yo;
    Grupo familia;
    Grupo trabajo;

    @BeforeEach
    void preparar() {
        yo = nuevoUsuario();
        List<Grupo> lista = grupos.listar(yo.getId());
        familia = lista.stream()
                .filter(g -> g.getNombre().equals("Familia"))
                .findFirst()
                .orElseThrow();
        trabajo = lista.stream()
                .filter(g -> g.getNombre().equals("Trabajo"))
                .findFirst()
                .orElseThrow();
    }

    private Contacto crear(String nombre) {
        ContactoForm f = new ContactoForm();
        f.setNombre(nombre);
        return contactos.crear(yo.getId(), f);
    }

    @Test
    void guardarVariosTelefonosCorreosYGruposDesdeElFormulario() throws Exception {
        String html = mvc.perform(get("/contactos/nuevo").with(como(yo)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("otrosTelefonos[0].valor").contains("otrosCorreos[0].valor");

        mvc.perform(post("/contactos")
                        .with(como(yo))
                        .with(csrf())
                        .param("nombre", "Elena")
                        .param("telefono", "3001112233")
                        .param("email", "elena@ejemplo.com")
                        .param("otrosTelefonos[0].valor", "601 555 0000")
                        .param("otrosTelefonos[0].etiqueta", "Casa")
                        .param("otrosTelefonos[1].valor", "")
                        .param("otrosTelefonos[1].etiqueta", "Móvil")
                        .param("otrosCorreos[0].valor", "Elena@Trabajo.com")
                        .param("otrosCorreos[0].etiqueta", "Trabajo")
                        .param(
                                "grupoIds",
                                familia.getId().toString(),
                                trabajo.getId().toString()))
                .andExpect(redirectedUrlPattern("/contactos/*"));

        Contacto elena = contactos.todos(yo.getId()).getFirst();
        Contacto completo = contactos.buscar(yo.getId(), elena.getId());
        assertThat(completo.getOtrosTelefonos()).containsExactly(new DatoContacto("601 555 0000", "Casa"));
        assertThat(completo.getOtrosCorreos()).containsExactly(new DatoContacto("elena@trabajo.com", "Trabajo"));
        assertThat(completo.getGrupos()).extracting(Grupo::getNombre).containsExactly("Familia", "Trabajo");

        String detalle = mvc.perform(get("/contactos/" + elena.getId()).with(como(yo)))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(detalle)
                .contains("601 555 0000")
                .contains("elena@trabajo.com")
                .contains("Trabajo");

        // Se encuentra por el teléfono adicional y en los dos grupos.
        assertThat(contactos
                        .buscar(yo.getId(), new Filtro("555 0000", null, false, Orden.NOMBRE), 0)
                        .getTotalElements())
                .isEqualTo(1);
        assertThat(contactos
                        .buscar(yo.getId(), new Filtro(null, trabajo.getId(), false, Orden.NOMBRE), 0)
                        .getTotalElements())
                .isEqualTo(1);
        mvc.perform(get("/contactos").param("grupo", familia.getId().toString()).with(como(yo)))
                .andExpect(status().isOk());
        mvc.perform(get("/grupos").with(como(yo))).andExpect(status().isOk());
        assertThat(grupos.resumen(yo.getId()))
                .filteredOn(r -> r.getGrupo().getId().equals(trabajo.getId()))
                .extracting(r -> r.getTotal())
                .containsExactly(1L);

        // Editar sin los adicionales los quita.
        mvc.perform(post("/contactos/" + elena.getId())
                        .with(como(yo))
                        .with(csrf())
                        .param("nombre", "Elena")
                        .param("grupoIds", familia.getId().toString()))
                .andExpect(redirectedUrl("/contactos/" + elena.getId()));
        Contacto editado = contactos.buscar(yo.getId(), elena.getId());
        assertThat(editado.getOtrosTelefonos()).isEmpty();
        assertThat(editado.getGrupos()).extracting(Grupo::getNombre).containsExactly("Familia");
    }

    @Test
    void telefonoAdicionalInvalidoSeMarcaEnElFormulario() throws Exception {
        mvc.perform(post("/contactos")
                        .with(como(yo))
                        .with(csrf())
                        .param("nombre", "Mal")
                        .param("otrosTelefonos[0].valor", "abc"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("contacto", "otrosTelefonos[0].valor"));
    }

    @Test
    void exportarEImportarConservaLosDatosAdicionalesYLosGrupos() {
        ContactoForm f = new ContactoForm();
        f.setNombre("Iván");
        f.setTelefono("3001234567");
        f.setEmail("ivan@casa.com");
        f.getOtrosTelefonos().add(new ContactoForm.TelefonoForm("6015550000", "Casa"));
        f.getOtrosCorreos().add(new ContactoForm.CorreoForm("ivan@trabajo.com", "Trabajo"));
        f.setGrupoIds(List.of(familia.getId(), trabajo.getId()));
        contactos.crear(yo.getId(), f);

        String csv = exportacion.csv(yo.getId());
        assertThat(csv)
                .contains("Familia; Trabajo")
                .contains("Casa: 6015550000")
                .contains("Trabajo: ivan@trabajo.com");
        String vcf = exportacion.vcard(yo.getId());
        assertThat(vcf)
                .contains("TEL;TYPE=HOME:6015550000")
                .contains("EMAIL;TYPE=INTERNET,WORK:ivan@trabajo.com")
                .contains("CATEGORIES:Familia,Trabajo");

        Usuario otro = nuevoUsuario();
        Usuario tercero = nuevoUsuario();
        assertThat(importacion.importarCsv(otro.getId(), csv, true).importados())
                .isEqualTo(1);
        assertThat(importacion.importarVcard(tercero.getId(), vcf, true).importados())
                .isEqualTo(1);
        for (Usuario u : List.of(otro, tercero)) {
            Contacto c = contactos.buscar(
                    u.getId(), contactos.todos(u.getId()).getFirst().getId());
            assertThat(c.getOtrosTelefonos()).containsExactly(new DatoContacto("6015550000", "Casa"));
            assertThat(c.getOtrosCorreos()).containsExactly(new DatoContacto("ivan@trabajo.com", "Trabajo"));
            assertThat(c.getGrupos()).extracting(Grupo::getNombre).containsExactly("Familia", "Trabajo");
        }
    }

    @Test
    void borrarMandaALaPapeleraYSePuedeDeshacer() throws Exception {
        Contacto ana = crear("Ana");
        crear("Bruno");

        mvc.perform(post("/contactos/" + ana.getId() + "/eliminar")
                        .with(como(yo))
                        .with(csrf()))
                .andExpect(redirectedUrl("/contactos"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash()
                        .attribute("deshacerId", ana.getId()));
        assertThat(contactos.todos(yo.getId())).extracting(Contacto::getNombre).containsExactly("Bruno");
        mvc.perform(get("/contactos/" + ana.getId()).with(como(yo))).andExpect(status().isNotFound());

        String papelera = mvc.perform(get("/contactos/papelera").with(como(yo)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(papelera).contains("Ana").doesNotContain("Bruno");

        mvc.perform(post("/contactos/papelera/" + ana.getId() + "/restaurar")
                        .with(como(yo))
                        .with(csrf())
                        .param("volver", "/contactos"))
                .andExpect(redirectedUrl("/contactos"));
        assertThat(contactos.todos(yo.getId())).hasSize(2);
        // Restaurar algo que no está en la papelera: 404.
        mvc.perform(post("/contactos/papelera/" + ana.getId() + "/restaurar")
                        .with(como(yo))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void laPapeleraEsDeCadaCuenta() throws Exception {
        Contacto ana = crear("Ana");
        contactos.eliminar(yo.getId(), ana.getId());
        Usuario otro = nuevoUsuario();

        mvc.perform(post("/contactos/papelera/" + ana.getId() + "/restaurar")
                        .with(como(otro))
                        .with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/contactos/papelera/" + ana.getId() + "/eliminar")
                        .with(como(otro))
                        .with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/contactos/papelera/vaciar").with(como(otro)).with(csrf()));
        assertThat(contactos.papelera(yo.getId())).hasSize(1);
        assertThat(contactos.papelera(otro.getId())).isEmpty();

        mvc.perform(post("/contactos/papelera/vaciar").with(como(yo)).with(csrf()))
                .andExpect(redirectedUrl("/contactos/papelera"));
        assertThat(contactos.papelera(yo.getId())).isEmpty();
    }

    @Test
    void laPapeleraSeVaciaSolaALos30Dias() {
        Contacto viejo = crear("Viejo");
        Contacto reciente = crear("Reciente");
        contactos.eliminar(yo.getId(), viejo.getId());
        contactos.eliminar(yo.getId(), reciente.getId());
        jdbc.update(
                "update contactos set eliminado_en = ? where id = ?",
                LocalDateTime.now().minusDays(31),
                viejo.getId());

        contactos.purgarPapelera();

        assertThat(contactos.papelera(yo.getId()))
                .extracting(Contacto::getNombre)
                .containsExactly("Reciente");
    }

    @Test
    void importarCsvConVariosGruposSeparadosPorPuntoYComa() throws Exception {
        String csv = """
                nombre,grupo,otros_telefonos
                Zoe,Familia; Club,Casa: 6015551111; 3200000000
                """;
        mvc.perform(multipart("/contactos/importar")
                        .file(new MockMultipartFile(
                                "archivo", "c.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)))
                        .with(como(yo))
                        .with(csrf()))
                .andExpect(status().isOk());
        Contacto zoe = contactos.buscar(
                yo.getId(), contactos.todos(yo.getId()).getFirst().getId());
        assertThat(zoe.getGrupos()).extracting(Grupo::getNombre).containsExactly("Club", "Familia");
        assertThat(zoe.getOtrosTelefonos())
                .containsExactly(new DatoContacto("6015551111", "Casa"), new DatoContacto("3200000000", "Otro"));
    }
}
