package com.estevez.agenda.formulario;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Datos del formulario de registro. Rol, fechas e id los pone el servidor. */
@Data
public class RegistroForm {

    @NotBlank(message = "Escribe tu nombre.")
    @Size(max = 50, message = "El nombre puede tener hasta 50 caracteres.")
    private String nombre;

    @NotBlank(message = "Escribe tu apellido.")
    @Size(max = 50, message = "El apellido puede tener hasta 50 caracteres.")
    private String apellido;

    @Pattern(regexp = Validaciones.TELEFONO, message = Validaciones.TELEFONO_MENSAJE)
    private String telefono;

    @NotBlank(message = "Elige un nombre de usuario.")
    @Pattern(
            regexp = "^[A-Za-z0-9._-]{3,50}$",
            message = "Usa de 3 a 50 letras sin tilde, números, punto, guion o guion bajo.")
    private String username;

    @NotBlank(message = "Escribe tu correo.")
    @Email(message = "El correo no es válido.")
    @Size(max = 120, message = "El correo puede tener hasta 120 caracteres.")
    private String email;

    @NotBlank(message = "Escribe una contraseña.")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
    private String password;

    @NotBlank(message = "Repite la contraseña.")
    private String confirmarPassword;

    @AssertTrue(message = "Debes aceptar la política de privacidad y los términos.")
    private boolean aceptaTerminos;

    @AssertTrue(message = "Las contraseñas no coinciden.")
    public boolean isPasswordConfirmada() {
        return password == null || password.equals(confirmarPassword);
    }
}
