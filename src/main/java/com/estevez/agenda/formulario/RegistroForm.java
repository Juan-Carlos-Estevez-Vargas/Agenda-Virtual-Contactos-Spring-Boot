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

    @NotBlank(message = "{validacion.tuNombre}")
    @Size(max = 50, message = "{validacion.nombre50}")
    private String nombre;

    @NotBlank(message = "{validacion.tuApellido}")
    @Size(max = 50, message = "{validacion.apellido50}")
    private String apellido;

    @Pattern(regexp = Validaciones.TELEFONO, message = Validaciones.TELEFONO_MENSAJE)
    private String telefono;

    @NotBlank(message = "{validacion.usuario}")
    @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$", message = "{validacion.usuarioFormato}")
    private String username;

    @NotBlank(message = "{validacion.tuCorreo}")
    @Email(message = "{validacion.correoInvalido}")
    @Size(max = 120, message = "{validacion.correo120}")
    private String email;

    @NotBlank(message = "{validacion.password}")
    @Size(min = 8, max = 72, message = "{validacion.passwordLargo}")
    private String password;

    @NotBlank(message = "{validacion.repite}")
    private String confirmarPassword;

    @AssertTrue(message = "{validacion.aceptarTerminos}")
    private boolean aceptaTerminos;

    @AssertTrue(message = "{validacion.noCoinciden}")
    public boolean isPasswordConfirmada() {
        return password == null || password.equals(confirmarPassword);
    }
}
