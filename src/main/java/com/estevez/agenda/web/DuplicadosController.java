package com.estevez.agenda.web;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.DuplicadosService;
import com.estevez.agenda.servicio.Mensajes;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Contactos repetidos: verlos y fusionarlos. */
@Controller
@RequestMapping("/contactos/duplicados")
public class DuplicadosController {

    private final DuplicadosService duplicados;

    public DuplicadosController(DuplicadosService duplicados) {
        this.duplicados = duplicados;
    }

    @GetMapping
    public String ver(@AuthenticationPrincipal UsuarioAutenticado yo, Model model) {
        model.addAttribute("grupos", duplicados.buscar(yo.getId()));
        return "contactos/duplicados";
    }

    @PostMapping("/fusionar")
    public String fusionar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam("principal") Long principal,
            @RequestParam(name = "ids", required = false) List<Long> ids,
            RedirectAttributes flash) {
        try {
            Contacto fusionado = duplicados.fusionar(yo.getId(), principal, ids == null ? List.of() : ids);
            flash.addFlashAttribute("msgExito", Mensajes.de("aviso.fusionados", fusionado.getNombre()));
        } catch (ReglaNegocioException e) {
            flash.addFlashAttribute("msgError", Mensajes.de(e));
        }
        return "redirect:/contactos/duplicados";
    }
}
