package com.estevez.agenda.web.api;

import com.estevez.agenda.dominio.Grupo;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.GrupoService;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API REST de grupos: listar con el total de contactos y crear. */
@RestController
@RequestMapping("/api/v1/grupos")
public class GrupoApiController {

    private final GrupoService grupos;

    public GrupoApiController(GrupoService grupos) {
        this.grupos = grupos;
    }

    public record GrupoConTotalJson(Long id, String nombre, long contactos) {}

    public record NuevoGrupo(String nombre) {}

    @GetMapping
    public List<GrupoConTotalJson> listar(@AuthenticationPrincipal UsuarioAutenticado yo) {
        return grupos.resumen(yo.getId()).stream()
                .map(g ->
                        new GrupoConTotalJson(g.getGrupo().getId(), g.getGrupo().getNombre(), g.getTotal()))
                .toList();
    }

    @PostMapping
    public ResponseEntity<ContactoJson.GrupoJson> crear(
            @AuthenticationPrincipal UsuarioAutenticado yo, @RequestBody NuevoGrupo nuevo) {
        Grupo grupo = grupos.crear(yo.getId(), nuevo.nombre());
        return ResponseEntity.created(URI.create("/api/v1/grupos/" + grupo.getId()))
                .body(new ContactoJson.GrupoJson(grupo.getId(), grupo.getNombre()));
    }
}
