package com.estevez.agenda.seguridad;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.session.HttpSessionEventPublisher;

/**
 * Reglas de seguridad de la aplicación:
 *
 * <ul>
 *   <li>Solo las páginas públicas (inicio, login, registro, recuperación, legales y archivos
 *       estáticos) se ven sin sesión.
 *   <li>CSRF activo: Thymeleaf agrega el token a cada formulario {@code POST}.
 *   <li>Cabeceras: CSP sin scripts externos ni en línea, HSTS, sin iframes,
 *       {@code Referrer-Policy} y {@code Permissions-Policy}.
 *   <li>Bloqueo temporal tras varios intentos fallidos de inicio de sesión.
 *   <li>Verificación en dos pasos opcional: tras la contraseña, {@link FiltroSegundoPaso}
 *       solo deja ver la página del código.
 *   <li>Registro de sesiones: al cambiar la contraseña se cierran las demás.
 *   <li>CAPTCHA opcional (Cloudflare Turnstile): solo amplía la CSP si está activo.
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SeguridadConfig {

    /** CSP sin CAPTCHA: todo sale del propio dominio. */
    static final String CSP = csp(false);

    /**
     * Política de contenido. Con el CAPTCHA activo se permite además el
     * script y el iframe de Cloudflare Turnstile, y nada más.
     */
    static String csp(boolean conCaptcha) {
        String externo = conCaptcha ? " " + VerificadorCaptcha.ORIGEN : "";
        return String.join(
                "; ",
                "default-src 'self'",
                "script-src 'self'" + externo,
                "style-src 'self'",
                "img-src 'self' data:",
                "font-src 'self'",
                "connect-src 'self'",
                "frame-src " + (conCaptcha ? VerificadorCaptcha.ORIGEN : "'none'"),
                "form-action 'self'",
                "frame-ancestors 'none'",
                "base-uri 'self'",
                "object-src 'none'");
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        // bcrypt por defecto, con prefijo {bcrypt} para poder migrar a otro algoritmo.
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /** Sesiones abiertas por cuenta, para poder cerrarlas todas. */
    @Bean
    SessionRegistry registroDeSesiones() {
        return new SessionRegistryImpl();
    }

    /** Avisa al registro cuando una sesión vence o se cierra, para no acumularlas. */
    @Bean
    HttpSessionEventPublisher publicadorDeSesiones() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    SecurityFilterChain cadenaDeFiltros(
            HttpSecurity http,
            IntentosLoginService intentos,
            VerificadorCaptcha captcha,
            SessionRegistry registroDeSesiones,
            @Value("${app.seguridad.forzar-https:false}") boolean forzarHttps)
            throws Exception {
        http.authorizeHttpRequests(auth -> auth.requestMatchers(
                                "/",
                                "/login",
                                "/registro",
                                "/recuperar",
                                "/recuperar/*",
                                "/confirmar-correo/*",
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
                                "/manifest.webmanifest",
                                "/sw.js",
                                "/offline.html",
                                "/actuator/health")
                        .permitAll()
                        .requestMatchers("/login/codigo")
                        .authenticated()
                        .requestMatchers("/admin/**")
                        .hasRole("ADMIN")
                        .anyRequest()
                        .authenticated())
                .formLogin(form -> form.loginPage("/login")
                        .successHandler((request, response, auth) -> {
                            // Con verificación en dos pasos, falta el código de la app.
                            if (auth.getPrincipal() instanceof UsuarioAutenticado yo && yo.isDosPasos()) {
                                request.getSession().setAttribute(FiltroSegundoPaso.PENDIENTE, Boolean.TRUE);
                                response.sendRedirect(request.getContextPath() + FiltroSegundoPaso.RUTA);
                            } else {
                                response.sendRedirect(request.getContextPath() + "/inicio");
                            }
                        })
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout.logoutUrl("/logout")
                        .logoutSuccessUrl("/login?salida")
                        .invalidateHttpSession(true)
                        .deleteCookies("AGENDA_SESION"))
                .sessionManagement(sesion -> sesion.sessionFixation(f -> f.changeSessionId())
                        // Sin límite de sesiones, pero registradas para poder cerrarlas.
                        .maximumSessions(-1)
                        .sessionRegistry(registroDeSesiones)
                        .expiredUrl("/login?sesionCerrada"))
                .headers(h -> h.contentSecurityPolicy(csp -> csp.policyDirectives(csp(captcha.activo())))
                        .frameOptions(f -> f.deny())
                        .referrerPolicy(r -> r.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .permissionsPolicyHeader(p -> p.policy("camera=(), microphone=(), geolocation=(), payment=()"))
                        .httpStrictTransportSecurity(
                                hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000)))
                .addFilterBefore(new FiltroBloqueoLogin(intentos), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new FiltroSegundoPaso(), AuthorizationFilter.class);

        if (forzarHttps) {
            http.redirectToHttps(Customizer.withDefaults());
        }
        return http.build();
    }
}
