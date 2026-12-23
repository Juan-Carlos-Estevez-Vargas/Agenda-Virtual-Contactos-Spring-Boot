package com.estevez.agenda.formulario;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CambioPasswordForm {

    @NotBlank(message = "{validacion.passwordActual}")
    private String actual;

    @NotBlank(message = "{validacion.passwordNueva}")
    @Size(min = 8, max = 72, message = "{validacion.passwordLargo}")
    private String nueva;

    @NotBlank(message = "{validacion.repiteNueva}")
    private String confirmar;

    @AssertTrue(message = "{validacion.nuevasNoCoinciden}")
    public boolean isConfirmada() {
        return nueva == null || nueva.equals(confirmar);
    }
}
