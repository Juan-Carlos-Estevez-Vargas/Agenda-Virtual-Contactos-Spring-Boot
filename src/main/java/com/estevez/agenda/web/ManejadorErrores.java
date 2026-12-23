package com.estevez.agenda.web;

import com.estevez.agenda.servicio.Mensajes;
import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Errores que se muestran como mensaje y no como página de error. Los demás
 * los atiende la página {@code error.html} de Spring Boot, sin trazas.
 */
@ControllerAdvice
public class ManejadorErrores {

    private static final Pattern RUTA_FOTO = Pattern.compile("^/contactos/(\\d{1,18})/foto$");

    /** Archivo de más de 1 MB: vuelve a la página desde la que se subió. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String archivoMuyGrande(HttpServletRequest request, RedirectAttributes flash) {
        flash.addFlashAttribute("msgError", Mensajes.de("aviso.archivoGrande"));
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        Matcher foto = RUTA_FOTO.matcher(ruta);
        return foto.matches() ? "redirect:/contactos/" + foto.group(1) : "redirect:/contactos/importar";
    }
}
