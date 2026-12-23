package com.estevez.agenda.seguridad;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Límite de solicitudes por IP para las acciones públicas que crean cosas o
 * envían correos (registro, recuperación de contraseña y verificación del correo). Cuenta cada intento
 * en una ventana fija; al pasar el tope, la acción se rechaza hasta que la
 * ventana termina.
 *
 * <p>Vive en memoria, igual que {@link IntentosLoginService}: sirve para una
 * sola instancia.
 */
@Service
public class LimitadorSolicitudes {

    /** Acciones con límite propio. */
    public enum Accion {
        REGISTRO,
        RECUPERACION,
        VERIFICACION,
        API
    }

    private static final int MAX_ENTRADAS = 10_000;

    private final Map<Accion, Integer> topes;
    private final Duration ventana;
    private final Clock reloj;
    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();

    @Autowired
    public LimitadorSolicitudes(
            @Value("${app.limites.registro:5}") int registro,
            @Value("${app.limites.recuperacion:5}") int recuperacion,
            @Value("${app.limites.verificacion:5}") int verificacion,
            @Value("${app.limites.api:1000}") int api,
            @Value("${app.limites.ventana:1h}") Duration ventana) {
        this(
                Map.of(
                        Accion.REGISTRO, registro,
                        Accion.RECUPERACION, recuperacion,
                        Accion.VERIFICACION, verificacion,
                        Accion.API, api),
                ventana,
                Clock.systemUTC());
    }

    LimitadorSolicitudes(Map<Accion, Integer> topes, Duration ventana, Clock reloj) {
        this.topes = Map.copyOf(topes);
        this.ventana = ventana;
        this.reloj = reloj;
    }

    /** Cuenta el intento y dice si todavía está dentro del límite. */
    public boolean permitir(Accion accion, String ip) {
        limpiarSiHaceFalta();
        Instant ahora = reloj.instant();
        Ventana v = ventanas.compute(
                accion + "|" + ip,
                (k, actual) -> actual == null || actual.vencida(ahora, ventana)
                        ? new Ventana(1, ahora)
                        : new Ventana(actual.intentos() + 1, actual.inicio()));
        return v.intentos() <= topes.get(accion);
    }

    private void limpiarSiHaceFalta() {
        if (ventanas.size() < MAX_ENTRADAS) {
            return;
        }
        Instant ahora = reloj.instant();
        ventanas.entrySet().removeIf(e -> e.getValue().vencida(ahora, ventana));
        if (ventanas.size() >= MAX_ENTRADAS) {
            ventanas.clear();
        }
    }

    private record Ventana(int intentos, Instant inicio) {

        boolean vencida(Instant ahora, Duration duracion) {
            return !inicio.plus(duracion).isAfter(ahora);
        }
    }
}
