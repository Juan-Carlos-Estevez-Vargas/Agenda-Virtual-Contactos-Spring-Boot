package com.estevez.agenda.web;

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

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String archivoMuyGrande(RedirectAttributes flash) {
        flash.addFlashAttribute("msgError", "El archivo pasa de 1 MB.");
        return "redirect:/contactos/importar";
    }
}
