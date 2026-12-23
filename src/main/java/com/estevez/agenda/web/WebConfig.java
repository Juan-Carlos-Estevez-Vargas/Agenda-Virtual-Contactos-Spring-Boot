package com.estevez.agenda.web;

import com.estevez.agenda.servicio.Idiomas;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;

/** Configuración de Spring MVC: interceptores e idioma. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** Rutas que nunca se bloquean: legales, salida, errores, archivos estáticos. */
    private static final String[] SIEMPRE_LIBRES = {
        "/terminos",
        "/privacidad",
        "/acerca",
        "/logout",
        "/error",
        "/perfil/eliminar",
        "/contactos/exportar.csv",
        "/contactos/exportar.vcf",
        "/css/**",
        "/js/**",
        "/images/**",
        "/vendor/**",
        "/favicon.ico",
        "/robots.txt",
        "/manifest.webmanifest",
        "/sw.js",
        "/offline.html",
        "/actuator/**",
        "/api/**"
    };

    /** Idiomas de la interfaz. */
    public static final List<Locale> IDIOMAS = Idiomas.ADMITIDOS;

    private final InterceptorVerificacion verificacion;
    private final InterceptorTerminos terminos;
    private final InterceptorIdioma idioma;

    public WebConfig(InterceptorVerificacion verificacion, InterceptorTerminos terminos, InterceptorIdioma idioma) {
        this.verificacion = verificacion;
        this.terminos = terminos;
        this.idioma = idioma;
    }

    /**
     * El idioma elegido se guarda en una cookie por un año. Sin elección, se
     * usa el del navegador si es uno de los admitidos; si no, español.
     */
    @Bean
    LocaleResolver localeResolver() {
        CookieLocaleResolver resolver = new CookieLocaleResolver("AGENDA_IDIOMA");
        resolver.setDefaultLocale(IDIOMAS.getFirst());
        // Sin elección guardada, el idioma del navegador si es uno de los admitidos.
        resolver.setDefaultLocaleFunction(request -> request.getHeader("Accept-Language") == null
                ? IDIOMAS.getFirst()
                : Collections.list(request.getLocales()).stream()
                        .filter(l -> Idiomas.esAdmitido(l.getLanguage()))
                        .findFirst()
                        .map(Idiomas::admitido)
                        .orElse(IDIOMAS.getFirst()));
        resolver.setCookieMaxAge(Duration.ofDays(365));
        resolver.setCookieHttpOnly(true);
        resolver.setCookieSameSite("Lax");
        return resolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(idioma);
        // Primero el correo: sin confirmarlo no tiene sentido aceptar términos nuevos.
        registry.addInterceptor(verificacion)
                .addPathPatterns("/**")
                .excludePathPatterns(SIEMPRE_LIBRES)
                .excludePathPatterns("/verificar", "/verificar/**", "/confirmar-correo/**");
        registry.addInterceptor(terminos)
                .addPathPatterns("/**")
                .excludePathPatterns(SIEMPRE_LIBRES)
                .excludePathPatterns("/terminos/aceptar", "/verificar", "/verificar/**", "/confirmar-correo/**");
    }
}
