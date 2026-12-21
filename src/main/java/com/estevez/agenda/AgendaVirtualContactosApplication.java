package com.estevez.agenda;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Punto de entrada de la Agenda Virtual de Contactos. */
@SpringBootApplication
@EnableJpaAuditing(dateTimeProviderRef = "proveedorFechas")
@EnableScheduling
public class AgendaVirtualContactosApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgendaVirtualContactosApplication.class, args);
    }
}
