package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.seguridad.UsuarioAutenticado;
import com.estevez.agenda.servicio.FotoService;
import com.estevez.agenda.servicio.Mensajes;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Foto de un contacto: verla, subirla y quitarla. Solo el dueño del contacto. */
@Controller
@RequestMapping("/contactos/{id}/foto")
public class FotoController {

    private final FotoService fotos;

    public FotoController(FotoService fotos) {
        this.fotos = fotos;
    }

    @GetMapping
    public ResponseEntity<byte[]> ver(
            @AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id, WebRequest request) {
        byte[] foto = fotos.obtener(yo.getId(), id);
        String etag = etag(foto);
        // Privada y revalidada: ningún proxy la guarda y, si no cambió, el navegador recibe un 304.
        if (request.checkNotModified(etag)) {
            return null;
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noCache().cachePrivate())
                .eTag(etag)
                .body(foto);
    }

    private static String etag(byte[] contenido) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(contenido);
            return "\"" + HexFormat.of().formatHex(hash, 0, 16) + "\"";
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @PostMapping
    public String subir(
            @AuthenticationPrincipal UsuarioAutenticado yo,
            @PathVariable Long id,
            @RequestParam("foto") MultipartFile archivo,
            RedirectAttributes flash)
            throws IOException {
        if (archivo.isEmpty()) {
            flash.addFlashAttribute("msgError", Mensajes.de("aviso.elegirFoto"));
        } else {
            try {
                fotos.guardar(yo.getId(), id, archivo.getBytes());
                flash.addFlashAttribute("msgExito", Mensajes.de("aviso.fotoGuardada"));
            } catch (ReglaNegocioException e) {
                flash.addFlashAttribute("msgError", Mensajes.de(e));
            }
        }
        return "redirect:/contactos/" + id;
    }

    @PostMapping("/eliminar")
    public String eliminar(
            @AuthenticationPrincipal UsuarioAutenticado yo, @PathVariable Long id, RedirectAttributes flash) {
        fotos.borrar(yo.getId(), id);
        flash.addFlashAttribute("msgExito", Mensajes.de("aviso.fotoQuitada"));
        return "redirect:/contactos/" + id;
    }
}
