package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.UsuarioRepository;
import com.estevez.agenda.seguridad.VerificadorCaptcha;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Recuperar la contraseña por correo, con el correo y el CAPTCHA simulados. */
@TestPropertySource(
        properties = {
            "spring.mail.host=smtp.agendex.test",
            "app.correo.remitente=no-responder@agendex.test",
            "app.url-base=https://agendex.test/"
        })
class RecuperacionTest extends PruebaIntegracion {

    private static final Pattern ENLACE = Pattern.compile("https://agendex\\.test/recuperar/([A-Za-z0-9_-]{43})");

    @MockitoBean
    JavaMailSender correo;

    @MockitoBean
    VerificadorCaptcha captcha;

    @Autowired
    UsuarioRepository usuarios;

    @BeforeEach
    void captchaAprueba() {
        when(captcha.verificar(any(), any())).thenReturn(true);
        clearInvocations(correo);
    }

    private String pedirEnlace(Usuario u) throws Exception {
        mvc.perform(post("/recuperar").with(csrf()).param("email", u.getEmail().toUpperCase()))
                .andExpect(redirectedUrl("/login"));
        ArgumentCaptor<SimpleMailMessage> mensaje = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo, times(1)).send(mensaje.capture());
        clearInvocations(correo);
        assertThat(mensaje.getValue().getTo()).containsExactly(u.getEmail());
        Matcher m = ENLACE.matcher(mensaje.getValue().getText());
        assertThat(m.find()).as("el correo trae el enlace con URL_BASE").isTrue();
        return m.group(1);
    }

    @Test
    void elLoginMuestraElEnlaceYElFlujoCompletoCambiaLaContrasena() throws Exception {
        mvc.perform(get("/login")).andExpect(content().string(Matchers.containsString("¿Olvidaste tu contraseña?")));
        Usuario u = nuevoUsuario();
        clearInvocations(correo); // el correo de verificación de la cuenta nueva
        // Una sesión abierta antes (por ejemplo, de quien robó la contraseña).
        MockHttpSession abierta =
                (MockHttpSession) mvc.perform(formLogin().user(u.getUsername()).password(CLAVE))
                        .andReturn()
                        .getRequest()
                        .getSession(false);
        String token = pedirEnlace(u);

        mvc.perform(get("/recuperar/" + token)).andExpect(view().name("recuperar/restablecer"));
        mvc.perform(post("/recuperar/" + token)
                        .with(csrf())
                        .param("nueva", "otra-clave-123")
                        .param("confirmar", "no-coincide"))
                .andExpect(view().name("recuperar/restablecer"));
        mvc.perform(post("/recuperar/" + token)
                        .with(csrf())
                        .param("nueva", "otra-clave-123")
                        .param("confirmar", "otra-clave-123"))
                .andExpect(redirectedUrl("/login"));

        mvc.perform(formLogin().user(u.getUsername()).password("otra-clave-123"))
                .andExpect(authenticated());
        mvc.perform(get("/inicio").session(abierta)).andExpect(redirectedUrl("/login?sesionCerrada"));
        // El enlace sirve una sola vez.
        mvc.perform(get("/recuperar/" + token)).andExpect(view().name("recuperar/invalido"));
        mvc.perform(post("/recuperar/" + token)
                        .with(csrf())
                        .param("nueva", "tercera-clave-1")
                        .param("confirmar", "tercera-clave-1"))
                .andExpect(view().name("recuperar/invalido"));
    }

    @Test
    void soloSirveElUltimoEnlaceYNoSeGuardaElTokenEnClaro() throws Exception {
        Usuario u = nuevoUsuario();
        clearInvocations(correo); // el correo de verificación de la cuenta nueva
        String primero = pedirEnlace(u);
        String segundo = pedirEnlace(u);

        mvc.perform(get("/recuperar/" + primero)).andExpect(view().name("recuperar/invalido"));
        mvc.perform(get("/recuperar/" + segundo)).andExpect(view().name("recuperar/restablecer"));
        assertThat(usuarios.findById(u.getId()).orElseThrow().getPassword()).doesNotContain(segundo);
    }

    @Test
    void correoDesconocidoRespondeIgualYNoEnvia() throws Exception {
        mvc.perform(post("/recuperar").with(csrf()).param("email", "nadie@ejemplo.com"))
                .andExpect(redirectedUrl("/login"));
        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void enlacesMalFormadosOInventados() throws Exception {
        mvc.perform(get("/recuperar/abc")).andExpect(view().name("recuperar/invalido"));
        mvc.perform(get("/recuperar/" + "A".repeat(43))).andExpect(view().name("recuperar/invalido"));
    }

    @Test
    void captchaRechazadoNoEnviaNiRegistra() throws Exception {
        when(captcha.verificar(any(), any())).thenReturn(false);
        Usuario u = nuevoUsuario();
        clearInvocations(correo); // el correo de verificación de la cuenta nueva
        mvc.perform(post("/recuperar").with(csrf()).param("email", u.getEmail()))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("no eres un robot")));
        verify(correo, never()).send(any(SimpleMailMessage.class));

        mvc.perform(post("/registro")
                        .with(csrf())
                        .param("nombre", "Bot")
                        .param("apellido", "Bot")
                        .param("username", "bot-captcha")
                        .param("email", "bot@ejemplo.com")
                        .param("password", CLAVE)
                        .param("confirmarPassword", CLAVE)
                        .param("aceptaTerminos", "true"))
                .andExpect(content().string(Matchers.containsString("no eres un robot")));
        assertThat(usuarios.findByUsername("bot-captcha")).isEmpty();
        verify(captcha, times(2)).verificar(any(), anyString());
    }
}
