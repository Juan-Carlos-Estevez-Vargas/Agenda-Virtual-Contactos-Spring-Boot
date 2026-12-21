package com.estevez.agenda.web.api;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.DatoContacto;
import com.estevez.agenda.dominio.Grupo;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Contacto tal como lo devuelve la API. */
public record ContactoJson(
        Long id,
        String nombre,
        String telefono,
        String email,
        LocalDate fechaNacimiento,
        String direccion,
        String notas,
        boolean favorito,
        boolean conFoto,
        List<GrupoJson> grupos,
        List<Dato> otrosTelefonos,
        List<Dato> otrosCorreos,
        LocalDateTime creadoEn,
        LocalDateTime actualizadoEn) {

    /** Teléfono o correo adicional con su etiqueta. */
    public record Dato(String valor, String etiqueta) {
        static Dato desde(DatoContacto d) {
            return new Dato(d.getValor(), d.getEtiqueta());
        }
    }

    /** Grupo resumido (sin el total de contactos). */
    public record GrupoJson(Long id, String nombre) {
        static GrupoJson desde(Grupo g) {
            return new GrupoJson(g.getId(), g.getNombre());
        }
    }

    public static ContactoJson desde(Contacto c) {
        return new ContactoJson(
                c.getId(),
                c.getNombre(),
                c.getTelefono(),
                c.getEmail(),
                c.getFechaNacimiento(),
                c.getDireccion(),
                c.getNotas(),
                c.isFavorito(),
                c.isConFoto(),
                c.getGrupos().stream().map(GrupoJson::desde).toList(),
                c.getOtrosTelefonos().stream().map(Dato::desde).toList(),
                c.getOtrosCorreos().stream().map(Dato::desde).toList(),
                c.getCreadoEn(),
                c.getActualizadoEn());
    }
}
