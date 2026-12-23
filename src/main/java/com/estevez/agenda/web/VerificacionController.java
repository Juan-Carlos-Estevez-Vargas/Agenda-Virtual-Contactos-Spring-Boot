package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.seguridad.LimitadorSolicitudes;
import com.estevez.agenda.seguridad.LimitadorSolicitudes.Accion;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.Mensajes;
import com.estevez.agenda.servicio.UsuarioService;
import com.estevez.agenda.servicio.VerificacionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Confirmar el correo de la cuenta. */
@Controller
public class VerificacionController {

    private final VerificacionService verificacion;
    private final UsuarioService usuarios;
    private final LimitadorSolicitudes limitador;

    public VerificacionController(
            VerificacionService verificacion, UsuarioService usuarios, LimitadorSolicitudes limitador) {
        this.verificacion = verificacion;
        this.usuarios = usuarios;
        this.limitador = limitador;
    }

    /** Página para quien entró sin haber confirmado el correo. */
    @GetMapping("/verificar")
    public String pendiente(@AuthenticationPrincipal UsuarioAutenticado yo, Model model) {
        Usuario usuario = usuarios.buscar(yo.getId());
        if (usuario.isEmailVerificado()) {
            return "redirect:/inicio";
        }
        model.addAttribute("email", usuario.getEmail());
        return "verificar";
    }

    @PostMapping("/verificar/reenviar")
    public String reenviar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(name = "volver", required = false) String volver,
            HttpServletRequest request,
            RedirectAttributes flash) {
        String destino = "perfil".equals(volver) ? "redirect:/perfil" : "redirect:/verificar";
        if (!limitador.permitir(Accion.VERIFICACION, request.getRemoteAddr())) {
            flash.addFlashAttribute("msgError", Mensajes.de(AuthController.MSG_LIMITE));
            return destino;
        }
        verificacion.reenviar(yo.getId());
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.enlaceNuevo"));
        return destino;
    }

    /** "¿Escribiste mal tu correo?": solo mientras la cuenta no lo ha confirmado. */
    @PostMapping("/verificar/correo")
    public String corregir(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(defaultValue = "") String email,
            HttpServletRequest request,
            RedirectAttributes flash) {
        if (!limitador.permitir(Accion.VERIFICACION, request.getRemoteAddr())) {
            flash.addFlashAttribute("msgError", Mensajes.de(AuthController.MSG_LIMITE));
            return "redirect:/verificar";
        }
        if (!pareceCorreo(email)) {
            flash.addFlashAttribute("msgError", Mensajes.de("aviso.correoValido"));
            return "redirect:/verificar";
        }
        try {
            verificacion.corregir(yo.getId(), email);
            flash.addFlashAttribute("msgExito", Mensajes.de("aviso.enlaceCorreoNuevo"));
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("msgError", Mensajes.de(e));
        }
        return "redirect:/verificar";
    }

    /**
     * Revisión básica sin expresiones regulares (evita ReDoS): una sola @,
     * sin espacios, con algo antes y un punto en el dominio. El enlace que se
     * envía es la verdadera prueba.
     */
    public static boolean pareceCorreo(String email) {
        String e = email.strip();
        int arroba = e.indexOf('@');
        if (e.isEmpty() || e.length() > 120 || arroba < 1 || arroba != e.lastIndexOf('@')) {
            return false;
        }
        for (int i = 0; i < e.length(); i++) {
            if (Character.isWhitespace(e.charAt(i))) {
                return false;
            }
        }
        String dominio = e.substring(arroba + 1);
        int punto = dominio.lastIndexOf('.');
        return punto > 0 && punto < dominio.length() - 1;
    }

    @PostMapping("/verificar/cancelar-cambio")
    public String cancelarCambio(@AuthenticationPrincipal UsuarioAutenticado yo, RedirectAttributes flash) {
        verificacion.cancelarCambio(yo.getId());
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.cambioCancelado"));
        return "redirect:/perfil";
    }

    /** Enlace del correo. Funciona con o sin sesión. */
    @GetMapping("/confirmar-correo/{token}")
    public String confirmar(
            @PathVariable String token, Authentication auth, HttpSession sesion, RedirectAttributes flash) {
        Optional<Long> cuenta = verificacion.confirmar(token);
        if (cuenta.isEmpty()) {
            return "verificar-invalido";
        }
        boolean conSesion = auth != null
                && auth.getPrincipal() instanceof UsuarioAutenticado yo
                && yo.getId().equals(cuenta.get());
        if (conSesion) {
            sesion.setAttribute(InterceptorVerificacion.ATRIBUTO, Boolean.TRUE);
            flash.addFlashAttribute("msgExito", Mensajes.de("aviso.correoConfirmado"));
            return "redirect:/inicio";
        }
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.correoConfirmadoLogin"));
        return "redirect:/login";
    }
}
