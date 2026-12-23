package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.TokenApiRepository;
import com.estevez.agenda.servicio.TokenApiService;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** API REST con claves personales. */
class ApiRestTest extends PruebaIntegracion {

    private static final Pattern CLAVE_EN_PAGINA =
            Pattern.compile("<code class=\"clave-api\">(agx_[A-Za-z0-9_-]{43})</code>");

    @Autowired
    TokenApiService tokenApiService;

    @Autowired
    TokenApiRepository tokenApiRepository;

    private String clave(Usuario u) {
        return tokenApiService.crear(u.getId(), "pruebas").clave();
    }

    private static MockHttpServletRequestBuilder conClave(MockHttpServletRequestBuilder peticion, String clave) {
        return peticion.header("Authorization", "Bearer " + clave);
    }

    private static final String CONTACTO = """
            {"nombre": "Lucía Gómez", "telefono": "3001234567", "email": "lucia@example.com",
             "otrosTelefonos": [{"valor": "6011234567", "etiqueta": "Casa"}], "favorito": true}
            """;

    @Test
    void sinClaveOConClaveFalsaResponde401() throws Exception {
        mvc.perform(get("/api/v1/contactos"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
        mvc.perform(conClave(get("/api/v1/contactos"), "agx_" + "a".repeat(43))).andExpect(status().isUnauthorized());
        mvc.perform(conClave(get("/api/v1/contactos"), "otra-cosa")).andExpect(status().isUnauthorized());
    }

    @Test
    void laSesionDelNavegadorNoSirveParaLaApi() throws Exception {
        // Así un sitio ajeno no puede usar la cookie de sesión (no hace falta CSRF).
        Usuario u = nuevoUsuario();
        MockHttpSession sesion = (MockHttpSession)
                mvc.perform(formLogin("/login").user(u.getUsername()).password(CLAVE))
                        .andExpect(authenticated())
                        .andReturn()
                        .getRequest()
                        .getSession();
        mvc.perform(get("/inicio").session(sesion)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/contactos").session(sesion)).andExpect(status().isUnauthorized());
    }

    @Test
    void crearLeerEditarYBorrar() throws Exception {
        Usuario u = nuevoUsuario();
        String clave = clave(u);

        String creado = mvc.perform(conClave(post("/api/v1/contactos"), clave)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CONTACTO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/contactos/")))
                .andExpect(jsonPath("$.nombre").value("Lucía Gómez"))
                .andExpect(jsonPath("$.otrosTelefonos[0].etiqueta").value("Casa"))
                .andExpect(jsonPath("$.favorito").value(true))
                .andReturn()
                .getResponse()
                .getHeader("Location");

        mvc.perform(conClave(get("/api/v1/contactos").param("q", "lucía"), clave))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido", hasSize(1)))
                .andExpect(jsonPath("$.totalElementos").value(1));

        mvc.perform(conClave(put(creado), clave)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Lucía G.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Lucía G."))
                .andExpect(jsonPath("$.telefono").doesNotExist())
                .andExpect(jsonPath("$.otrosTelefonos", hasSize(0)));

        mvc.perform(conClave(delete(creado), clave)).andExpect(status().isNoContent());
        mvc.perform(conClave(get(creado), clave)).andExpect(status().isNotFound());
    }

    @Test
    void validaLosDatosYDevuelveLosErrores() throws Exception {
        String clave = clave(nuevoUsuario());
        mvc.perform(conClave(post("/api/v1/contactos"), clave)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"\", \"email\": \"no-es-correo\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nombre").exists())
                .andExpect(jsonPath("$.errores.email").exists());
        mvc.perform(conClave(post("/api/v1/contactos"), clave)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{no es json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cadaClaveSoloVeLosContactosDeSuCuenta() throws Exception {
        Usuario ana = nuevoUsuario();
        Usuario beto = nuevoUsuario();
        String deAna = clave(ana);
        String location = mvc.perform(conClave(post("/api/v1/contactos"), deAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CONTACTO))
                .andReturn()
                .getResponse()
                .getHeader("Location");

        String deBeto = clave(beto);
        mvc.perform(conClave(get(location), deBeto)).andExpect(status().isNotFound());
        mvc.perform(conClave(delete(location), deBeto)).andExpect(status().isNotFound());
        mvc.perform(conClave(get("/api/v1/contactos"), deBeto)).andExpect(jsonPath("$.contenido", hasSize(0)));
        mvc.perform(conClave(get(location), deAna)).andExpect(status().isOk());
    }

    @Test
    void gruposListarYCrear() throws Exception {
        String clave = clave(nuevoUsuario());
        mvc.perform(conClave(post("/api/v1/grupos"), clave)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Fútbol\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Fútbol"));
        mvc.perform(conClave(get("/api/v1/grupos"), clave))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Fútbol')].contactos").value(0));
    }

    @Test
    void cuentasSuspendidasOSinConfirmarNoEntran() throws Exception {
        Usuario u = nuevoUsuario();
        String clave = clave(u);
        Usuario guardado = usuarioRepository.findById(u.getId()).orElseThrow();
        guardado.setSuspendido(true);
        usuarioRepository.save(guardado);
        mvc.perform(conClave(get("/api/v1/contactos"), clave)).andExpect(status().isUnauthorized());

        Usuario sinConfirmar = nuevoUsuario();
        sinConfirmar.setEmailVerificado(false);
        sinConfirmar = usuarioRepository.save(sinConfirmar);
        mvc.perform(conClave(get("/api/v1/contactos"), clave(sinConfirmar))).andExpect(status().isUnauthorized());
    }

    @Test
    void crearYRevocarClavesDesdeElPerfil() throws Exception {
        Usuario u = nuevoUsuario();
        String html = mvc.perform(post("/perfil/api").with(como(u)).with(csrf()).param("nombre", "Mi script"))
                .andExpect(view().name("claves-api"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        Matcher m = CLAVE_EN_PAGINA.matcher(html);
        assertThat(m.find()).isTrue();
        String clave = m.group(1);
        mvc.perform(conClave(get("/api/v1/contactos"), clave)).andExpect(status().isOk());

        // Solo se guarda el hash, nunca la clave.
        var guardada =
                tokenApiRepository.findByUsuarioIdOrderByCreadoEnDesc(u.getId()).getFirst();
        assertThat(guardada.getTokenHash()).isNotEqualTo(clave).hasSize(64);
        assertThat(guardada.getUltimoUsoEn()).isNotNull();

        // Otra cuenta no puede revocarla.
        mvc.perform(post("/perfil/api/" + guardada.getId() + "/revocar")
                        .with(como(nuevoUsuario()))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        mvc.perform(post("/perfil/api/" + guardada.getId() + "/revocar")
                        .with(como(u))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
        mvc.perform(conClave(get("/api/v1/contactos"), clave)).andExpect(status().isUnauthorized());
    }

    @Test
    void elNombreDeLaClaveEsObligatorio() throws Exception {
        Usuario u = nuevoUsuario();
        mvc.perform(post("/perfil/api").with(como(u)).with(csrf()).param("nombre", "  "))
                .andExpect(view().name("claves-api"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.model()
                        .attributeExists("msgError"));
        assertThat(tokenApiRepository.countByUsuarioId(u.getId())).isZero();
    }
}
