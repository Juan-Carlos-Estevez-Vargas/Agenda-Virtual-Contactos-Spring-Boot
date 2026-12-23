package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.seguridad.SesionesActivas;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.AdminService;
import com.estevez.agenda.servicio.Mensajes;
import java.util.Optional;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/** Panel de administración: solo para {@code ROLE_ADMIN} (ver SeguridadConfig). */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final AdminService admin;
    private final SesionesActivas sesiones;

    public AdminController(AdminService admin, SesionesActivas sesiones) {
        this.admin = admin;
        this.sesiones = sesiones;
    }

    @GetMapping
    public String panel(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "page", defaultValue = "0") int pagina,
            Model model) {
        model.addAttribute("estadisticas", admin.estadisticas());
        model.addAttribute("cuentas", admin.cuentas(q, pagina));
        model.addAttribute("q", q);
        model.addAttribute(
                "urlBase",
                UriComponentsBuilder.fromPath("/admin")
                        .queryParamIfPresent("q", Optional.ofNullable(q).filter(s -> !s.isBlank()))
                        .build()
                        .encode()
                        .toUriString());
        return "admin";
    }

    @PostMapping("/cuentas/{id}/suspender")
    public String suspender(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @PathVariable Long id,
            @RequestParam(defaultValue = "true") boolean suspender,
            RedirectAttributes flash) {
        try {
            Usuario u = admin.suspender(yo.getId(), id, suspender);
            if (suspender) {
                sesiones.cerrarTodas(id);
            }
            flash.addFlashAttribute(
                    "msgExito",
                    Mensajes.de(suspender ? "aviso.cuentaSuspendida" : "aviso.cuentaReactivada", u.getUsername()));
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("msgError", Mensajes.de(e));
        }
        return "redirect:/admin";
    }

    @PostMapping("/cuentas/{id}/eliminar")
    public String eliminar(
            @AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id, RedirectAttributes flash) {
        try {
            Usuario u = admin.eliminar(yo.getId(), id);
            sesiones.cerrarTodas(id);
            flash.addFlashAttribute("msgExito", Mensajes.de("aviso.cuentaBorradaAdmin", u.getUsername()));
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("msgError", Mensajes.de(e));
        }
        return "redirect:/admin";
    }
}
