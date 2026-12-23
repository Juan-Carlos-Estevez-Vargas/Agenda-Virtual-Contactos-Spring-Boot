package com.estevez.agenda.web.api;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.ContactoService;
import com.estevez.agenda.servicio.ContactoService.Filtro;
import com.estevez.agenda.servicio.ContactoService.Orden;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API REST de contactos. Cada operación filtra por el dueño de la clave:
 * un contacto de otra cuenta responde 404, igual que uno que no existe.
 */
@RestController
@RequestMapping("/api/v1/contactos")
public class ContactoApiController {

    private final ContactoService contactos;

    public ContactoApiController(ContactoService contactos) {
        this.contactos = contactos;
    }

    @GetMapping
    public PaginaJson<ContactoJson> listar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(name = "q", required = false) String busqueda,
            @RequestParam(name = "grupo", required = false) Long grupoId,
            @RequestParam(name = "favoritos", defaultValue = "false") boolean favoritos,
            @RequestParam(name = "orden", required = false) String orden,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamano", defaultValue = "20") int tamano) {
        Filtro filtro = new Filtro(busqueda, grupoId, favoritos, Orden.desde(orden));
        return PaginaJson.desde(contactos.buscar(yo.getId(), filtro, pagina, tamano), ContactoJson::desde);
    }

    @GetMapping("/{id}")
    public ContactoJson ver(@AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id) {
        return ContactoJson.desde(contactos.buscarCompleto(yo.getId(), id));
    }

    @PostMapping
    public ResponseEntity<ContactoJson> crear(
            @AuthenticationPrincipal UsuarioAutenticado yo, @Valid @RequestBody ContactoForm form) {
        Contacto nuevo = contactos.crear(yo.getId(), form);
        return ResponseEntity.created(URI.create("/api/v1/contactos/" + nuevo.getId()))
                .body(ContactoJson.desde(contactos.buscarCompleto(yo.getId(), nuevo.getId())));
    }

    /** Reemplaza el contacto entero: los campos que no se mandan quedan vacíos. */
    @PutMapping("/{id}")
    public ContactoJson actualizar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @PathVariable Long id,
            @Valid @RequestBody ContactoForm form) {
        contactos.actualizar(yo.getId(), id, form);
        return ContactoJson.desde(contactos.buscarCompleto(yo.getId(), id));
    }

    /** Lo manda a la papelera, como en la web: se puede recuperar durante 30 días. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id) {
        contactos.eliminar(yo.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
