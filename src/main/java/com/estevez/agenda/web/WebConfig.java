package com.estevez.agenda.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Configuración de Spring MVC: interceptores. */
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
        "/actuator/**"
    };

    private final InterceptorVerificacion verificacion;
    private final InterceptorTerminos terminos;

    public WebConfig(InterceptorVerificacion verificacion, InterceptorTerminos terminos) {
        this.verificacion = verificacion;
        this.terminos = terminos;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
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
