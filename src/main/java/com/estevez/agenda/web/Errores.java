package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import org.springframework.validation.BindingResult;

/** Pasa los errores de negocio al formulario, junto al campo afectado (Thymeleaf los traduce). */
final class Errores {

    private Errores() {}

    static void aFormulario(ReglaNegocioException e, BindingResult resultado) {
        if (e.getCampo() != null && resultado.getTarget() != null) {
            resultado.rejectValue(e.getCampo(), e.getClave(), e.getArguments(), e.getClave());
        } else {
            resultado.reject(e.getClave(), e.getArguments(), e.getClave());
        }
    }
}
