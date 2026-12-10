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

    @NotBlank(message = "Escribe tu nombre.")
    @Size(max = 50, message = "El nombre puede tener hasta 50 caracteres.")
    private String nombre;

    @NotBlank(message = "Escribe tu apellido.")
    @Size(max = 50, message = "El apellido puede tener hasta 50 caracteres.")
    private String apellido;

    @Pattern(regexp = Validaciones.TELEFONO, message = Validaciones.TELEFONO_MENSAJE)
    private String telefono;

    @NotBlank(message = "Escribe tu correo.")
    @Email(message = "El correo no es válido.")
    @Size(max = 120, message = "El correo puede tener hasta 120 caracteres.")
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
