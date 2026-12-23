package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.DatoContacto;
import com.estevez.agenda.dominio.Grupo;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.formulario.ContactoForm;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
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
    private final Mensajes mensajes;

    public ImportacionService(ContactoService contactos, GrupoService grupos, Validator validator, Mensajes mensajes) {
        this.contactos = contactos;
        this.grupos = grupos;
        this.validator = validator;
        this.mensajes = mensajes;
    }

    /** Resultado: cuántos se importaron, cuántos se omitieron por repetidos y los errores. */
    public record Resultado(int importados, int omitidos, int conError, List<String> errores) {

        public Resultado(int importados, int conError, List<String> errores) {
            this(importados, 0, conError, errores);
        }
    }

    /** Un contacto por importar: cómo nombrarlo en los errores, sus datos y su grupo. */
    private record Entrada(String etiqueta, Supplier<ContactoForm> formulario, List<String> grupos) {}

    /** CSV sin omitir repetidos (como antes). */
    public Resultado importar(Long usuarioId, String texto) {
        return importarCsv(usuarioId, texto, false);
    }

    public Resultado importarCsv(Long usuarioId, String texto, boolean omitirRepetidos) {
        List<List<String>> filas;
        try {
            filas = Csv.leer(texto);
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("archivo", "regla.csvComilla");
        }
        if (filas.isEmpty()) {
            throw new ReglaNegocioException("archivo", "regla.archivoVacio");
        }
        Map<String, Integer> columnas = columnas(filas.get(0));
        if (!columnas.containsKey("nombre")) {
            throw new ReglaNegocioException("archivo", "regla.csvTitulos");
        }
        if (filas.size() - 1 > MAX_FILAS) {
            throw new ReglaNegocioException("archivo", "regla.maxImportar", MAX_FILAS);
        }
        List<Entrada> entradas = new ArrayList<>();
        for (int i = 1; i < filas.size(); i++) {
            List<String> fila = filas.get(i);
            entradas.add(new Entrada(
                    mensajes.t("importar.linea", i + 1),
                    () -> aFormulario(fila, columnas),
                    lista(valor(fila, columnas, "grupo"))));
        }
        return procesar(usuarioId, entradas, omitirRepetidos);
    }

    public Resultado importarVcard(Long usuarioId, String texto, boolean omitirRepetidos) {
        List<Vcard.Tarjeta> tarjetas = Vcard.leer(texto);
        if (tarjetas.isEmpty()) {
            throw new ReglaNegocioException("archivo", "regla.vcfVacio");
        }
        if (tarjetas.size() > MAX_FILAS) {
            throw new ReglaNegocioException("archivo", "regla.maxImportar", MAX_FILAS);
        }
        List<Entrada> entradas = new ArrayList<>();
        for (int i = 0; i < tarjetas.size(); i++) {
            Vcard.Tarjeta t = tarjetas.get(i);
            String etiqueta = t.nombre() == null
                    ? mensajes.t("importar.contacto", i + 1)
                    : mensajes.t("importar.contactoNombre", i + 1, t.nombre());
            entradas.add(new Entrada(etiqueta, () -> aFormulario(t), t.categorias()));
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
                            .orElse(mensajes.t("importar.datosInvalidos"));
                    anotar(errores, entrada.etiqueta(), mensaje);
                    continue;
                }
                if (existentes != null && existentes.contiene(form)) {
                    omitidos++;
                    continue;
                }
                for (String grupo : entrada.grupos()) {
                    Grupo g = cacheGrupos.computeIfAbsent(
                            grupo.toLowerCase(Locale.ROOT), k -> grupos.buscarOCrear(usuarioId, grupo));
                    form.setGrupoId(g.getId());
                }
                contactos.crear(usuarioId, form);
                if (existentes != null) {
                    existentes.agregar(form.getNombre(), telefonos(form), correos(form));
                }
                importados++;
            } catch (ReglaNegocioException | DateTimeParseException e) {
                conError++;
                anotar(
                        errores,
                        entrada.etiqueta(),
                        e instanceof ReglaNegocioException regla
                                ? mensajes.t(regla)
                                : mensajes.t("importar.fechaInvalida"));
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
            todos.forEach(c -> agregar(c.getNombre(), Claves.telefonos(c), Claves.correos(c)));
        }

        void agregar(String nombre, List<String> telefonos, List<String> correos) {
            String n = Claves.nombre(nombre);
            nombres.add(n);
            telefonos.forEach(t -> claves.add(n + "|t|" + t));
            correos.forEach(e -> claves.add(n + "|e|" + e));
        }

        boolean contiene(ContactoForm form) {
            String n = Claves.nombre(form.getNombre());
            List<String> t = telefonos(form);
            List<String> e = correos(form);
            if (t.isEmpty() && e.isEmpty()) {
                return nombres.contains(n);
            }
            return t.stream().anyMatch(x -> claves.contains(n + "|t|" + x))
                    || e.stream().anyMatch(x -> claves.contains(n + "|e|" + x));
        }
    }

    private static List<String> telefonos(ContactoForm form) {
        List<String> todos = new ArrayList<>();
        todos.add(form.getTelefono());
        form.getOtrosTelefonos().forEach(t -> todos.add(t.getValor()));
        return todos.stream().map(Claves::telefono).filter(Objects::nonNull).toList();
    }

    private static List<String> correos(ContactoForm form) {
        List<String> todos = new ArrayList<>();
        todos.add(form.getEmail());
        form.getOtrosCorreos().forEach(c -> todos.add(c.getValor()));
        return todos.stream().map(Claves::email).filter(Objects::nonNull).toList();
    }

    /** "Familia; Amigos" -> [Familia, Amigos]. */
    private static List<String> lista(String valor) {
        if (valor == null) {
            return List.of();
        }
        return Arrays.stream(valor.split(";"))
                .map(Texto::limpiar)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    /** "Trabajo: 300 123; 601 555" -> pares etiqueta/valor (sin etiqueta = Otro). */
    private static List<String[]> datos(String valor) {
        List<String[]> pares = new ArrayList<>();
        for (String parte : lista(valor)) {
            int dosPuntos = parte.indexOf(':');
            if (dosPuntos > 0
                    && DatoContacto.ETIQUETAS.contains(
                            parte.substring(0, dosPuntos).strip())) {
                pares.add(new String[] {
                    parte.substring(0, dosPuntos).strip(),
                    parte.substring(dosPuntos + 1).strip()
                });
            } else {
                pares.add(new String[] {DatoContacto.OTRO, parte});
            }
        }
        return pares;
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
        for (String[] t : datos(valor(fila, columnas, "otros_telefonos"))) {
            form.getOtrosTelefonos().add(new ContactoForm.TelefonoForm(t[1], t[0]));
        }
        for (String[] c : datos(valor(fila, columnas, "otros_correos"))) {
            form.getOtrosCorreos().add(new ContactoForm.CorreoForm(c[1], c[0]));
        }
        return form;
    }

    private static ContactoForm aFormulario(Vcard.Tarjeta t) {
        ContactoForm form = new ContactoForm();
        form.setNombre(t.nombre());
        form.setTelefono(t.telefono());
        form.setEmail(t.email());
        // El primero va como principal; los demás, como adicionales (hasta 5).
        t.telefonos().stream()
                .skip(1)
                .limit(ContactoForm.MAX_ADICIONALES)
                .forEach(d -> form.getOtrosTelefonos().add(new ContactoForm.TelefonoForm(d.valor(), d.etiqueta())));
        t.correos().stream()
                .skip(1)
                .limit(ContactoForm.MAX_ADICIONALES)
                .forEach(d -> form.getOtrosCorreos().add(new ContactoForm.CorreoForm(d.valor(), d.etiqueta())));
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
