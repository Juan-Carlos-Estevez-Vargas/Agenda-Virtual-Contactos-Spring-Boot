package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.servicio.ContactoService;
import com.estevez.agenda.servicio.DuplicadosService;
import com.estevez.agenda.servicio.FotoService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

/** Importar desde el celular (vCard) y fusionar contactos repetidos. */
class DuplicadosEImportacionVcardTest extends PruebaIntegracion {

    @Autowired
    ContactoService contactos;

    @Autowired
    DuplicadosService duplicados;

    @Autowired
    FotoService fotos;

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

    private String subir(String archivo, String contenido, boolean omitir) throws Exception {
        return mvc.perform(multipart("/contactos/importar")
                        .file(new MockMultipartFile(
                                "archivo", archivo, "text/vcard", contenido.getBytes(StandardCharsets.UTF_8)))
                        .param("omitirRepetidos", String.valueOf(omitir))
                        .with(como(yo))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void importarVcardDelCelularConGruposErroresYRepetidos() throws Exception {
        crear("Ana Gómez", "300 555 1234", null);
        String vcf = """
                BEGIN:VCARD
                VERSION:3.0
                FN:Ana Gómez
                TEL:+57 300 555 1234
                END:VCARD
                BEGIN:VCARD
                VERSION:3.0
                FN:Beto
                TEL:3001112233
                EMAIL:beto@ejemplo.com
                BDAY:1992-03-04
                CATEGORIES:Fútbol
                END:VCARD
                BEGIN:VCARD
                VERSION:3.0
                TEL:3009998877
                END:VCARD
                BEGIN:VCARD
                VERSION:3.0
                FN:Correo malo
                EMAIL:no-es-correo
                END:VCARD
                """;
        String html = subir("contactos.vcf", vcf, true);
        assertThat(html).contains("Contacto 3").contains("Contacto 4 (Correo malo)");

        List<Contacto> todos = contactos.todos(yo.getId());
        assertThat(todos).extracting(Contacto::getNombre).containsExactlyInAnyOrder("Ana Gómez", "Beto");
        Contacto beto = todos.stream()
                .filter(c -> c.getNombre().equals("Beto"))
                .findFirst()
                .orElseThrow();
        assertThat(beto.getFechaNacimiento()).isEqualTo(LocalDate.of(1992, 3, 4));
        assertThat(beto.getGrupos()).extracting("nombre").containsExactly("Fútbol");

        // Sin omitir, el repetido entra.
        subir("contactos.VCF", vcf, false);
        assertThat(contactos.todos(yo.getId()))
                .filteredOn(c -> c.getNombre().equals("Ana Gómez"))
                .hasSize(2);
    }

    @Test
    void vcardVacioORaroDaUnErrorClaro() throws Exception {
        assertThat(subir("vacio.vcf", "hola", true)).contains("No encontramos contactos");
    }

    @Test
    void encuentraYFusionaDuplicadosConservandoDatosYFoto() throws Exception {
        Contacto a = crear("Carla Ruiz", "+57 310 000 1111", null);
        Contacto b = crear("carla ruíz", "3100001111", "carla@ejemplo.com");
        Contacto c = crear("C. Ruiz", null, "CARLA@ejemplo.com");
        crear("Otra persona", "3201234567", null);
        ContactoForm notas = ContactoForm.desde(contactos.buscar(yo.getId(), c.getId()));
        notas.setNotas("Le gusta el café");
        notas.setFavorito(true);
        contactos.actualizar(yo.getId(), c.getId(), notas);
        fotos.guardar(yo.getId(), b.getId(), png());

        List<DuplicadosService.Grupo> grupos = duplicados.buscar(yo.getId());
        assertThat(grupos).hasSize(1);
        assertThat(grupos.getFirst().contactos())
                .extracting(Contacto::getId)
                .containsExactlyInAnyOrder(a.getId(), b.getId(), c.getId());
        assertThat(grupos.getFirst().motivos()).contains("mismo teléfono", "mismo correo");

        String html = mvc.perform(get("/contactos/duplicados").with(como(yo)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("Carla Ruiz").contains("C. Ruiz");

        mvc.perform(post("/contactos/duplicados/fusionar")
                        .with(como(yo))
                        .with(csrf())
                        .param("principal", String.valueOf(a.getId()))
                        .param("ids", String.valueOf(a.getId()), String.valueOf(b.getId()), String.valueOf(c.getId())))
                .andExpect(redirectedUrl("/contactos/duplicados"));

        List<Contacto> quedan = contactos.todos(yo.getId());
        assertThat(quedan).extracting(Contacto::getNombre).containsExactlyInAnyOrder("Carla Ruiz", "Otra persona");
        Contacto fusionado = contactos.buscar(yo.getId(), a.getId());
        assertThat(fusionado.getTelefono()).isEqualTo("+57 310 000 1111");
        assertThat(fusionado.getEmail()).isEqualTo("carla@ejemplo.com");
        assertThat(fusionado.getNotas()).isEqualTo("Le gusta el café");
        assertThat(fusionado.isFavorito()).isTrue();
        assertThat(fusionado.isConFoto()).isTrue();
        assertThat(fotos.obtener(yo.getId(), a.getId())).isNotEmpty();
        assertThat(duplicados.buscar(yo.getId())).isEmpty();
    }

    @Test
    void noSeFusionanContactosDeOtraCuenta() throws Exception {
        Contacto mio = crear("Dario", "3005550000", null);
        Usuario otro = nuevoUsuario();
        ContactoForm f = new ContactoForm();
        f.setNombre("Dario");
        Contacto ajeno = contactos.crear(otro.getId(), f);

        mvc.perform(post("/contactos/duplicados/fusionar")
                        .with(como(yo))
                        .with(csrf())
                        .param("principal", String.valueOf(mio.getId()))
                        .param("ids", String.valueOf(mio.getId()), String.valueOf(ajeno.getId())))
                .andExpect(status().isNotFound());
        assertThat(contactos.todos(otro.getId())).hasSize(1);

        // Uno solo no se puede fusionar.
        mvc.perform(post("/contactos/duplicados/fusionar")
                        .with(como(yo))
                        .with(csrf())
                        .param("principal", String.valueOf(mio.getId()))
                        .param("ids", String.valueOf(mio.getId())))
                .andExpect(redirectedUrl("/contactos/duplicados"));
        assertThat(contactos.todos(yo.getId())).hasSize(1);
    }

    private static byte[] png() throws Exception {
        BufferedImage img = new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
