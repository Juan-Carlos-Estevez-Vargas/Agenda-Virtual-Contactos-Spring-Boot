package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.formulario.GrupoForm;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.GrupoService;
import com.estevez.agenda.servicio.Mensajes;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Grupos propios: crear, renombrar y borrar. */
@Controller
@RequestMapping("/grupos")
public class GrupoController {

    private final GrupoService grupos;

    public GrupoController(GrupoService grupos) {
        this.grupos = grupos;
    }

    @GetMapping
    public String listar(@AuthenticationPrincipal UsuarioAutenticado yo, Model model) {
        if (!model.containsAttribute("grupo")) {
            model.addAttribute("grupo", new GrupoForm());
        }
        model.addAttribute("resumen", grupos.resumen(yo.getId()));
        return "grupos";
    }

    @PostMapping
    public String crear(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @Valid @ModelAttribute("grupo") GrupoForm form,
            BindingResult resultado,
            Model model,
            RedirectAttributes flash) {
        if (!resultado.hasErrors()) {
            try {
                grupos.crear(yo.getId(), form.getNombre());
                flash.addFlashAttribute("msgExito", Mensajes.de("aviso.grupoCreado"));
                return "redirect:/grupos";
            } catch (ReglaNegocioException e) {
                Errores.aFormulario(e, resultado);
            }
        }
        model.addAttribute("resumen", grupos.resumen(yo.getId()));
        return "grupos";
    }

    @PostMapping("/{id}")
    public String renombrar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @PathVariable Long id,
            @Valid @ModelAttribute("renombrar") GrupoForm form,
            BindingResult resultado,
            RedirectAttributes flash) {
        if (resultado.hasErrors()) {
            flash.addFlashAttribute(
                    "msgError", Mensajes.de(resultado.getFieldErrors().getFirst()));
            return "redirect:/grupos";
        }
        try {
            grupos.renombrar(yo.getId(), id, form.getNombre());
            flash.addFlashAttribute("msgExito", Mensajes.de("aviso.grupoRenombrado"));
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("msgError", Mensajes.de(e));
        }
        return "redirect:/grupos";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(
            @AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id, RedirectAttributes flash) {
        grupos.eliminar(yo.getId(), id);
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.grupoEliminado"));
        return "redirect:/grupos";
    }
}
