package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.servicio.AvisoCumpleanosService;
import com.estevez.agenda.servicio.ContactoService;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Aviso de cumpleaños por correo, con el correo simulado. */
@TestPropertySource(
        properties = {
            "spring.mail.host=smtp.agendex.test",
            "app.correo.remitente=no-responder@agendex.test",
            "app.url-base=https://agendex.test"
        })
class AvisoCumpleanosTest extends PruebaIntegracion {

    @MockitoBean
    JavaMailSender correo;

    @Autowired
    AvisoCumpleanosService avisos;

    @Autowired
    ContactoService contactos;

    @Autowired
    Clock reloj;

    private void contacto(Usuario u, String nombre, LocalDate nacimiento) {
        ContactoForm f = new ContactoForm();
        f.setNombre(nombre);
        f.setFechaNacimiento(nacimiento);
        contactos.crear(u.getId(), f);
    }

    @Test
    void elPerfilGuardaLaPreferenciaYCadaMananaSaleUnCorreo() throws Exception {
        LocalDate hoy = LocalDate.now(reloj);
        Usuario conAviso = nuevoUsuario();
        Usuario sinAviso = nuevoUsuario();
        contacto(conAviso, "Paula", hoy.plusDays(3).minusYears(30));
        contacto(conAviso, "Quique", hoy.plusDays(3).minusYears(41));
        contacto(conAviso, "Rita", hoy.plusDays(1).minusYears(20));
        contacto(sinAviso, "Sofía", hoy.plusDays(3).minusYears(25));

        String perfil = mvc.perform(get("/perfil").with(como(conAviso)))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(perfil).contains("Aviso de cumpleaños");
        mvc.perform(post("/perfil/cumpleanos").with(como(conAviso)).with(csrf()).param("dias", "3"))
                .andExpect(redirectedUrl("/perfil"));
        mvc.perform(post("/perfil/cumpleanos").with(como(conAviso)).with(csrf()).param("dias", "5"))
                .andExpect(redirectedUrl("/perfil"));
        assertThat(usuarioRepository.findById(conAviso.getId()).orElseThrow().getAvisoCumpleanosDias())
                .isEqualTo(3);

        clearInvocations(correo);
        int enviados = avisos.enviarAvisos();

        ArgumentCaptor<SimpleMailMessage> mensaje = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo, times(enviados)).send(mensaje.capture());
        SimpleMailMessage mio = mensaje.getAllValues().stream()
                .filter(m -> m.getTo()[0].equals(conAviso.getEmail()))
                .findFirst()
                .orElseThrow();
        assertThat(mio.getSubject()).isEqualTo("AgendeX: 2 contactos cumplen pronto");
        assertThat(mio.getText())
                .contains("Paula (cumple 30)")
                .contains("Quique (cumple 41)")
                .doesNotContain("Rita");
        assertThat(mensaje.getAllValues()).noneMatch(m -> m.getTo()[0].equals(sinAviso.getEmail()));

        // Apagarlo.
        mvc.perform(post("/perfil/cumpleanos").with(como(conAviso)).with(csrf()))
                .andExpect(redirectedUrl("/perfil"));
        assertThat(usuarioRepository.findById(conAviso.getId()).orElseThrow().getAvisoCumpleanosDias())
                .isNull();
    }
}
