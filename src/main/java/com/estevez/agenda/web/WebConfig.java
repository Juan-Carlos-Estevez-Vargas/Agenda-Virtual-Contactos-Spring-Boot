package com.estevez.agenda.web;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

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
    public static final List<Locale> IDIOMAS = List.of(Locale.forLanguageTag("es"), Locale.ENGLISH);

    private final InterceptorVerificacion verificacion;
    private final InterceptorTerminos terminos;

    public WebConfig(InterceptorVerificacion verificacion, InterceptorTerminos terminos) {
        this.verificacion = verificacion;
        this.terminos = terminos;
    }

    /**
     * El idioma elegido se guarda en una cookie por un año. Sin elección, la
     * app sale en español (no se toma del navegador: la app es primero en
     * español y así todos ven lo mismo hasta que eligen).
     */
    @Bean
    LocaleResolver localeResolver() {
        CookieLocaleResolver resolver = new CookieLocaleResolver("AGENDA_IDIOMA");
        resolver.setDefaultLocale(IDIOMAS.getFirst());
        resolver.setCookieMaxAge(Duration.ofDays(365));
        resolver.setCookieHttpOnly(true);
        resolver.setCookieSameSite("Lax");
        return resolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // ?idioma=en cambia el idioma (solo a uno de los admitidos).
        LocaleChangeInterceptor idioma = new LocaleChangeInterceptor() {
            @Override
            public boolean preHandle(
                    jakarta.servlet.http.HttpServletRequest request,
                    jakarta.servlet.http.HttpServletResponse response,
                    Object handler)
                    throws jakarta.servlet.ServletException {
                String pedido = request.getParameter(getParamName());
                if (pedido != null
                        && IDIOMAS.stream().noneMatch(l -> l.getLanguage().equals(pedido))) {
                    return true;
                }
                return super.preHandle(request, response, handler);
            }
        };
        idioma.setParamName("idioma");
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
