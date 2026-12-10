package com.estevez.agenda.seguridad;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Límite de intentos de inicio de sesión (rate limiting). Tras
 * {@code maxIntentos} fallos seguidos, se bloquea por un tiempo el par
 * usuario + IP y también la IP sola (con un límite más alto), para frenar
 * tanto la fuerza bruta contra una cuenta como el barrido de muchas cuentas.
 *
 * <p>Vive en memoria: sirve para una sola instancia. Con varias réplicas hay
 * que moverlo a Redis o a la base.
 */
@Service
public class IntentosLoginService {

    /** Tope de entradas para que el mapa no crezca sin límite. */
    private static final int MAX_ENTRADAS = 10_000;

    private final int maxIntentos;
    private final Duration bloqueo;
    private final Clock reloj;
    private final Map<String, Registro> registros = new ConcurrentHashMap<>();

    @Autowired
    public IntentosLoginService(
            @Value("${app.login.max-intentos:5}") int maxIntentos,
            @Value("${app.login.bloqueo:15m}") Duration bloqueo) {
        this(maxIntentos, bloqueo, Clock.systemUTC());
    }

    IntentosLoginService(int maxIntentos, Duration bloqueo, Clock reloj) {
        this.maxIntentos = maxIntentos;
        this.bloqueo = bloqueo;
        this.reloj = reloj;
    }

    public boolean estaBloqueado(String username, String ip) {
        return bloqueada(claveUsuario(username, ip), maxIntentos) || bloqueada(claveIp(ip), maxIntentos * 4);
    }

    public void registrarFallo(String username, String ip) {
        limpiarSiHaceFalta();
        Instant ahora = reloj.instant();
        registros.merge(claveUsuario(username, ip), new Registro(1, ahora), (a, b) -> a.sumar(ahora, bloqueo));
        registros.merge(claveIp(ip), new Registro(1, ahora), (a, b) -> a.sumar(ahora, bloqueo));
    }

    public void registrarExito(String username, String ip) {
        registros.remove(claveUsuario(username, ip));
    }

    private boolean bloqueada(String clave, int limite) {
        Registro r = registros.get(clave);
        if (r == null) {
            return false;
        }
        if (r.vencido(reloj.instant(), bloqueo)) {
            registros.remove(clave, r);
            return false;
        }
        return r.fallos() >= limite;
    }

    private void limpiarSiHaceFalta() {
        if (registros.size() < MAX_ENTRADAS) {
            return;
        }
        Instant ahora = reloj.instant();
        registros.entrySet().removeIf(e -> e.getValue().vencido(ahora, bloqueo));
        if (registros.size() >= MAX_ENTRADAS) {
            registros.clear();
        }
    }

    private static String claveUsuario(String username, String ip) {
        String u = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        return "u:" + u + "|" + ip;
    }

    private static String claveIp(String ip) {
        return "ip:" + ip;
    }

    /** Fallos seguidos y hora del último. */
    private record Registro(int fallos, Instant ultimo) {

        Registro sumar(Instant ahora, Duration ventana) {
            return vencido(ahora, ventana) ? new Registro(1, ahora) : new Registro(fallos + 1, ahora);
        }

        boolean vencido(Instant ahora, Duration ventana) {
            return ultimo.plus(ventana).isBefore(ahora);
        }
    }
}
