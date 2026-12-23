package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.formulario.CambioPasswordForm;
import com.estevez.agenda.formulario.PerfilForm;
import com.estevez.agenda.seguridad.SesionesActivas;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.AvisoCumpleanosService;
import com.estevez.agenda.servicio.DosPasosService;
import com.estevez.agenda.servicio.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Perfil propio. No hay id en la URL: siempre se trabaja con la cuenta de la
 * sesión, así nadie puede tocar la de otra persona.
 */
@Controller
@RequestMapping("/perfil")
public class PerfilController {

    private final UsuarioService usuarios;
    private final SesionesActivas sesiones;
    private final DosPasosService dosPasos;
    private final AvisoCumpleanosService avisos;

    public PerfilController(
            UsuarioService usuarios,
            SesionesActivas sesiones,
            DosPasosService dosPasos,
            AvisoCumpleanosService avisos) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.dosPasos = dosPasos;
        this.avisos = avisos;
    }

    @GetMapping
    public String ver(@AuthenticationPrincipal UsuarioAutenticado yo, Model model) {
        Usuario usuario = usuarios.buscar(yo.getId());
        if (!model.containsAttribute("perfil")) {
            model.addAttribute("perfil", PerfilForm.desde(usuario));
        }
        if (!model.containsAttribute("cambio")) {
            model.addAttribute("cambio", new CambioPasswordForm());
        }
        model.addAttribute("usuario", usuario);
        model.addAttribute("sesionesAbiertas", sesiones.contar(yo.getId()));
        model.addAttribute("respaldosDisponibles", dosPasos.respaldosDisponibles(yo.getId()));
        model.addAttribute("avisoDisponible", avisos.disponible());
        model.addAttribute("opcionesAviso", AvisoCumpleanosService.OPCIONES);
        return "perfil";
    }

    @PostMapping
    public String actualizar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @Valid @ModelAttribute("perfil") PerfilForm form,
            BindingResult resultado,
            Model model,
            RedirectAttributes flash) {
        if (!resultado.hasErrors()) {
            try {
                boolean pendiente = usuarios.actualizarPerfil(yo.getId(), form);
                flash.addFlashAttribute(
                        "msgExito",
                        pendiente
                                ? "Perfil actualizado. Te enviamos un enlace a tu correo nuevo para confirmarlo."
                                : "Perfil actualizado.");
                return "redirect:/perfil";
            } catch (ReglaNegocioException e) {
                Errores.aFormulario(e, resultado);
            }
        }
        return ver(yo, model);
    }

    @PostMapping("/password")
    public String cambiarPassword(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @Valid @ModelAttribute("cambio") CambioPasswordForm form,
            BindingResult resultado,
            HttpServletRequest request,
            Model model,
            RedirectAttributes flash) {
        if (!resultado.hasErrors()) {
            try {
                usuarios.cambiarPassword(yo.getId(), form);
                sesiones.cerrarOtras(yo.getId(), request.getSession().getId());
                flash.addFlashAttribute(
                        "msgExito", "Contraseña cambiada. Cerramos tu sesión en los demás dispositivos.");
                return "redirect:/perfil";
            } catch (ReglaNegocioException e) {
                Errores.aFormulario(e, resultado);
            }
        }
        return ver(yo, model);
    }

    @PostMapping("/cumpleanos")
    public String avisoCumpleanos(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(name = "dias", required = false) Integer dias,
            RedirectAttributes flash) {
        try {
            avisos.configurar(yo.getId(), dias);
            flash.addFlashAttribute(
                    "msgExito",
                    dias == null
                            ? "Apagamos el aviso de cumpleaños."
                            : "Listo, te avisaremos de los cumpleaños por correo.");
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("msgError", e.getMessage());
        }
        return "redirect:/perfil";
    }

    /** "Cerrar sesión en todos lados", menos en este dispositivo. */
    @PostMapping("/sesiones/cerrar")
    public String cerrarOtrasSesiones(
            @AuthenticationPrincipal UsuarioAutenticado yo, HttpServletRequest request, RedirectAttributes flash) {
        int cerradas = sesiones.cerrarOtras(yo.getId(), request.getSession().getId());
        flash.addFlashAttribute(
                "msgExito",
                cerradas == 0
                        ? "No tenías sesiones abiertas en otros dispositivos."
                        : "Cerramos " + cerradas + (cerradas == 1 ? " sesión" : " sesiones")
                                + " en otros dispositivos.");
        return "redirect:/perfil";
    }

    @PostMapping("/eliminar")
    public String eliminar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(name = "password", required = false) String password,
            @RequestParam(name = "volver", required = false) String volver,
            Authentication auth,
            HttpServletRequest request,
            HttpServletResponse response,
            RedirectAttributes flash) {
        try {
            usuarios.eliminarCuenta(yo.getId(), password);
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("msgError", "No se borró la cuenta: " + e.getMessage());
            // Desde la página de términos nuevos se vuelve allá (el perfil está bloqueado hasta aceptar).
            return "terminos".equals(volver) ? "redirect:/terminos/aceptar" : "redirect:/perfil";
        }
        sesiones.cerrarOtras(yo.getId(), request.getSession().getId());
        new SecurityContextLogoutHandler().logout(request, response, auth);
        return "redirect:/login?cuentaEliminada";
    }
}
