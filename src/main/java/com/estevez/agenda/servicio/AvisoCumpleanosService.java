package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.UsuarioRepository;
import com.estevez.agenda.servicio.ContactoService.Cumpleanos;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aviso de cumpleaños por correo. Cada persona elige si lo quiere y con
 * cuántos días de anticipación (el mismo día, 1, 3 o 7). Cada mañana a las
 * 7:00 se envía un solo correo por cuenta con los cumpleaños de ese día.
 * Solo funciona con el correo configurado y a cuentas con el correo confirmado.
 */
@Service
public class AvisoCumpleanosService {

    /** Opciones que ofrece el perfil. */
    public static final List<Integer> OPCIONES = List.of(0, 1, 3, 7);

    private static final Logger LOG = LoggerFactory.getLogger(AvisoCumpleanosService.class);

    private final UsuarioRepository usuarios;
    private final ContactoService contactos;
    private final Correo correo;
    private final Clock reloj;

    public AvisoCumpleanosService(UsuarioRepository usuarios, ContactoService contactos, Correo correo, Clock reloj) {
        this.usuarios = usuarios;
        this.contactos = contactos;
        this.correo = correo;
        this.reloj = reloj;
    }

    public boolean disponible() {
        return correo.activo();
    }

    /** Guarda la preferencia: {@code null} apaga el aviso. */
    @Transactional
    public void configurar(Long usuarioId, Integer dias) {
        if (dias != null && !OPCIONES.contains(dias)) {
            throw new ReglaNegocioException(null, "regla.elegirOpcion");
        }
        Usuario u = usuarios.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("error.cuentaNoEncontrada"));
        u.setAvisoCumpleanosDias(dias);
    }

    /** Cada día a las 7:00 envía los avisos. Devuelve cuántos correos salieron. */
    @Scheduled(cron = "0 0 7 * * *", zone = "${app.zona-horaria:America/Bogota}")
    @Transactional(readOnly = true)
    public int enviarAvisos() {
        if (!correo.activo()) {
            return 0;
        }
        LocalDate hoy = LocalDate.now(reloj);
        int enviados = 0;
        for (Usuario u : usuarios.findByAvisoCumpleanosDiasIsNotNullAndEmailVerificadoTrueAndSuspendidoFalse()) {
            int dias = u.getAvisoCumpleanosDias();
            List<Cumpleanos> lista = contactos.proximosCumpleanos(u.getId(), hoy, dias).stream()
                    .filter(c -> c.dias() == dias)
                    .toList();
            if (lista.isEmpty()) {
                continue;
            }
            correo.enviar(u.getEmail(), asunto(u, lista, dias), texto(u, lista, dias), u.getId());
            enviados++;
        }
        if (enviados > 0) {
            LOG.info("Avisos de cumpleaños enviados: {}", enviados);
        }
        return enviados;
    }

    private String asunto(Usuario u, List<Cumpleanos> lista, int dias) {
        if (lista.size() == 1) {
            String nombre = lista.getFirst().contacto().getNombre();
            return correo.texto(u, dias == 0 ? "correo.cumple.asuntoUnoHoy" : "correo.cumple.asuntoUno", nombre);
        }
        return correo.texto(
                u, dias == 0 ? "correo.cumple.asuntoVariosHoy" : "correo.cumple.asuntoVarios", lista.size());
    }

    private String texto(Usuario u, List<Cumpleanos> lista, int dias) {
        DateTimeFormatter fecha =
                DateTimeFormatter.ofPattern(correo.texto(u, "correo.cumple.formatoFecha"), Correo.idioma(u));
        StringBuilder sb = new StringBuilder(correo.texto(u, "correo.saludo", u.getNombre()));
        sb.append("\n\n")
                .append(correo.texto(u, dias == 0 ? "correo.cumple.hoy" : "correo.cumple.pronto"))
                .append("\n\n");
        for (Cumpleanos c : lista) {
            sb.append("• ").append(c.contacto().getNombre());
            if (c.edad() > 0) {
                sb.append(' ').append(correo.texto(u, "correo.cumple.edad", c.edad()));
            }
            sb.append(", ").append(c.fecha().format(fecha)).append('\n');
        }
        sb.append('\n')
                .append(correo.texto(u, "correo.cumple.pie", correo.enlace("/perfil")))
                .append('\n');
        return sb.toString();
    }
}
