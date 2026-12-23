package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.formulario.RegistroForm;
import com.estevez.agenda.seguridad.LimitadorSolicitudes;
import com.estevez.agenda.seguridad.LimitadorSolicitudes.Accion;
import com.estevez.agenda.seguridad.VerificadorCaptcha;
import com.estevez.agenda.servicio.RecuperacionService;
import com.estevez.agenda.servicio.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Inicio de sesión y registro. */
@Controller
public class AuthController {

    static final String MSG_LIMITE = "Hiciste demasiadas solicitudes seguidas. Espera una hora e inténtalo de nuevo.";
    static final String MSG_CAPTCHA = "Confirma que no eres un robot e inténtalo de nuevo.";

    private final UsuarioService usuarios;
    private final LimitadorSolicitudes limitador;
    private final VerificadorCaptcha captcha;
    private final RecuperacionService recuperacion;

    public AuthController(
            UsuarioService usuarios,
            LimitadorSolicitudes limitador,
            VerificadorCaptcha captcha,
            RecuperacionService recuperacion) {
        this.usuarios = usuarios;
        this.limitador = limitador;
        this.captcha = captcha;
        this.recuperacion = recuperacion;
    }

    @ModelAttribute("captchaSiteKey")
    String captchaSiteKey() {
        return captcha.siteKeyPublica();
    }

    @GetMapping("/login")
    public String login(Authentication auth, Model model) {
        if (conSesion(auth)) {
            return "redirect:/inicio";
        }
        model.addAttribute("recuperacionActiva", recuperacion.activo());
        return "login";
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
            @Valid @ModelAttribute("registro") RegistroForm form,
            BindingResult resultado,
            @RequestParam(name = VerificadorCaptcha.CAMPO, required = false) String tokenCaptcha,
            HttpServletRequest request,
            RedirectAttributes flash) {
        String ip = request.getRemoteAddr();
        if (!limitador.permitir(Accion.REGISTRO, ip)) {
            resultado.reject("limite", MSG_LIMITE);
            return "registro";
        }
        if (resultado.hasErrors()) {
            return "registro";
        }
        if (!captcha.verificar(tokenCaptcha, ip)) {
            resultado.reject("captcha", MSG_CAPTCHA);
            return "registro";
        }
        boolean porConfirmar;
        try {
            porConfirmar = !usuarios.registrar(form).isEmailVerificado();
        } catch (ReglaNegocioException e) {
            Errores.aFormulario(e, resultado);
            return "registro";
        }
        flash.addFlashAttribute(
                "msgExito",
                porConfirmar
                        ? "Tu cuenta está lista. Te enviamos un enlace para confirmar tu correo; ábrelo y luego inicia sesión."
                        : "Tu cuenta está lista. Ya puedes iniciar sesión.");
        return "redirect:/login";
    }

    static boolean conSesion(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }
}
