package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.estevez.agenda.dominio.Rol;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.RegistroForm;
import com.estevez.agenda.repositorio.RolRepository;
import com.estevez.agenda.seguridad.Totp;
import com.estevez.agenda.servicio.AdminService;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

/** Verificación en dos pasos y panel de administración. */
@TestPropertySource(properties = "app.admin.usuarios=jefa-admin, otra-que-no-existe")
class DosPasosYAdminTest extends PruebaIntegracion {

    private static final Pattern CLAVE_MANUAL = Pattern.compile("<code>([A-Z2-7 ]{20,})</code>");
    private static final Pattern RESPALDO = Pattern.compile("<code>([a-z2-9]{5}-[a-z2-9]{5})</code>");

    @Autowired
    Clock reloj;

    @Autowired
    AdminService adminService;

    @Autowired
    RolRepository roles;

    private String codigo(String secreto) {
        return Totp.codigoActual(secreto, reloj.instant().getEpochSecond());
    }

    /** Activa la verificación en dos pasos desde el perfil; devuelve el secreto y los respaldos. */
    private record Activada(String secreto, List<String> respaldos) {}

    private Activada activar(Usuario u) throws Exception {
        String html = mvc.perform(get("/perfil/dos-pasos").with(como(u)))
                .andExpect(view().name("dos-pasos"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("data:image/png;base64,");
        Matcher m = CLAVE_MANUAL.matcher(html);
        assertThat(m.find()).isTrue();
        String secreto = m.group(1).replace(" ", "");

        mvc.perform(post("/perfil/dos-pasos").with(como(u)).with(csrf()).param("codigo", "000000"))
                .andExpect(view().name("dos-pasos"));
        String respaldosHtml = mvc.perform(
                        post("/perfil/dos-pasos").with(como(u)).with(csrf()).param("codigo", codigo(secreto)))
                .andExpect(view().name("dos-pasos-respaldos"))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        List<String> respaldos =
                RESPALDO.matcher(respaldosHtml).results().map(r -> r.group(1)).toList();
        assertThat(respaldos).hasSize(8);
        return new Activada(secreto, respaldos);
    }

    private MockHttpSession entrar(Usuario u) throws Exception {
        MvcResult r = mvc.perform(formLogin().user(u.getUsername()).password(CLAVE))
                .andExpect(redirectedUrl("/login/codigo"))
                .andReturn();
        return (MockHttpSession) r.getRequest().getSession(false);
    }

    @Test
    void conDosPasosElLoginPideElCodigoYBloqueaTodoLoDemas() throws Exception {
        Usuario u = nuevoUsuario();
        Activada a = activar(u);

        MockHttpSession sesion = entrar(u);
        mvc.perform(get("/inicio").session(sesion)).andExpect(redirectedUrl("/login/codigo"));
        mvc.perform(get("/contactos/exportar.csv").session(sesion)).andExpect(redirectedUrl("/login/codigo"));
        mvc.perform(get("/login/codigo").session(sesion)).andExpect(view().name("login-codigo"));

        mvc.perform(post("/login/codigo").session(sesion).with(csrf()).param("codigo", "000000"))
                .andExpect(view().name("login-codigo"));
        mvc.perform(post("/login/codigo").session(sesion).with(csrf()).param("codigo", codigo(a.secreto())))
                .andExpect(redirectedUrl("/inicio"));
        mvc.perform(get("/inicio").session(sesion)).andExpect(status().isOk());

        // Un código de respaldo sirve una sola vez.
        String respaldo = a.respaldos().getFirst();
        MockHttpSession otra = entrar(u);
        mvc.perform(post("/login/codigo").session(otra).with(csrf()).param("codigo", respaldo.toUpperCase()))
                .andExpect(redirectedUrl("/inicio"));
        MockHttpSession tercera = entrar(u);
        mvc.perform(post("/login/codigo").session(tercera).with(csrf()).param("codigo", respaldo))
                .andExpect(view().name("login-codigo"));
    }

    @Test
    void muchosCodigosMalosCierranLaSesion() throws Exception {
        Usuario u = nuevoUsuario();
        activar(u);
        MockHttpSession sesion = entrar(u);
        String destino = null;
        for (int i = 0; i < 5; i++) {
            destino = mvc.perform(
                            post("/login/codigo").session(sesion).with(csrf()).param("codigo", "111111"))
                    .andReturn()
                    .getResponse()
                    .getRedirectedUrl();
        }
        assertThat(destino).isEqualTo("/login?bloqueado");
    }

    @Test
    void desactivarPideContrasenaYCodigo() throws Exception {
        Usuario u = nuevoUsuario();
        Activada a = activar(u);
        mvc.perform(post("/perfil/dos-pasos/desactivar")
                        .with(como(u))
                        .with(csrf())
                        .param("password", "mala")
                        .param("codigo", codigo(a.secreto())))
                .andExpect(redirectedUrl("/perfil"));
        assertThat(usuarioRepository.findById(u.getId()).orElseThrow().isTotpActivo())
                .isTrue();
        mvc.perform(post("/perfil/dos-pasos/desactivar")
                        .with(como(u))
                        .with(csrf())
                        .param("password", CLAVE)
                        .param("codigo", a.respaldos().get(1)))
                .andExpect(redirectedUrl("/perfil"));
        Usuario sin = usuarioRepository.findById(u.getId()).orElseThrow();
        assertThat(sin.isTotpActivo()).isFalse();
        assertThat(sin.getTotpSecreto()).isNull();
        mvc.perform(formLogin().user(u.getUsername()).password(CLAVE)).andExpect(redirectedUrl("/inicio"));
    }

    @Test
    void sinDosPasosElLoginEntraDirecto() throws Exception {
        Usuario u = nuevoUsuario();
        mvc.perform(formLogin().user(u.getUsername()).password(CLAVE)).andExpect(redirectedUrl("/inicio"));
        mvc.perform(get("/perfil").with(como(u))).andExpect(status().isOk());
    }

    // --- Administración ---

    private Usuario nuevoAdmin() {
        Usuario u = nuevoUsuario();
        Set<Rol> r = new HashSet<>(u.getRoles());
        r.add(roles.findByNombre(Rol.ADMIN).orElseThrow());
        u.setRoles(r);
        return usuarioRepository.save(u);
    }

    @Test
    void soloLosAdministradoresVenElPanel() throws Exception {
        Usuario normal = nuevoUsuario();
        mvc.perform(get("/admin").with(como(normal))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/cuentas/" + normal.getId() + "/eliminar")
                        .with(como(normal))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        Usuario admin = nuevoAdmin();
        String html = mvc.perform(get("/admin").with(como(admin)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains(normal.getUsername()).contains("Tu cuenta");
        mvc.perform(get("/admin").param("q", normal.getUsername()).with(como(admin)))
                .andExpect(status().isOk());
    }

    @Test
    void suspenderReactivarYBorrarCuentas() throws Exception {
        Usuario admin = nuevoAdmin();
        Usuario u = nuevoUsuario();

        mvc.perform(post("/admin/cuentas/" + u.getId() + "/suspender")
                        .with(como(admin))
                        .with(csrf()))
                .andExpect(redirectedUrl("/admin"));
        mvc.perform(formLogin().user(u.getUsername()).password(CLAVE)).andExpect(unauthenticated());

        mvc.perform(post("/admin/cuentas/" + u.getId() + "/suspender")
                        .param("suspender", "false")
                        .with(como(admin))
                        .with(csrf()))
                .andExpect(redirectedUrl("/admin"));
        mvc.perform(formLogin().user(u.getUsername()).password(CLAVE)).andExpect(redirectedUrl("/inicio"));

        // Nunca la propia.
        mvc.perform(post("/admin/cuentas/" + admin.getId() + "/eliminar")
                        .with(como(admin))
                        .with(csrf()))
                .andExpect(redirectedUrl("/admin"));
        assertThat(usuarioRepository.findById(admin.getId())).isPresent();

        mvc.perform(post("/admin/cuentas/" + u.getId() + "/eliminar")
                        .with(como(admin))
                        .with(csrf()))
                .andExpect(redirectedUrl("/admin"));
        assertThat(usuarioRepository.findById(u.getId())).isEmpty();
        mvc.perform(post("/admin/cuentas/999999/eliminar").with(como(admin)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminUsuariosDaElRolAlArrancar() {
        RegistroForm form = new RegistroForm();
        form.setNombre("Jefa");
        form.setApellido("Admin");
        form.setUsername("jefa-admin");
        form.setEmail("jefa@ejemplo.com");
        form.setPassword(CLAVE);
        form.setConfirmarPassword(CLAVE);
        form.setAceptaTerminos(true);
        Usuario jefa = usuarioService.registrar(form);
        assertThat(jefa.esAdmin()).isFalse();

        adminService.asignarAdministradores();

        assertThat(usuarioRepository.findById(jefa.getId()).orElseThrow().esAdmin())
                .isTrue();
        assertThat(adminService.estadisticas().cuentas()).isPositive();
    }
}
