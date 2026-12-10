package com.estevez.agenda.formulario;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CambioPasswordForm {

    @NotBlank(message = "Escribe tu contraseña actual.")
    private String actual;

    @NotBlank(message = "Escribe la contraseña nueva.")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
    private String nueva;

    @NotBlank(message = "Repite la contraseña nueva.")
    private String confirmar;

    @AssertTrue(message = "Las contraseñas nuevas no coinciden.")
    public boolean isConfirmada() {
        return nueva == null || nueva.equals(confirmar);
    }
}
