package com.estevez.agenda.web;

import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.Mensajes;
import com.estevez.agenda.servicio.UsuarioService;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Aceptar de nuevo la política y los términos cuando cambian de versión. */
@Controller
@RequestMapping("/terminos/aceptar")
public class TerminosController {

    private final UsuarioService usuarios;

    public TerminosController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    public String ver(@AuthenticationPrincipal UsuarioAutenticado yo, Model model) {
        if (usuarios.versionTerminos().equals(usuarios.buscar(yo.getId()).getTerminosVersion())) {
            return "redirect:/inicio";
        }
        model.addAttribute("version", usuarios.versionTerminos());
        return "terminos-aceptar";
    }

    @PostMapping
    public String aceptar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(defaultValue = "false") boolean acepta,
            HttpSession sesion,
            Model model) {
        if (!acepta) {
            model.addAttribute("version", usuarios.versionTerminos());
            model.addAttribute("error", Mensajes.de("aviso.marcarCasilla"));
            return "terminos-aceptar";
        }
        usuarios.aceptarTerminos(yo.getId());
        sesion.setAttribute(InterceptorTerminos.ATRIBUTO, usuarios.versionTerminos());
        return "redirect:/inicio";
    }
}
