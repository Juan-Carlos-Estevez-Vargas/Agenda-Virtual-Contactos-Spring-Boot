package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.CodigoRespaldo;
import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.dominio.Usuario;
import com.estevez.agenda.repositorio.CodigoRespaldoRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import com.estevez.agenda.seguridad.Totp;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verificación en dos pasos con una app de códigos (TOTP).
 *
 * <ul>
 *   <li>Activarla: se genera un secreto, la persona lo escanea (QR) y confirma
 *       con un código; entonces recibe 8 códigos de respaldo de un solo uso.
 *   <li>Desactivarla pide la contraseña y un código (o uno de respaldo).
 *   <li>De los códigos de respaldo solo se guarda el SHA-256.
 * </ul>
 */
@Service
@Transactional
public class DosPasosService {

    static final int CODIGOS_RESPALDO = 8;
    private static final String EMISOR = "AgendeX";
    private static final String ALFABETO_RESPALDO = "abcdefghjkmnpqrstuvwxyz23456789";

    private final UsuarioRepository usuarios;
    private final CodigoRespaldoRepository respaldos;
    private final PasswordEncoder passwordEncoder;
    private final Clock reloj;
    private final SecureRandom aleatorio = new SecureRandom();

    public DosPasosService(
            UsuarioRepository usuarios,
            CodigoRespaldoRepository respaldos,
            PasswordEncoder passwordEncoder,
            Clock reloj) {
        this.usuarios = usuarios;
        this.respaldos = respaldos;
        this.passwordEncoder = passwordEncoder;
        this.reloj = reloj;
    }

    /** Datos para mostrar al configurar: el secreto, el enlace y el QR como imagen PNG en data URI. */
    public record Configuracion(String secreto, String enlace, String qr) {}

    @Transactional(readOnly = true)
    public boolean activa(Long usuarioId) {
        return buscar(usuarioId).isTotpActivo();
    }

    @Transactional(readOnly = true)
    public long respaldosDisponibles(Long usuarioId) {
        return respaldos.countByUsuarioIdAndUsadoEnIsNull(usuarioId);
    }

    /** Empieza la configuración (o la retoma con el mismo secreto si no se terminó). */
    public Configuracion iniciar(Long usuarioId) {
        Usuario u = buscar(usuarioId);
        if (u.isTotpActivo()) {
            throw new ReglaNegocioException(null, "La verificación en dos pasos ya está activa.");
        }
        if (u.getTotpSecreto() == null) {
            u.setTotpSecreto(Totp.nuevoSecreto());
        }
        String enlace = Totp.enlace(EMISOR, u.getUsername(), u.getTotpSecreto());
        return new Configuracion(agrupar(u.getTotpSecreto()), enlace, qr(enlace));
    }

    /** Confirma con un código de la app, activa y devuelve los códigos de respaldo (se muestran una vez). */
    public List<String> activar(Long usuarioId, String codigo) {
        Usuario u = buscar(usuarioId);
        if (u.isTotpActivo() || u.getTotpSecreto() == null) {
            throw new ReglaNegocioException("codigo", "Empieza de nuevo la configuración.");
        }
        if (!Totp.verificar(u.getTotpSecreto(), codigo, reloj.instant().getEpochSecond())) {
            throw new ReglaNegocioException(
                    "codigo", "El código no coincide. Revisa la hora del celular e intenta otra vez.");
        }
        u.setTotpActivo(true);
        return nuevosRespaldos(u);
    }

    /** Desactiva: pide la contraseña y un código vigente o de respaldo. */
    public void desactivar(Long usuarioId, String password, String codigo) {
        Usuario u = buscar(usuarioId);
        if (password == null || !passwordEncoder.matches(password, u.getPassword())) {
            throw new ReglaNegocioException("password", "La contraseña no es correcta.");
        }
        if (!verificar(usuarioId, codigo)) {
            throw new ReglaNegocioException("codigo", "El código no es válido.");
        }
        u.setTotpActivo(false);
        u.setTotpSecreto(null);
        respaldos.borrarDeUsuario(usuarioId);
    }

    /** Genera códigos de respaldo nuevos (anula los anteriores). */
    public List<String> regenerarRespaldos(Long usuarioId) {
        Usuario u = buscar(usuarioId);
        if (!u.isTotpActivo()) {
            throw new ReglaNegocioException(null, "Primero activa la verificación en dos pasos.");
        }
        return nuevosRespaldos(u);
    }

    /**
     * Revisa un código de la app o, si no lo es, uno de respaldo (que queda
     * gastado).
     */
    public boolean verificar(Long usuarioId, String codigo) {
        Usuario u = buscar(usuarioId);
        if (!u.isTotpActivo() || codigo == null) {
            return false;
        }
        String limpio = codigo.strip().toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "");
        if (Totp.verificar(u.getTotpSecreto(), limpio, reloj.instant().getEpochSecond())) {
            return true;
        }
        return respaldos
                .findByUsuarioIdAndCodigoHashAndUsadoEnIsNull(usuarioId, Correo.hash(limpio))
                .map(r -> {
                    r.usar(LocalDateTime.now(reloj));
                    return true;
                })
                .orElse(false);
    }

    private List<String> nuevosRespaldos(Usuario u) {
        respaldos.borrarDeUsuario(u.getId());
        List<String> codigos = new ArrayList<>();
        for (int i = 0; i < CODIGOS_RESPALDO; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < 10; j++) {
                sb.append(ALFABETO_RESPALDO.charAt(aleatorio.nextInt(ALFABETO_RESPALDO.length())));
            }
            String codigo = sb.toString();
            respaldos.save(new CodigoRespaldo(u, Correo.hash(codigo)));
            codigos.add(codigo.substring(0, 5) + "-" + codigo.substring(5));
        }
        return codigos;
    }

    /** "ABCD EFGH ..." para copiarlo a mano. */
    private static String agrupar(String secreto) {
        return secreto.replaceAll("(.{4})(?!$)", "$1 ");
    }

    static String qr(String texto) {
        try {
            BitMatrix matriz =
                    new QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, 220, 220, Map.of(EncodeHintType.MARGIN, 2));
            BufferedImage img =
                    new BufferedImage(matriz.getWidth(), matriz.getHeight(), BufferedImage.TYPE_BYTE_BINARY);
            for (int x = 0; x < matriz.getWidth(); x++) {
                for (int y = 0; y < matriz.getHeight(); y++) {
                    img.setRGB(x, y, matriz.get(x, y) ? 0x000000 : 0xFFFFFF);
                }
            }
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(img, "png", png);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray());
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("No se pudo generar el código QR", e);
        }
    }

    private Usuario buscar(Long usuarioId) {
        return usuarios.findById(usuarioId).orElseThrow(() -> new RecursoNoEncontradoException("Cuenta no encontrada"));
    }
}
