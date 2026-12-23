package com.estevez.agenda.formulario;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.DatoContacto;
import com.estevez.agenda.dominio.Grupo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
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

    /** Grupos del contacto (puede estar en varios). */
    private List<Long> grupoIds = new ArrayList<>();

    @Valid
    @Size(max = MAX_ADICIONALES, message = "Puedes guardar hasta 5 teléfonos adicionales.")
    private List<TelefonoForm> otrosTelefonos = new ArrayList<>();

    @Valid
    @Size(max = MAX_ADICIONALES, message = "Puedes guardar hasta 5 correos adicionales.")
    private List<CorreoForm> otrosCorreos = new ArrayList<>();

    private boolean favorito;

    public static final int MAX_ADICIONALES = 5;

    /** Agrega un grupo (atajo para "nuevo contacto en este grupo" y el parámetro {@code grupoId}). */
    public void setGrupoId(Long grupoId) {
        if (grupoId != null && !grupoIds.contains(grupoId)) {
            grupoIds.add(grupoId);
        }
    }

    /** Teléfono adicional; los vacíos se ignoran al guardar. */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TelefonoForm {

        @Pattern(regexp = Validaciones.TELEFONO, message = Validaciones.TELEFONO_MENSAJE)
        private String valor;

        private String etiqueta = DatoContacto.OTRO;
    }

    /** Correo adicional; los vacíos se ignoran al guardar. */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CorreoForm {

        @Email(message = "El correo adicional no es válido.")
        @Size(max = 120, message = "El correo puede tener hasta 120 caracteres.")
        private String valor;

        private String etiqueta = DatoContacto.OTRO;
    }

    /** Deja un espacio vacío para agregar otro teléfono y otro correo en el formulario. */
    public ContactoForm conEspaciosVacios() {
        otrosTelefonos.removeIf(
                t -> t == null || t.getValor() == null || t.getValor().isBlank());
        otrosCorreos.removeIf(
                c -> c == null || c.getValor() == null || c.getValor().isBlank());
        if (otrosTelefonos.size() < MAX_ADICIONALES) {
            otrosTelefonos.add(new TelefonoForm(null, DatoContacto.ETIQUETAS.getFirst()));
        }
        if (otrosCorreos.size() < MAX_ADICIONALES) {
            otrosCorreos.add(new CorreoForm(null, "Trabajo"));
        }
        return this;
    }

    public static ContactoForm desde(Contacto c) {
        ContactoForm f = new ContactoForm();
        f.setNombre(c.getNombre());
        f.setTelefono(c.getTelefono());
        f.setEmail(c.getEmail());
        f.setFechaNacimiento(c.getFechaNacimiento());
        f.setDireccion(c.getDireccion());
        f.setNotas(c.getNotas());
        f.setGrupoIds(new ArrayList<>(c.getGrupos().stream().map(Grupo::getId).toList()));
        f.setOtrosTelefonos(new ArrayList<>(c.getOtrosTelefonos().stream()
                .map(d -> new TelefonoForm(d.getValor(), d.getEtiqueta()))
                .toList()));
        f.setOtrosCorreos(new ArrayList<>(c.getOtrosCorreos().stream()
                .map(d -> new CorreoForm(d.getValor(), d.getEtiqueta()))
                .toList()));
        f.setFavorito(c.isFavorito());
        return f;
    }
}
