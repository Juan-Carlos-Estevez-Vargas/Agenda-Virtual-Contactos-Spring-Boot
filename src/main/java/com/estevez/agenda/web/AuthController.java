package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.formulario.RegistroForm;
import com.estevez.agenda.servicio.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Inicio de sesión y registro. */
@Controller
public class AuthController {

    private final UsuarioService usuarios;

    public AuthController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping("/login")
    public String login(Authentication auth) {
        return conSesion(auth) ? "redirect:/inicio" : "login";
    }

    @GetMapping("/registro")
    public String registro(Authentication auth, Model model) {
        if (conSesion(auth)) {
            return "redirect:/inicio";
        }
        model.addAttribute("registro", new RegistroForm());
        return "registro";
    }

    @PostMapping("/registro")
    public String registrar(
            @Valid @ModelAttribute("registro") RegistroForm form, BindingResult resultado, RedirectAttributes flash) {
        if (resultado.hasErrors()) {
            return "registro";
        }
        try {
            usuarios.registrar(form);
        } catch (ReglaNegocioException e) {
            Errores.aFormulario(e, resultado);
            return "registro";
        }
        flash.addFlashAttribute("msgExito", "Tu cuenta está lista. Ya puedes iniciar sesión.");
        return "redirect:/login";
    }

    static boolean conSesion(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }
}
