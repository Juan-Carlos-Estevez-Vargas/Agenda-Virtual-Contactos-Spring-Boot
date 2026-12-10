package com.estevez.agenda.seguridad;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * Reglas de seguridad de la aplicación:
 *
 * <ul>
 *   <li>Solo las páginas públicas (inicio, login, registro, legales y archivos
 *       estáticos) se ven sin sesión.
 *   <li>CSRF activo: Thymeleaf agrega el token a cada formulario {@code POST}.
 *   <li>Cabeceras: CSP sin scripts externos ni en línea, HSTS, sin iframes,
 *       {@code Referrer-Policy} y {@code Permissions-Policy}.
 *   <li>Bloqueo temporal tras varios intentos fallidos de inicio de sesión.
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SeguridadConfig {

    static final String CSP = String.join(
            "; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self'",
            "img-src 'self' data:",
            "font-src 'self'",
            "connect-src 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'",
            "base-uri 'self'",
            "object-src 'none'");

    @Bean
    PasswordEncoder passwordEncoder() {
        // bcrypt por defecto, con prefijo {bcrypt} para poder migrar a otro algoritmo.
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    SecurityFilterChain cadenaDeFiltros(
            HttpSecurity http,
            IntentosLoginService intentos,
            @Value("${app.seguridad.forzar-https:false}") boolean forzarHttps)
            throws Exception {
        http.authorizeHttpRequests(auth -> auth.requestMatchers(
                                "/",
                                "/login",
                                "/registro",
                                "/acerca",
                                "/privacidad",
                                "/terminos",
                                "/error",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/vendor/**",
                                "/favicon.ico",
                                "/robots.txt",
                                "/actuator/health")
                        .permitAll()
                        .requestMatchers("/admin/**")
                        .hasRole("ADMIN")
                        .anyRequest()
                        .authenticated())
                .formLogin(form -> form.loginPage("/login")
                        .defaultSuccessUrl("/inicio", true)
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout.logoutUrl("/logout")
                        .logoutSuccessUrl("/login?salida")
                        .invalidateHttpSession(true)
                        .deleteCookies("AGENDA_SESION"))
                .sessionManagement(sesion -> sesion.sessionFixation(f -> f.changeSessionId()))
                .headers(h -> h.contentSecurityPolicy(csp -> csp.policyDirectives(CSP))
                        .frameOptions(f -> f.deny())
                        .referrerPolicy(r -> r.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .permissionsPolicyHeader(p -> p.policy("camera=(), microphone=(), geolocation=(), payment=()"))
                        .httpStrictTransportSecurity(
                                hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000)))
                .addFilterBefore(new FiltroBloqueoLogin(intentos), UsernamePasswordAuthenticationFilter.class);

        if (forzarHttps) {
            http.redirectToHttps(Customizer.withDefaults());
        }
        return http.build();
    }
}
