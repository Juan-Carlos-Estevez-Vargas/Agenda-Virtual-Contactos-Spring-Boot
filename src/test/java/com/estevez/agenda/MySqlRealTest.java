package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.formulario.RegistroForm;
import com.estevez.agenda.repositorio.ContactoRepository;
import com.estevez.agenda.repositorio.FotoContactoRepository;
import com.estevez.agenda.repositorio.GrupoRepository;
import com.estevez.agenda.servicio.ContactoService;
import com.estevez.agenda.servicio.ContactoService.Filtro;
import com.estevez.agenda.servicio.ContactoService.Orden;
import com.estevez.agenda.servicio.FotoService;
import com.estevez.agenda.servicio.FotoServiceTest;
import com.estevez.agenda.servicio.UsuarioService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Las migraciones y las consultas contra el mismo MySQL de producción (la
 * imagen se lee de compose.yaml, así Dependabot actualiza una sola). Hibernate
 * valida que las entidades coincidan con el esquema real. Sin Docker se salta.
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class MySqlRealTest {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer(imagenDeCompose());

    @Autowired
    UsuarioService usuarios;

    @Autowired
    ContactoService contactos;

    @Autowired
    FotoService fotos;

    @Autowired
    GrupoRepository grupos;

    @Autowired
    ContactoRepository contactoRepository;

    @Autowired
    FotoContactoRepository fotoRepository;

    static DockerImageName imagenDeCompose() {
        try {
            Matcher m =
                    Pattern.compile("image:\\s*(mysql:[^\\s@]+)").matcher(Files.readString(Path.of("compose.yaml")));
            String imagen = m.find() ? m.group(1) : "mysql:8.4";
            return DockerImageName.parse(imagen).asCompatibleSubstituteFor("mysql");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private Usuario registrar(String username) {
        RegistroForm f = new RegistroForm();
        f.setNombre("Real");
        f.setApellido("MySQL");
        f.setUsername(username);
        f.setEmail(username + "@ejemplo.com");
        f.setPassword(PruebaIntegracion.CLAVE);
        f.setConfirmarPassword(PruebaIntegracion.CLAVE);
        f.setAceptaTerminos(true);
        return usuarios.registrar(f);
    }

    private Contacto contacto(Usuario u, String nombre) {
        ContactoForm f = new ContactoForm();
        f.setNombre(nombre);
        return contactos.crear(u.getId(), f);
    }

    @Test
    void esquemaConsultasFotosYBorradoEnCascada() throws IOException {
        Usuario u = registrar("mysql.real");
        assertThat(grupos.findByUsuarioIdOrderByNombreAsc(u.getId())).hasSize(4);

        // El escape de LIKE con '!' funciona en MySQL (con '\' fallaba).
        contacto(u, "Ana 100%");
        contacto(u, "Ana 100 x");
        contacto(u, "Bruno_dos");
        contacto(u, "Bruno-dos");
        assertThat(contactos
                        .buscar(u.getId(), new Filtro("100%", null, false, Orden.NOMBRE), 0)
                        .getContent())
                .extracting(Contacto::getNombre)
                .containsExactly("Ana 100%");
        assertThat(contactos
                        .buscar(u.getId(), new Filtro("o_d", null, false, Orden.NOMBRE), 0)
                        .getContent())
                .extracting(Contacto::getNombre)
                .containsExactly("Bruno_dos");

        // La foto cabe en VARBINARY(60000) y se borra con la cuenta.
        Contacto conFoto = contacto(u, "Con foto");
        fotos.guardar(u.getId(), conFoto.getId(), FotoServiceTest.imagen("png", 800, 800));
        assertThat(fotos.obtener(u.getId(), conFoto.getId())).isNotEmpty();

        usuarios.eliminarCuenta(u.getId(), PruebaIntegracion.CLAVE);
        assertThat(contactoRepository.findById(conFoto.getId())).isEmpty();
        assertThat(fotoRepository.findById(conFoto.getId())).isEmpty();
    }
}
