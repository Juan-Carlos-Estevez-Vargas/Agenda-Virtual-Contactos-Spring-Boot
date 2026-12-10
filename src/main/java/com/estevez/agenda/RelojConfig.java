package com.estevez.agenda;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;

/** Reloj de la app, en la zona horaria configurada (las pruebas lo fijan). */
@Configuration
public class RelojConfig {

    @Bean
    Clock reloj(@Value("${app.zona-horaria:America/Bogota}") String zona) {
        return Clock.system(ZoneId.of(zona));
    }

    /** Fechas de creación y actualización en la zona de la app, no en la del servidor. */
    @Bean
    DateTimeProvider proveedorFechas(Clock reloj) {
        return () -> Optional.of(LocalDateTime.now(reloj));
    }
}
