package com.estevez.agenda.web.api;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** Una página de resultados. {@code pagina} empieza en 0. */
public record PaginaJson<T>(List<T> contenido, int pagina, int tamano, long totalElementos, int totalPaginas) {

    public static <E, T> PaginaJson<T> desde(Page<E> page, Function<E, T> convertir) {
        return new PaginaJson<>(
                page.getContent().stream().map(convertir).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
