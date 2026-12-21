package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.seguridad.FiltroSegundoPaso;
import com.estevez.agenda.seguridad.IntentosLoginService;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.DosPasosService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Verificación en dos pasos: pedir el código al entrar, activarla y desactivarla. */
@Controller
public class DosPasosController {

    private final DosPasosService dosPasos;
    private final IntentosLoginService intentos;

    public DosPasosController(DosPasosService dosPasos, IntentosLoginService intentos) {
        this.dosPasos = dosPasos;
        this.intentos = intentos;
    }

    // --- Al iniciar sesión ---

    @GetMapping(FiltroSegundoPaso.RUTA)
    public String pedirCodigo(HttpSession sesion) {
        if (!Boolean.TRUE.equals(sesion.getAttribute(FiltroSegundoPaso.PENDIENTE))) {
            return "redirect:/inicio";
        }
        return "login-codigo";
    }

    @PostMapping(FiltroSegundoPaso.RUTA)
    public String revisarCodigo(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(defaultValue = "") String codigo,
            Authentication auth,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model) {
        HttpSession sesion = request.getSession();
        if (!Boolean.TRUE.equals(sesion.getAttribute(FiltroSegundoPaso.PENDIENTE))) {
            return "redirect:/inicio";
        }
        String ip = request.getRemoteAddr();
        if (dosPasos.verificar(yo.getId(), codigo)) {
            sesion.removeAttribute(FiltroSegundoPaso.PENDIENTE);
            intentos.registrarExito(yo.getUsername(), ip);
            return "redirect:/inicio";
        }
        intentos.registrarFallo(yo.getUsername(), ip);
        if (intentos.estaBloqueado(yo.getUsername(), ip)) {
            new SecurityContextLogoutHandler().logout(request, response, auth);
            return "redirect:/login?bloqueado";
        }
        model.addAttribute("error", "El código no es válido. Intenta con el que muestra ahora la app.");
        return "login-codigo";
    }

    // --- En el perfil ---

    @GetMapping("/perfil/dos-pasos")
    public String configurar(@AuthenticationPrincipal UsuarioAutenticado yo, Model model, RedirectAttributes flash) {
        if (dosPasos.activa(yo.getId())) {
            return "redirect:/perfil";
        }
        model.addAttribute("config", dosPasos.iniciar(yo.getId()));
        return "dos-pasos";
    }

    @PostMapping("/perfil/dos-pasos")
    public String activar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(defaultValue = "") String codigo,
            Model model) {
        try {
            List<String> respaldos = dosPasos.activar(yo.getId(), codigo);
            model.addAttribute("respaldos", respaldos);
            return "dos-pasos-respaldos";
        } catch (ReglaNegocioException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("config", dosPasos.iniciar(yo.getId()));
            return "dos-pasos";
        }
    }

    @PostMapping("/perfil/dos-pasos/respaldos")
    public String regenerar(@AuthenticationPrincipal UsuarioAutenticado yo, Model model) {
        model.addAttribute("respaldos", dosPasos.regenerarRespaldos(yo.getId()));
        return "dos-pasos-respaldos";
    }

    @PostMapping("/perfil/dos-pasos/desactivar")
    public String desactivar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(defaultValue = "") String password,
            @RequestParam(defaultValue = "") String codigo,
            RedirectAttributes flash) {
        try {
            dosPasos.desactivar(yo.getId(), password, codigo);
            flash.addFlashAttribute("msgExito", "Desactivamos la verificación en dos pasos.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("msgError", "No se desactivó: " + e.getMessage());
        }
        return "redirect:/perfil";
    }
}
