package com.estevez.agenda.formulario;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Contraseña nueva desde el enlace de recuperación. */
@Data
public class RestablecerPasswordForm {

    @NotBlank(message = "Escribe la contraseña nueva.")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
    private String nueva;

    @NotBlank(message = "Repite la contraseña nueva.")
    private String confirmar;

    @AssertTrue(message = "Las contraseñas no coinciden.")
    public boolean isConfirmada() {
        return nueva == null || nueva.equals(confirmar);
    }
}
