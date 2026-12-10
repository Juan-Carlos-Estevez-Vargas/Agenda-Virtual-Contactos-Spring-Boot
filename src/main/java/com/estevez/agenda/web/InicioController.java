package com.estevez.agenda.web;

import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.ContactoService;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Portada pública, panel de inicio y páginas informativas. */
@Controller
public class InicioController {

    private final ContactoService contactos;
    private final Clock reloj;

    public InicioController(ContactoService contactos, Clock reloj) {
        this.contactos = contactos;
        this.reloj = reloj;
    }

    @GetMapping("/")
    public String portada(Authentication auth) {
        return AuthController.conSesion(auth) ? "redirect:/inicio" : "index";
    }

    @GetMapping("/inicio")
    public String inicio(@AuthenticationPrincipal UsuarioAutenticado yo, Model model) {
        model.addAttribute("resumen", contactos.resumen(yo.getId(), LocalDate.now(reloj)));
        return "inicio";
    }

    @GetMapping("/acerca")
    public String acerca() {
        return "acerca";
    }

    @GetMapping("/privacidad")
    public String privacidad() {
        return "privacidad";
    }

    @GetMapping("/terminos")
    public String terminos() {
        return "terminos";
    }
}
