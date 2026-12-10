package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Contacto;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Service;

/** Exporta los contactos de un usuario a CSV y a vCard 3.0. */
@Service
public class ExportacionService {

    /** Columnas del CSV, en el mismo orden que acepta la importación. */
    public static final List<String> COLUMNAS =
            List.of("nombre", "telefono", "email", "fecha_nacimiento", "direccion", "notas", "grupo", "favorito");

    private final ContactoService contactos;

    public ExportacionService(ContactoService contactos) {
        this.contactos = contactos;
    }

    public String csv(Long usuarioId) {
        StringBuilder sb = new StringBuilder("\uFEFF"); // BOM: Excel abre bien las tildes
        sb.append(Csv.linea(COLUMNAS.toArray(String[]::new)));
        for (Contacto c : contactos.todos(usuarioId)) {
            sb.append(Csv.linea(
                    c.getNombre(),
                    c.getTelefono(),
                    c.getEmail(),
                    c.getFechaNacimiento() == null
                            ? null
                            : c.getFechaNacimiento().toString(),
                    c.getDireccion(),
                    c.getNotas(),
                    c.getGrupo() == null ? null : c.getGrupo().getNombre(),
                    c.isFavorito() ? "si" : "no"));
        }
        return sb.toString();
    }

    public String vcard(Long usuarioId) {
        StringBuilder sb = new StringBuilder();
        for (Contacto c : contactos.todos(usuarioId)) {
            sb.append("BEGIN:VCARD\r\nVERSION:3.0\r\n");
            sb.append("FN:").append(escaparVcard(c.getNombre())).append("\r\n");
            sb.append("N:").append(escaparVcard(c.getNombre())).append(";;;;\r\n");
            agregar(sb, "TEL;TYPE=CELL", c.getTelefono());
            agregar(sb, "EMAIL;TYPE=INTERNET", c.getEmail());
            if (c.getFechaNacimiento() != null) {
                sb.append("BDAY:")
                        .append(c.getFechaNacimiento().format(DateTimeFormatter.ISO_LOCAL_DATE))
                        .append("\r\n");
            }
            if (c.getDireccion() != null) {
                sb.append("ADR;TYPE=HOME:;;")
                        .append(escaparVcard(c.getDireccion()))
                        .append(";;;;\r\n");
            }
            agregar(sb, "NOTE", c.getNotas());
            if (c.getGrupo() != null) {
                agregar(sb, "CATEGORIES", c.getGrupo().getNombre());
            }
            sb.append("END:VCARD\r\n");
        }
        return sb.toString();
    }

    private static void agregar(StringBuilder sb, String campo, String valor) {
        if (valor != null && !valor.isBlank()) {
            sb.append(campo).append(':').append(escaparVcard(valor)).append("\r\n");
        }
    }

    /** Escapa \ , ; y saltos de línea según RFC 2426. */
    static String escaparVcard(String valor) {
        return valor.replace("\\", "\\\\")
                .replace(",", "\\,")
                .replace(";", "\\;")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n");
    }
}
