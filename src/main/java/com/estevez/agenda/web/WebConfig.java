package com.estevez.agenda.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Configuración de Spring MVC: interceptores. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final InterceptorTerminos terminos;

    public WebConfig(InterceptorTerminos terminos) {
        this.terminos = terminos;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(terminos)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/terminos",
                        "/terminos/aceptar",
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
                        "/actuator/**");
    }
}
