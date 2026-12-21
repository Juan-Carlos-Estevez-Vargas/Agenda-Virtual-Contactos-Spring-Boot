package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.Grupo;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.formulario.ContactoForm;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

/**
 * Importa contactos desde un CSV con las columnas de {@link
 * ExportacionService#COLUMNAS} o desde un vCard (.vcf) exportado del celular.
 * Valida contacto por contacto con las mismas reglas del formulario: los
 * buenos se guardan y los malos se informan. Si se pide, omite los que ya
 * están en la agenda (mismo nombre y mismo teléfono o correo).
 */
@Service
public class ImportacionService {

    public static final int MAX_FILAS = 1_000;
    static final int MAX_ERRORES_MOSTRADOS = 20;

    private final ContactoService contactos;
    private final GrupoService grupos;
    private final Validator validator;

    public ImportacionService(ContactoService contactos, GrupoService grupos, Validator validator) {
        this.contactos = contactos;
        this.grupos = grupos;
        this.validator = validator;
    }

    /** Resultado: cuántos se importaron, cuántos se omitieron por repetidos y los errores. */
    public record Resultado(int importados, int omitidos, int conError, List<String> errores) {

        public Resultado(int importados, int conError, List<String> errores) {
            this(importados, 0, conError, errores);
        }
    }

    /** Un contacto por importar: cómo nombrarlo en los errores, sus datos y su grupo. */
    private record Entrada(String etiqueta, Supplier<ContactoForm> formulario, String grupo) {}

    /** CSV sin omitir repetidos (como antes). */
    public Resultado importar(Long usuarioId, String texto) {
        return importarCsv(usuarioId, texto, false);
    }

    public Resultado importarCsv(Long usuarioId, String texto, boolean omitirRepetidos) {
        List<List<String>> filas;
        try {
            filas = Csv.leer(texto);
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("archivo", e.getMessage());
        }
        if (filas.isEmpty()) {
            throw new ReglaNegocioException("archivo", "El archivo está vacío.");
        }
        Map<String, Integer> columnas = columnas(filas.get(0));
        if (!columnas.containsKey("nombre")) {
            throw new ReglaNegocioException(
                    "archivo", "La primera fila debe tener los títulos de las columnas, al menos «nombre».");
        }
        if (filas.size() - 1 > MAX_FILAS) {
            throw new ReglaNegocioException("archivo", "Puedes importar hasta " + MAX_FILAS + " contactos a la vez.");
        }
        List<Entrada> entradas = new ArrayList<>();
        for (int i = 1; i < filas.size(); i++) {
            List<String> fila = filas.get(i);
            entradas.add(new Entrada(
                    "Línea " + (i + 1),
                    () -> aFormulario(fila, columnas),
                    Texto.limpiar(valor(fila, columnas, "grupo"))));
        }
        return procesar(usuarioId, entradas, omitirRepetidos);
    }

    public Resultado importarVcard(Long usuarioId, String texto, boolean omitirRepetidos) {
        List<Vcard.Tarjeta> tarjetas = Vcard.leer(texto);
        if (tarjetas.isEmpty()) {
            throw new ReglaNegocioException("archivo", "No encontramos contactos en el archivo .vcf.");
        }
        if (tarjetas.size() > MAX_FILAS) {
            throw new ReglaNegocioException("archivo", "Puedes importar hasta " + MAX_FILAS + " contactos a la vez.");
        }
        List<Entrada> entradas = new ArrayList<>();
        for (int i = 0; i < tarjetas.size(); i++) {
            Vcard.Tarjeta t = tarjetas.get(i);
            String etiqueta = "Contacto " + (i + 1) + (t.nombre() == null ? "" : " (" + t.nombre() + ")");
            entradas.add(new Entrada(etiqueta, () -> aFormulario(t), t.categoria()));
        }
        return procesar(usuarioId, entradas, omitirRepetidos);
    }

    /**
     * Sin transacción propia a propósito: cada contacto se guarda en la suya,
     * así uno con error no deshace los demás.
     */
    private Resultado procesar(Long usuarioId, List<Entrada> entradas, boolean omitirRepetidos) {
        Indice existentes = omitirRepetidos ? new Indice(contactos.todos(usuarioId)) : null;
        Map<String, Grupo> cacheGrupos = new HashMap<>();
        List<String> errores = new ArrayList<>();
        int importados = 0;
        int omitidos = 0;
        int conError = 0;
        for (Entrada entrada : entradas) {
            try {
                ContactoForm form = entrada.formulario().get();
                Set<ConstraintViolation<ContactoForm>> violaciones = validator.validate(form);
                if (!violaciones.isEmpty()) {
                    conError++;
                    String mensaje = violaciones.stream()
                            .map(ConstraintViolation::getMessage)
                            .sorted(Comparator.naturalOrder())
                            .findFirst()
                            .orElse("Datos inválidos.");
                    anotar(errores, entrada.etiqueta(), mensaje);
                    continue;
                }
                if (existentes != null && existentes.contiene(form)) {
                    omitidos++;
                    continue;
                }
                String grupo = entrada.grupo();
                if (grupo != null) {
                    Grupo g = cacheGrupos.computeIfAbsent(
                            grupo.toLowerCase(Locale.ROOT), k -> grupos.buscarOCrear(usuarioId, grupo));
                    form.setGrupoId(g.getId());
                }
                contactos.crear(usuarioId, form);
                if (existentes != null) {
                    existentes.agregar(form.getNombre(), form.getTelefono(), form.getEmail());
                }
                importados++;
            } catch (ReglaNegocioException | DateTimeParseException e) {
                conError++;
                anotar(
                        errores,
                        entrada.etiqueta(),
                        e instanceof DateTimeParseException ? "Fecha inválida (usa AAAA-MM-DD)." : e.getMessage());
            }
        }
        return new Resultado(importados, omitidos, conError, errores);
    }

    /**
     * Contactos ya guardados, por clave. Uno nuevo es repetido si tiene el
     * mismo nombre y además el mismo teléfono o correo; si no trae ni
     * teléfono ni correo, basta el nombre.
     */
    private static final class Indice {

        private final Set<String> nombres = new HashSet<>();
        private final Set<String> claves = new HashSet<>();

        Indice(List<Contacto> todos) {
            todos.forEach(c -> agregar(c.getNombre(), c.getTelefono(), c.getEmail()));
        }

        void agregar(String nombre, String telefono, String email) {
            String n = Claves.nombre(nombre);
            nombres.add(n);
            String t = Claves.telefono(telefono);
            String e = Claves.email(email);
            if (t != null) {
                claves.add(n + "|t|" + t);
            }
            if (e != null) {
                claves.add(n + "|e|" + e);
            }
        }

        boolean contiene(ContactoForm form) {
            String n = Claves.nombre(form.getNombre());
            String t = Claves.telefono(form.getTelefono());
            String e = Claves.email(form.getEmail());
            if (t == null && e == null) {
                return nombres.contains(n);
            }
            return (t != null && claves.contains(n + "|t|" + t)) || (e != null && claves.contains(n + "|e|" + e));
        }
    }

    private static void anotar(List<String> errores, String etiqueta, String mensaje) {
        if (errores.size() < MAX_ERRORES_MOSTRADOS) {
            errores.add(etiqueta + ": " + mensaje);
        }
    }

    private static Map<String, Integer> columnas(List<String> encabezado) {
        Map<String, Integer> columnas = new HashMap<>();
        for (int i = 0; i < encabezado.size(); i++) {
            columnas.putIfAbsent(encabezado.get(i).strip().toLowerCase(Locale.ROOT), i);
        }
        return columnas;
    }

    private static String valor(List<String> fila, Map<String, Integer> columnas, String nombre) {
        Integer i = columnas.get(nombre);
        if (i == null || i >= fila.size()) {
            return null;
        }
        String v = fila.get(i);
        // Quita la comilla que agrega la exportación contra fórmulas.
        return v.startsWith("'") ? v.substring(1) : v;
    }

    private static ContactoForm aFormulario(List<String> fila, Map<String, Integer> columnas) {
        ContactoForm form = new ContactoForm();
        form.setNombre(Texto.limpiar(valor(fila, columnas, "nombre")));
        form.setTelefono(Texto.limpiar(valor(fila, columnas, "telefono")));
        form.setEmail(Texto.limpiar(valor(fila, columnas, "email")));
        String fecha = Texto.limpiar(valor(fila, columnas, "fecha_nacimiento"));
        form.setFechaNacimiento(fecha == null ? null : LocalDate.parse(fecha));
        form.setDireccion(Texto.limpiar(valor(fila, columnas, "direccion")));
        form.setNotas(Texto.limpiar(valor(fila, columnas, "notas")));
        String favorito = Texto.limpiar(valor(fila, columnas, "favorito"));
        form.setFavorito(
                favorito != null && Set.of("si", "sí", "true", "1", "x").contains(favorito.toLowerCase(Locale.ROOT)));
        return form;
    }

    private static ContactoForm aFormulario(Vcard.Tarjeta t) {
        ContactoForm form = new ContactoForm();
        form.setNombre(t.nombre());
        form.setTelefono(t.telefono());
        form.setEmail(t.email());
        form.setFechaNacimiento(t.cumpleanos() == null ? null : LocalDate.parse(t.cumpleanos()));
        // Recorta lo que no cabe en vez de rechazar el contacto entero.
        form.setDireccion(recortar(t.direccion(), 150));
        form.setNotas(recortar(t.notas(), 500));
        return form;
    }

    private static String recortar(String valor, int max) {
        return valor == null || valor.length() <= max ? valor : valor.substring(0, max);
    }
}
