package com.estevez.agenda.web;

import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.ContactoService;
import com.estevez.agenda.servicio.UsuarioService;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Portada pública, panel de inicio y páginas informativas. */
@Controller
public class InicioController {

    private final ContactoService contactos;
    private final UsuarioService usuarios;
    private final Clock reloj;

    public InicioController(ContactoService contactos, UsuarioService usuarios, Clock reloj) {
        this.contactos = contactos;
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    @GetMapping("/")
    public String portada(Authentication auth) {
        return AuthController.conSesion(auth) ? "redirect:/inicio" : "index";
    }

    @GetMapping("/inicio")
    public String inicio(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(name = "tutorial", required = false) String tutorial,
            Model model) {
        model.addAttribute("resumen", contactos.resumen(yo.getId(), LocalDate.now(reloj)));
        boolean pedido = tutorial != null;
        model.addAttribute(
                "mostrarTutorial", pedido || !usuarios.buscar(yo.getId()).isTutorialVisto());
        return "inicio";
    }

    /** Lo llama js/tutorial.js al terminar o saltar el tutorial. */
    @PostMapping("/tutorial/visto")
    public ResponseEntity<Void> tutorialVisto(@AuthenticationPrincipal UsuarioAutenticado yo) {
        usuarios.marcarTutorialVisto(yo.getId());
        return ResponseEntity.noContent().build();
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
