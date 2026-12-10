package com.estevez.agenda.formulario;

import com.estevez.agenda.dominio.Contacto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Datos editables de un contacto. No incluye id, dueño ni fechas de
 * auditoría: así nadie puede cambiarlos desde el formulario.
 */
@Data
public class ContactoForm {

    @NotBlank(message = "Escribe el nombre del contacto.")
    @Size(max = 80, message = "El nombre puede tener hasta 80 caracteres.")
    private String nombre;

    @Pattern(regexp = Validaciones.TELEFONO, message = Validaciones.TELEFONO_MENSAJE)
    private String telefono;

    @Email(message = "El correo no es válido.")
    @Size(max = 120, message = "El correo puede tener hasta 120 caracteres.")
    private String email;

    @PastOrPresent(message = "La fecha de nacimiento no puede estar en el futuro.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaNacimiento;

    @Size(max = 150, message = "La dirección puede tener hasta 150 caracteres.")
    private String direccion;

    @Size(max = 500, message = "Las notas pueden tener hasta 500 caracteres.")
    private String notas;

    private Long grupoId;

    private boolean favorito;

    public static ContactoForm desde(Contacto c) {
        ContactoForm f = new ContactoForm();
        f.setNombre(c.getNombre());
        f.setTelefono(c.getTelefono());
        f.setEmail(c.getEmail());
        f.setFechaNacimiento(c.getFechaNacimiento());
        f.setDireccion(c.getDireccion());
        f.setNotas(c.getNotas());
        f.setGrupoId(c.getGrupo() == null ? null : c.getGrupo().getId());
        f.setFavorito(c.isFavorito());
        return f;
    }
}
