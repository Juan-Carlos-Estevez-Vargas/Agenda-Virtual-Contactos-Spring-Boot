package com.estevez.agenda.formulario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class GrupoForm {

    @NotBlank(message = "Escribe el nombre del grupo.")
    @Size(max = 40, message = "El nombre puede tener hasta 40 caracteres.")
    private String nombre;
}
