package com.estevez.agenda.servicio;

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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Importa contactos desde un CSV con las columnas de {@link
 * ExportacionService#COLUMNAS}. Valida fila por fila con las mismas reglas
 * del formulario: las filas buenas se guardan y las malas se informan.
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

    /** Resultado: cuántos se importaron y los errores por línea. */
    public record Resultado(int importados, int conError, List<String> errores) {}

    /**
     * Sin transacción propia a propósito: cada contacto se guarda en la suya,
     * así una fila con error no deshace las demás.
     */
    public Resultado importar(Long usuarioId, String texto) {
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

        Map<String, Grupo> cacheGrupos = new HashMap<>();
        List<String> errores = new ArrayList<>();
        int importados = 0;
        int conError = 0;
        for (int i = 1; i < filas.size(); i++) {
            int linea = i + 1;
            List<String> fila = filas.get(i);
            try {
                ContactoForm form = aFormulario(fila, columnas);
                Set<ConstraintViolation<ContactoForm>> violaciones = validator.validate(form);
                if (!violaciones.isEmpty()) {
                    conError++;
                    String mensaje = violaciones.stream()
                            .map(ConstraintViolation::getMessage)
                            .sorted(Comparator.naturalOrder())
                            .findFirst()
                            .orElse("Datos inválidos.");
                    anotar(errores, linea, mensaje);
                    continue;
                }
                String grupo = Texto.limpiar(valor(fila, columnas, "grupo"));
                if (grupo != null) {
                    Grupo g = cacheGrupos.computeIfAbsent(
                            grupo.toLowerCase(Locale.ROOT), k -> grupos.buscarOCrear(usuarioId, grupo));
                    form.setGrupoId(g.getId());
                }
                contactos.crear(usuarioId, form);
                importados++;
            } catch (ReglaNegocioException | DateTimeParseException e) {
                conError++;
                anotar(
                        errores,
                        linea,
                        e instanceof DateTimeParseException ? "Fecha inválida (usa AAAA-MM-DD)." : e.getMessage());
            }
        }
        return new Resultado(importados, conError, errores);
    }

    private static void anotar(List<String> errores, int linea, String mensaje) {
        if (errores.size() < MAX_ERRORES_MOSTRADOS) {
            errores.add("Línea " + linea + ": " + mensaje);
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
}
