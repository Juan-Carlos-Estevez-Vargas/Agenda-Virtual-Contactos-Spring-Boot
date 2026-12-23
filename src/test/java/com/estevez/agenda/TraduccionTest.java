package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.seguridad.VerificadorCaptcha;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** La app completa en español, inglés, portugués y francés, también los correos. */
@TestPropertySource(
        properties = {
            "spring.mail.host=smtp.agendex.test",
            "app.correo.remitente=no-responder@agendex.test",
            "app.url-base=https://agendex.test/"
        })
class TraduccionTest extends PruebaIntegracion {

    @MockitoBean
    JavaMailSender correo;

    @MockitoBean
    VerificadorCaptcha captcha;

    @BeforeEach
    void preparar() {
        when(captcha.verificar(any(), any())).thenReturn(true);
        clearInvocations(correo);
    }

    private static Properties leer(String archivo) throws IOException {
        Properties p = new Properties();
        try (InputStream in = TraduccionTest.class.getResourceAsStream("/" + archivo)) {
            assertThat(in).as(archivo).isNotNull();
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return p;
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pt", "fr"})
    void cadaIdiomaTieneTodosLosTextosYSonValidos(String idioma) throws IOException {
        Properties espanol = leer("messages.properties");
        Properties otro = leer("messages_" + idioma + ".properties");
        assertThat(otro.stringPropertyNames()).isEqualTo(espanol.stringPropertyNames());
        for (Properties p : new Properties[] {espanol, otro}) {
            for (String clave : p.stringPropertyNames()) {
                String texto = p.getProperty(clave);
                // Todos pasan por MessageFormat: un apóstrofo suelto se comería el texto.
                assertThat(texto.replace("''", "")).as(clave).doesNotContain("'");
                assertThat(new MessageFormat(texto, Locale.ROOT).format(new Object[] {2, "x", "y"}))
                        .as(clave)
                        .isNotBlank();
            }
        }
    }

    @ParameterizedTest
    @CsvSource({
        "en, Your contacts, sorted and private",
        "pt, Seus contatos, organizados e com privacidade",
        "fr, Vos contacts, bien rangés et privés"
    })
    void laPortadaSeVeEnCadaIdioma(String idioma, String titulo) throws Exception {
        String html = mvc.perform(get("/").param("idioma", idioma))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(html).contains("lang=\"" + idioma + "\"").contains(titulo);
    }

    @Test
    void sinElegirSeUsaElIdiomaDelNavegadorSiEstaAdmitido() throws Exception {
        String frances = mvc.perform(get("/login").header("Accept-Language", "fr-CA,fr;q=0.9,en;q=0.5"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(frances).contains("lang=\"fr\"").contains("Mot de passe oublié");

        String aleman = mvc.perform(get("/login").header("Accept-Language", "de-DE"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(aleman).contains("lang=\"es\"");
    }

    @Test
    void lasPaginasConSesionYLosErroresSeTraducen() throws Exception {
        Usuario u = nuevoUsuario();
        String contactos = mvc.perform(get("/contactos").param("idioma", "pt").with(como(u)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(contactos).contains("Lixeira").contains("Buscar por nome, telefone ou e-mail");

        String error = mvc.perform(post("/contactos")
                        .param("idioma", "en")
                        .param("nombre", "")
                        .with(como(u))
                        .with(csrf()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(error).contains("Enter the contact&#39;s name.");
    }

    @Test
    void elIdiomaElegidoSeGuardaEnLaCuentaYLosCorreosLleganEnEse() throws Exception {
        Usuario u = nuevoUsuario();
        assertThat(u.getIdioma()).isEqualTo("es");
        clearInvocations(correo);

        mvc.perform(get("/inicio").param("idioma", "fr").with(como(u))).andExpect(status().isOk());
        assertThat(usuarioRepository.findById(u.getId()).orElseThrow().getIdioma())
                .isEqualTo("fr");

        mvc.perform(post("/recuperar").with(csrf()).param("email", u.getEmail()));
        ArgumentCaptor<SimpleMailMessage> mensaje = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo).send(mensaje.capture());
        assertThat(mensaje.getValue().getSubject()).isEqualTo("AgendeX : changez votre mot de passe");
        assertThat(mensaje.getValue().getText())
                .startsWith("Bonjour " + u.getNombre() + ",")
                .contains("https://agendex.test/recuperar/");
    }

    @Test
    void quienSeRegistraEnOtroIdiomaRecibeGruposYCorreoEnEse() throws Exception {
        String usuario = "ingles" + System.nanoTime();
        mvc.perform(post("/registro")
                .header("Accept-Language", "en-US")
                .with(csrf())
                .param("nombre", "Ann")
                .param("apellido", "Lee")
                .param("username", usuario)
                .param("email", usuario + "@agendex.test")
                .param("password", CLAVE)
                .param("confirmarPassword", CLAVE)
                .param("aceptaTerminos", "true"));
        Usuario u = usuarioRepository.findByUsername(usuario).orElseThrow();
        assertThat(u.getIdioma()).isEqualTo("en");

        ArgumentCaptor<SimpleMailMessage> mensaje = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo).send(mensaje.capture());
        assertThat(mensaje.getValue().getSubject()).isEqualTo("AgendeX: confirm your email");

        u.setEmailVerificado(true);
        usuarioRepository.save(u);
        String grupos = mvc.perform(get("/grupos").with(como(u)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(grupos).contains("Family").contains("Friends");
    }
}
