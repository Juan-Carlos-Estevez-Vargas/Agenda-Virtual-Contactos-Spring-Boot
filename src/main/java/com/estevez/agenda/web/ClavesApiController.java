package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.Mensajes;
import com.estevez.agenda.servicio.TokenApiService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Página del perfil para crear y revocar las claves de la API REST. */
@Controller
@RequestMapping("/perfil/api")
public class ClavesApiController {

    private final TokenApiService tokens;

    public ClavesApiController(TokenApiService tokens) {
        this.tokens = tokens;
    }

    @GetMapping
    public String ver(@AuthenticationPrincipal UsuarioAutenticado yo, Model model) {
        model.addAttribute("claves", tokens.listar(yo.getId()));
        model.addAttribute("maximo", TokenApiService.MAX_POR_CUENTA);
        return "claves-api";
    }

    /**
     * Crea la clave y la muestra en la misma respuesta (sin redirigir), para
     * que no pase por la sesión. No se vuelve a mostrar.
     */
    @PostMapping
    public String crear(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(name = "nombre", required = false) String nombre,
            Model model) {
        try {
            model.addAttribute("claveNueva", tokens.crear(yo.getId(), nombre).clave());
        } catch (ReglaNegocioException e) {
            model.addAttribute("msgError", Mensajes.de(e));
        }
        return ver(yo, model);
    }

    @PostMapping("/{id}/revocar")
    public String revocar(
            @AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id, RedirectAttributes flash) {
        tokens.revocar(yo.getId(), id);
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.claveRevocada"));
        return "redirect:/perfil/api";
    }
}
