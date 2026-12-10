package com.estevez.agenda.web;

import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.formulario.RestablecerPasswordForm;
import com.estevez.agenda.seguridad.LimitadorSolicitudes;
import com.estevez.agenda.seguridad.LimitadorSolicitudes.Accion;
import com.estevez.agenda.seguridad.SesionesActivas;
import com.estevez.agenda.seguridad.VerificadorCaptcha;
import com.estevez.agenda.servicio.RecuperacionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * "¿Olvidaste tu contraseña?". Si el correo no está configurado, estas
 * páginas responden 404 y el enlace no aparece en el login.
 */
@Controller
@RequestMapping("/recuperar")
public class RecuperacionController {

    static final String MSG_ENVIADO =
            "Si ese correo tiene una cuenta, te enviamos un enlace para cambiar la contraseña. Revisa también el spam.";

    private final RecuperacionService recuperacion;
    private final LimitadorSolicitudes limitador;
    private final VerificadorCaptcha captcha;
    private final SesionesActivas sesiones;

    public RecuperacionController(
            RecuperacionService recuperacion,
            LimitadorSolicitudes limitador,
            VerificadorCaptcha captcha,
            SesionesActivas sesiones) {
        this.recuperacion = recuperacion;
        this.limitador = limitador;
        this.captcha = captcha;
        this.sesiones = sesiones;
    }

    @ModelAttribute("captchaSiteKey")
    String captchaSiteKey() {
        return captcha.siteKeyPublica();
    }

    @GetMapping
    public String solicitar() {
        exigirActivo();
        return "recuperar/solicitar";
    }

    @PostMapping
    public String enviar(
            @RequestParam(defaultValue = "") String email,
            @RequestParam(name = VerificadorCaptcha.CAMPO, required = false) String tokenCaptcha,
            HttpServletRequest request,
            Model model,
            RedirectAttributes flash) {
        exigirActivo();
        String ip = request.getRemoteAddr();
        if (!limitador.permitir(Accion.RECUPERACION, ip)) {
            model.addAttribute("error", AuthController.MSG_LIMITE);
            return "recuperar/solicitar";
        }
        if (email.isBlank() || email.length() > 120) {
            model.addAttribute("error", "Escribe el correo de tu cuenta.");
            return "recuperar/solicitar";
        }
        if (!captcha.verificar(tokenCaptcha, ip)) {
            model.addAttribute("email", email);
            model.addAttribute("error", AuthController.MSG_CAPTCHA);
            return "recuperar/solicitar";
        }
        recuperacion.solicitar(email);
        flash.addFlashAttribute("msgExito", MSG_ENVIADO);
        return "redirect:/login";
    }

    @GetMapping("/{token}")
    public String formulario(@PathVariable String token, Model model) {
        exigirActivo();
        if (!recuperacion.enlaceValido(token)) {
            return "recuperar/invalido";
        }
        model.addAttribute("form", new RestablecerPasswordForm());
        model.addAttribute("token", token);
        return "recuperar/restablecer";
    }

    @PostMapping("/{token}")
    public String restablecer(
            @PathVariable String token,
            @Valid @ModelAttribute("form") RestablecerPasswordForm form,
            BindingResult resultado,
            Model model,
            RedirectAttributes flash) {
        exigirActivo();
        if (!recuperacion.enlaceValido(token)) {
            return "recuperar/invalido";
        }
        model.addAttribute("token", token);
        if (resultado.hasErrors()) {
            return "recuperar/restablecer";
        }
        try {
            // Si alguien más tenía la cuenta abierta, pierde el acceso.
            sesiones.cerrarTodas(recuperacion.restablecer(token, form.getNueva()));
        } catch (ReglaNegocioException e) {
            return "recuperar/invalido";
        }
        flash.addFlashAttribute(
                "msgExito",
                "Listo, ya puedes entrar con tu contraseña nueva. Cerramos tu sesión en los demás dispositivos.");
        return "redirect:/login";
    }

    private void exigirActivo() {
        if (!recuperacion.activo()) {
            throw new RecursoNoEncontradoException("Recuperación de contraseña no disponible");
        }
    }
}
