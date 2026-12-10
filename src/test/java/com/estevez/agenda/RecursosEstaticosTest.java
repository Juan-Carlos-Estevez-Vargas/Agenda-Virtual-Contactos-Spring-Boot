package com.estevez.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Todo archivo estático que piden las plantillas (y las fuentes que piden sus
 * CSS) existe y se sirve. Atrapa archivos que no llegaron al repo, como pasó
 * con static/vendor por una regla del .gitignore.
 */
class RecursosEstaticosTest extends PruebaIntegracion {

    private static final Pattern EN_PLANTILLA =
            Pattern.compile("@\\{(/[^}?#]+\\.(?:css|js|png|jpg|svg|ico|webmanifest|woff2))\\}");
    private static final Pattern EN_CSS = Pattern.compile("url\\(\"?\\./([^\")]+)\"?\\)");

    @Test
    void lasPlantillasYSusCssPidenArchivosQueExisten() throws Exception {
        TreeSet<String> rutas = new TreeSet<>();
        try (Stream<Path> archivos = Files.walk(Path.of("src/main/resources/templates"))) {
            for (Path p : archivos.filter(f -> f.toString().endsWith(".html")).toList()) {
                Matcher m = EN_PLANTILLA.matcher(Files.readString(p, StandardCharsets.UTF_8));
                while (m.find()) {
                    rutas.add(m.group(1));
                }
            }
        }
        assertThat(rutas).contains("/vendor/materialize/materialize.min.css", "/css/app.css");

        List<String> faltan = new ArrayList<>();
        for (String ruta : new ArrayList<>(rutas)) {
            var respuesta = mvc.perform(get(ruta)).andReturn().getResponse();
            if (respuesta.getStatus() != 200 || respuesta.getContentAsByteArray().length == 0) {
                faltan.add(ruta);
            } else if (ruta.endsWith(".css")) {
                rutas.addAll(referenciasDelCss(ruta, respuesta.getContentAsString(StandardCharsets.UTF_8)));
            }
        }
        for (String ruta : rutas) {
            if (!faltan.contains(ruta)
                    && mvc.perform(get(ruta)).andReturn().getResponse().getStatus() != 200) {
                faltan.add(ruta);
            }
        }
        assertThat(faltan).as("archivos estáticos que no se sirven").isEmpty();
    }

    private static List<String> referenciasDelCss(String rutaCss, String css) throws IOException {
        String carpeta = rutaCss.substring(0, rutaCss.lastIndexOf('/') + 1);
        List<String> rutas = new ArrayList<>();
        Matcher m = EN_CSS.matcher(css);
        while (m.find()) {
            rutas.add(carpeta + m.group(1));
        }
        return rutas;
    }
}
