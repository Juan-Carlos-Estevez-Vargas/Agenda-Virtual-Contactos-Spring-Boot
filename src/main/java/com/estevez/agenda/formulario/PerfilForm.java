package com.estevez.agenda.formulario;

import com.estevez.agenda.dominio.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Datos del perfil que la persona puede cambiar. El usuario y el rol no. */
@Data
public class PerfilForm {

    @NotBlank(message = "{validacion.tuNombre}")
    @Size(max = 50, message = "{validacion.nombre50}")
    private String nombre;

    @NotBlank(message = "{validacion.tuApellido}")
    @Size(max = 50, message = "{validacion.apellido50}")
    private String apellido;

    @Pattern(regexp = Validaciones.TELEFONO, message = Validaciones.TELEFONO_MENSAJE)
    private String telefono;

    @NotBlank(message = "{validacion.tuCorreo}")
    @Email(message = "{validacion.correoInvalido}")
    @Size(max = 120, message = "{validacion.correo120}")
    private String email;

    public static PerfilForm desde(Usuario u) {
        PerfilForm f = new PerfilForm();
        f.setNombre(u.getNombre());
        f.setApellido(u.getApellido());
        f.setTelefono(u.getTelefono());
        f.setEmail(u.getEmail());
        return f;
    }
}
