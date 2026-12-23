package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.seguridad.VerificadorCaptcha;
import com.estevez.agenda.servicio.VerificacionService;
import com.estevez.agenda.web.VerificacionController;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Confirmar el correo al registrarse y al cambiarlo, con el correo simulado. */
@TestPropertySource(
        properties = {
            "spring.mail.host=smtp.agendex.test",
            "app.correo.remitente=no-responder@agendex.test",
            "app.url-base=https://agendex.test"
        })
class VerificacionCorreoTest extends PruebaIntegracion {

    private static final Pattern ENLACE =
            Pattern.compile("https://agendex\\.test/confirmar-correo/([A-Za-z0-9_-]{43})");

    @MockitoBean
    JavaMailSender correo;

    @MockitoBean
    VerificadorCaptcha captcha;

    @Autowired
    VerificacionService verificacion;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void preparar() {
        when(captcha.verificar(any(), any())).thenReturn(true);
        clearInvocations(correo);
    }

    /** Último enlace enviado a esa dirección. */
    private String ultimoEnlace(String para) {
        ArgumentCaptor<SimpleMailMessage> mensajes = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo, atLeastOnce()).send(mensajes.capture());
        List<SimpleMailMessage> todos = mensajes.getAllValues();
        SimpleMailMessage ultimo = todos.getLast();
        assertThat(ultimo.getTo()).containsExactly(para);
        Matcher m = ENLACE.matcher(ultimo.getText());
        assertThat(m.find()).isTrue();
        clearInvocations(correo);
        return m.group(1);
    }

    @Test
    void cuentaNuevaDebeConfirmarAntesDeUsarLaAgenda() throws Exception {
        mvc.perform(post("/registro")
                        .with(csrf())
                        .param("nombre", "Nueva")
                        .param("apellido", "Cuenta")
                        .param("username", "nueva-verif")
                        .param("email", "nueva@ejemplo.com")
                        .param("password", CLAVE)
                        .param("confirmarPassword", CLAVE)
                        .param("aceptaTerminos", "true"))
                .andExpect(redirectedUrl("/login"));
        Usuario u = usuarioRepository.findByUsername("nueva-verif").orElseThrow();
        assertThat(u.isEmailVerificado()).isFalse();
        String token = ultimoEnlace("nueva@ejemplo.com");

        mvc.perform(get("/inicio").with(como(u))).andExpect(redirectedUrl("/verificar"));
        mvc.perform(get("/contactos").with(como(u))).andExpect(redirectedUrl("/verificar"));
        mvc.perform(get("/verificar").with(como(u))).andExpect(view().name("verificar"));
        // Puede llevarse sus datos o borrar la cuenta sin confirmar.
        mvc.perform(get("/contactos/exportar.csv").with(como(u))).andExpect(status().isOk());

        // Reenviar invalida el enlace anterior.
        mvc.perform(post("/verificar/reenviar").with(como(u)).with(csrf())).andExpect(redirectedUrl("/verificar"));
        String nuevo = ultimoEnlace("nueva@ejemplo.com");
        mvc.perform(get("/confirmar-correo/" + token)).andExpect(view().name("verificar-invalido"));

        mvc.perform(get("/confirmar-correo/" + nuevo)).andExpect(redirectedUrl("/login"));
        assertThat(usuarioRepository.findById(u.getId()).orElseThrow().isEmailVerificado())
                .isTrue();
        mvc.perform(get("/inicio").with(como(u))).andExpect(status().isOk());
        // El enlace sirve una sola vez.
        mvc.perform(get("/confirmar-correo/" + nuevo)).andExpect(view().name("verificar-invalido"));
    }

    @Test
    void corregirElCorreoMalEscritoAntesDeConfirmar() throws Exception {
        Usuario u = nuevoUsuarioSinVerificar();
        Usuario otro = nuevoUsuario();
        clearInvocations(correo);

        mvc.perform(post("/verificar/correo").with(como(u)).with(csrf()).param("email", otro.getEmail()))
                .andExpect(redirectedUrl("/verificar"));
        verify(correo, never()).send(any(SimpleMailMessage.class));

        mvc.perform(post("/verificar/correo").with(como(u)).with(csrf()).param("email", "Bien@Ejemplo.com"))
                .andExpect(redirectedUrl("/verificar"));
        String token = ultimoEnlace("bien@ejemplo.com");
        mvc.perform(get("/confirmar-correo/" + token).with(como(u))).andExpect(redirectedUrl("/inicio"));
        Usuario guardado = usuarioRepository.findById(u.getId()).orElseThrow();
        assertThat(guardado.getEmail()).isEqualTo("bien@ejemplo.com");
        assertThat(guardado.isEmailVerificado()).isTrue();
    }

    @Test
    void cambiarElCorreoEnElPerfilLoDejaPendienteHastaConfirmar() throws Exception {
        Usuario u = nuevoUsuario();
        String anterior = u.getEmail();
        clearInvocations(correo);
        mvc.perform(post("/perfil")
                        .with(como(u))
                        .with(csrf())
                        .param("nombre", u.getNombre())
                        .param("apellido", u.getApellido())
                        .param("email", "nuevo-perfil@ejemplo.com"))
                .andExpect(redirectedUrl("/perfil"));
        Usuario pendiente = usuarioRepository.findById(u.getId()).orElseThrow();
        assertThat(pendiente.getEmail()).isEqualTo(anterior);
        assertThat(pendiente.getEmailPendiente()).isEqualTo("nuevo-perfil@ejemplo.com");
        // Sigue usando la agenda mientras tanto.
        mvc.perform(get("/contactos").with(como(u))).andExpect(status().isOk());

        String token = ultimoEnlace("nuevo-perfil@ejemplo.com");
        mvc.perform(get("/confirmar-correo/" + token).with(como(u))).andExpect(redirectedUrl("/inicio"));
        Usuario confirmado = usuarioRepository.findById(u.getId()).orElseThrow();
        assertThat(confirmado.getEmail()).isEqualTo("nuevo-perfil@ejemplo.com");
        assertThat(confirmado.getEmailPendiente()).isNull();
    }

    @Test
    void cancelarElCambioAnulaElEnlace() throws Exception {
        Usuario u = nuevoUsuario();
        clearInvocations(correo);
        mvc.perform(post("/perfil")
                        .with(como(u))
                        .with(csrf())
                        .param("nombre", u.getNombre())
                        .param("apellido", u.getApellido())
                        .param("email", "cancelado@ejemplo.com"))
                .andExpect(redirectedUrl("/perfil"));
        String token = ultimoEnlace("cancelado@ejemplo.com");
        mvc.perform(post("/verificar/cancelar-cambio").with(como(u)).with(csrf()))
                .andExpect(redirectedUrl("/perfil"));
        mvc.perform(get("/confirmar-correo/" + token)).andExpect(view().name("verificar-invalido"));
        assertThat(usuarioRepository.findById(u.getId()).orElseThrow().getEmailPendiente())
                .isNull();
    }

    @Test
    void laLimpiezaBorraLasCuentasSinConfirmarDeMasDeUnaSemana() {
        Usuario vieja = nuevoUsuarioSinVerificar();
        Usuario reciente = nuevoUsuarioSinVerificar();
        Usuario verificada = nuevoUsuario();
        LocalDateTime haceDiezDias = LocalDateTime.now().minusDays(10);
        jdbc.update(
                "update usuarios set creado_en = ? where id in (?, ?)",
                haceDiezDias,
                vieja.getId(),
                verificada.getId());

        verificacion.limpiar();

        assertThat(usuarioRepository.findById(vieja.getId())).isEmpty();
        assertThat(usuarioRepository.findById(reciente.getId())).isPresent();
        assertThat(usuarioRepository.findById(verificada.getId())).isPresent();
    }

    @Test
    void revisionBasicaDelCorreoSinExpresionesRegulares() {
        assertThat(VerificacionController.pareceCorreo("ana@ejemplo.com")).isTrue();
        for (String malo : List.of(
                "",
                "ana",
                "@ejemplo.com",
                "ana@",
                "ana@ejemplo",
                "a b@ejemplo.com",
                "a@b@c.com",
                "ana@ejemplo.",
                "!@!." + "!.".repeat(5000))) {
            assertThat(VerificacionController.pareceCorreo(malo)).as(malo).isFalse();
        }
    }

    @Test
    void enlacesInventados() throws Exception {
        mvc.perform(get("/confirmar-correo/abc")).andExpect(view().name("verificar-invalido"));
        mvc.perform(get("/confirmar-correo/" + "B".repeat(43))).andExpect(view().name("verificar-invalido"));
    }
}
