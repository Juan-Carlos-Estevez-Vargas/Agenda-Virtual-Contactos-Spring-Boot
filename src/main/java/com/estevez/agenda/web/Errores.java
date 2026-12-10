package com.estevez.agenda.web;

import com.estevez.agenda.dominio.ReglaNegocioException;
import org.springframework.validation.BindingResult;

/** Pasa los errores de negocio al formulario, junto al campo afectado. */
final class Errores {

    private Errores() {}

    static void aFormulario(ReglaNegocioException e, BindingResult resultado) {
        if (e.getCampo() != null && resultado.getTarget() != null) {
            resultado.rejectValue(e.getCampo(), "regla", e.getMessage());
        } else {
            resultado.reject("regla", e.getMessage());
        }
    }
}
