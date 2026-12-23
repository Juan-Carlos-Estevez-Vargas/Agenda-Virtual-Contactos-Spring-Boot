package com.estevez.agenda.formulario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class GrupoForm {

    @NotBlank(message = "{validacion.grupoNombre}")
    @Size(max = 40, message = "{validacion.nombre40}")
    private String nombre;
}
