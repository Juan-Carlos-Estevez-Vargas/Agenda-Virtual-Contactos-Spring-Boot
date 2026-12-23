package com.estevez.agenda.web;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.DatoContacto;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.ContactoService;
import com.estevez.agenda.servicio.ContactoService.Filtro;
import com.estevez.agenda.servicio.ContactoService.Orden;
import com.estevez.agenda.servicio.ExportacionService;
import com.estevez.agenda.servicio.GrupoService;
import com.estevez.agenda.servicio.ImportacionService;
import com.estevez.agenda.servicio.Mensajes;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/** Listado, búsqueda, alta, edición, borrado, favoritos, exportación e importación. */
@Controller
@RequestMapping("/contactos")
public class ContactoController {

    private final ContactoService contactos;
    private final GrupoService grupos;
    private final ExportacionService exportacion;
    private final ImportacionService importacion;

    public ContactoController(
            ContactoService contactos,
            GrupoService grupos,
            ExportacionService exportacion,
            ImportacionService importacion) {
        this.contactos = contactos;
        this.grupos = grupos;
        this.exportacion = exportacion;
        this.importacion = importacion;
    }

    @GetMapping
    public String listar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "grupo", required = false) Long grupoId,
            @RequestParam(name = "favoritos", defaultValue = "false") boolean favoritos,
            @RequestParam(name = "orden", defaultValue = "nombre") String orden,
            @RequestParam(name = "page", defaultValue = "0") int pagina,
            Model model) {
        Orden ordenElegido = Orden.desde(orden);
        Page<Contacto> page = contactos.buscar(yo.getId(), new Filtro(q, grupoId, favoritos, ordenElegido), pagina);

        String urlBase = UriComponentsBuilder.fromPath("/contactos")
                .queryParamIfPresent("q", Optional.ofNullable(q).filter(s -> !s.isBlank()))
                .queryParamIfPresent("grupo", Optional.ofNullable(grupoId))
                .queryParamIfPresent("favoritos", favoritos ? Optional.of(true) : Optional.empty())
                .queryParam("orden", ordenElegido.name().toLowerCase(Locale.ROOT))
                .build()
                .encode()
                .toUriString();

        model.addAttribute("contactos", page);
        model.addAttribute("urlBase", urlBase);
        model.addAttribute("q", q);
        model.addAttribute("grupoId", grupoId);
        model.addAttribute("favoritos", favoritos);
        model.addAttribute("orden", ordenElegido.name().toLowerCase(Locale.ROOT));
        model.addAttribute("grupos", grupos.listar(yo.getId()));
        model.addAttribute("enPapelera", contactos.contarPapelera(yo.getId()));
        if (grupoId != null) {
            model.addAttribute("grupoActual", grupos.buscar(yo.getId(), grupoId));
        }
        return "contactos/lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam(name = "grupo", required = false) Long grupoId,
            Model model) {
        ContactoForm form = new ContactoForm();
        form.setGrupoId(grupoId);
        model.addAttribute("contacto", form);
        return formulario(yo, model, null);
    }

    @PostMapping
    public String crear(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @Valid @ModelAttribute("contacto") ContactoForm form,
            BindingResult resultado,
            Model model,
            RedirectAttributes flash) {
        if (resultado.hasErrors()) {
            return formulario(yo, model, null);
        }
        try {
            Contacto nuevo = contactos.crear(yo.getId(), form);
            flash.addFlashAttribute("msgExito", Mensajes.de("aviso.contactoGuardado"));
            return "redirect:/contactos/" + nuevo.getId();
        } catch (ReglaNegocioException e) {
            Errores.aFormulario(e, resultado);
            return formulario(yo, model, null);
        }
    }

    @GetMapping("/{id}")
    public String ver(@AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id, Model model) {
        model.addAttribute("contacto", contactos.buscar(yo.getId(), id));
        return "contactos/detalle";
    }

    @GetMapping("/{id}/editar")
    public String editar(@AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id, Model model) {
        model.addAttribute("contacto", ContactoForm.desde(contactos.buscar(yo.getId(), id)));
        return formulario(yo, model, id);
    }

    @PostMapping("/{id}")
    public String actualizar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @PathVariable Long id,
            @Valid @ModelAttribute("contacto") ContactoForm form,
            BindingResult resultado,
            Model model,
            RedirectAttributes flash) {
        if (resultado.hasErrors()) {
            return formulario(yo, model, id);
        }
        contactos.actualizar(yo.getId(), id, form);
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.contactoActualizado"));
        return "redirect:/contactos/" + id;
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(
            @AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id, RedirectAttributes flash) {
        Contacto enviado = contactos.eliminar(yo.getId(), id);
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.enviadoPapelera", enviado.getNombre()));
        flash.addFlashAttribute("deshacerId", enviado.getId());
        return "redirect:/contactos";
    }

    @GetMapping("/papelera")
    public String papelera(@AuthenticationPrincipal UsuarioAutenticado yo, Model model) {
        model.addAttribute("contactos", contactos.papelera(yo.getId()));
        model.addAttribute("dias", ContactoService.DIAS_PAPELERA);
        return "contactos/papelera";
    }

    @PostMapping("/papelera/{id}/restaurar")
    public String restaurar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @PathVariable Long id,
            @RequestParam(name = "volver", required = false) String volver,
            RedirectAttributes flash) {
        contactos.restaurar(yo.getId(), id);
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.contactoRecuperado"));
        return "redirect:" + volverSeguro(volver, "/contactos/" + id);
    }

    @PostMapping("/papelera/{id}/eliminar")
    public String borrarDefinitivo(
            @AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id, RedirectAttributes flash) {
        contactos.borrarDefinitivo(yo.getId(), id);
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.contactoBorrado"));
        return "redirect:/contactos/papelera";
    }

    @PostMapping("/papelera/vaciar")
    public String vaciarPapelera(@AuthenticationPrincipal UsuarioAutenticado yo, RedirectAttributes flash) {
        int borrados = contactos.vaciarPapelera(yo.getId());
        flash.addFlashAttribute(
                "msgExito",
                borrados == 0 ? Mensajes.de("aviso.papeleraYaVacia") : Mensajes.de("aviso.papeleraVaciada", borrados));
        return "redirect:/contactos/papelera";
    }

    @PostMapping("/{id}/favorito")
    public String favorito(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @PathVariable Long id,
            @RequestParam(name = "volver", required = false) String volver,
            RedirectAttributes flash) {
        boolean ahora = contactos.alternarFavorito(yo.getId(), id);
        flash.addFlashAttribute(
                "msgExito", ahora ? Mensajes.de("aviso.favoritoAgregado") : Mensajes.de("aviso.favoritoQuitado"));
        return "redirect:" + volverSeguro(volver, "/contactos/" + id);
    }

    @GetMapping("/exportar.csv")
    public ResponseEntity<byte[]> exportarCsv(@AuthenticationPrincipal UsuarioAutenticado yo) {
        return descarga(
                exportacion.csv(yo.getId()), "contactos.csv", new MediaType("text", "csv", StandardCharsets.UTF_8));
    }

    @GetMapping("/exportar.vcf")
    public ResponseEntity<byte[]> exportarVcard(@AuthenticationPrincipal UsuarioAutenticado yo) {
        return descarga(
                exportacion.vcard(yo.getId()), "contactos.vcf", new MediaType("text", "vcard", StandardCharsets.UTF_8));
    }

    @GetMapping("/importar")
    public String importarFormulario() {
        return "contactos/importar";
    }

    @PostMapping("/importar")
    public String importar(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @RequestParam("archivo") MultipartFile archivo,
            @RequestParam(name = "omitirRepetidos", defaultValue = "false") boolean omitirRepetidos,
            Model model,
            RedirectAttributes flash)
            throws IOException {
        String original = archivo.getOriginalFilename();
        String nombre = original == null ? "" : original.toLowerCase(Locale.ROOT);
        boolean esVcard = nombre.endsWith(".vcf") || nombre.endsWith(".vcard");
        if (archivo.isEmpty() || !(esVcard || nombre.endsWith(".csv"))) {
            flash.addFlashAttribute("msgError", Mensajes.de("aviso.elegirArchivo"));
            return "redirect:/contactos/importar";
        }
        String texto;
        try {
            texto = StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(archivo.getBytes()))
                    .toString();
        } catch (CharacterCodingException e) {
            flash.addFlashAttribute("msgError", Mensajes.de("aviso.archivoUtf8"));
            return "redirect:/contactos/importar";
        }
        try {
            model.addAttribute(
                    "resultado",
                    esVcard
                            ? importacion.importarVcard(yo.getId(), texto, omitirRepetidos)
                            : importacion.importarCsv(yo.getId(), texto, omitirRepetidos));
        } catch (ReglaNegocioException e) {
            model.addAttribute("msgError", Mensajes.de(e));
        }
        return "contactos/importar";
    }

    private String formulario(UsuarioAutenticado yo, Model model, Long id) {
        if (model.getAttribute("contacto") instanceof ContactoForm form) {
            form.conEspaciosVacios();
        }
        model.addAttribute("grupos", grupos.listar(yo.getId()));
        model.addAttribute("etiquetas", DatoContacto.ETIQUETAS);
        model.addAttribute("contactoId", id);
        return "contactos/formulario";
    }

    private static ResponseEntity<byte[]> descarga(String contenido, String archivo, MediaType tipo) {
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(archivo)
                                .build()
                                .toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(tipo)
                .body(contenido.getBytes(StandardCharsets.UTF_8));
    }

    /** Solo rutas internas: evita redirecciones abiertas a otros sitios. */
    static String volverSeguro(String volver, String porDefecto) {
        if (volver != null && volver.startsWith("/") && !volver.startsWith("//") && !volver.contains("\\")) {
            return volver;
        }
        return porDefecto;
    }
}
