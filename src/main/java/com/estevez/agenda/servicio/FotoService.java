package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.FotoContacto;
import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.repositorio.FotoContactoRepository;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fotos de contactos. Cada foto subida se valida y se vuelve a dibujar:
 *
 * <ul>
 *   <li>Solo JPEG o PNG, reconocidos por sus primeros bytes y no por el nombre.
 *   <li>Se leen las dimensiones antes de decodificar, para frenar imágenes
 *       gigantes que llenen la memoria (bombas de descompresión).
 *   <li>Se recorta al centro y se reduce a 256 x 256, y se guarda como JPEG
 *       nuevo: se pierden los metadatos (EXIF, ubicación GPS) y cualquier
 *       contenido escondido en el archivo original.
 * </ul>
 */
@Service
@Transactional
public class FotoService {

    static final int LADO = 256;
    static final int MAX_LADO_ORIGINAL = 6000;
    static final long MAX_PIXELES_ORIGINAL = 25_000_000L;

    private static final String MSG_FORMATO = "La foto debe ser una imagen JPEG o PNG.";

    private final ContactoService contactos;
    private final FotoContactoRepository fotos;
    private final Clock reloj;

    public FotoService(ContactoService contactos, FotoContactoRepository fotos, Clock reloj) {
        this.contactos = contactos;
        this.fotos = fotos;
        this.reloj = reloj;
    }

    /** Guarda o reemplaza la foto de un contacto propio. */
    public void guardar(Long usuarioId, Long contactoId, byte[] archivo) {
        Contacto contacto = contactos.buscar(usuarioId, contactoId);
        byte[] miniatura = miniatura(archivo);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        fotos.findById(contacto.getId())
                .ifPresentOrElse(
                        f -> f.reemplazar(miniatura, ahora),
                        () -> fotos.save(new FotoContacto(contacto.getId(), miniatura, ahora)));
        contacto.setConFoto(true);
    }

    public void borrar(Long usuarioId, Long contactoId) {
        Contacto contacto = contactos.buscar(usuarioId, contactoId);
        fotos.deleteById(contacto.getId());
        contacto.setConFoto(false);
    }

    /** Bytes JPEG de la foto de un contacto propio; 404 si no es suyo o no tiene. */
    @Transactional(readOnly = true)
    public byte[] obtener(Long usuarioId, Long contactoId) {
        Contacto contacto = contactos.buscar(usuarioId, contactoId);
        return fotos.findById(contacto.getId())
                .map(FotoContacto::getContenido)
                .orElseThrow(() -> new RecursoNoEncontradoException("El contacto no tiene foto"));
    }

    static byte[] miniatura(byte[] archivo) {
        if (archivo == null || !(esJpeg(archivo) || esPng(archivo))) {
            throw new ReglaNegocioException(null, MSG_FORMATO);
        }
        BufferedImage original = leerConLimites(archivo);
        BufferedImage cuadrada = recortarYReducir(original);
        for (float calidad = 0.85f; calidad >= 0.3f; calidad -= 0.15f) {
            byte[] jpeg = jpeg(cuadrada, calidad);
            if (jpeg.length <= FotoContacto.MAX_BYTES) {
                return jpeg;
            }
        }
        throw new ReglaNegocioException(null, "No se pudo reducir la foto. Prueba con otra imagen.");
    }

    private static boolean esJpeg(byte[] b) {
        return b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
    }

    private static boolean esPng(byte[] b) {
        return b.length > 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 'P'
                && b[2] == 'N'
                && b[3] == 'G'
                && b[4] == 0x0D
                && b[5] == 0x0A
                && b[6] == 0x1A
                && b[7] == 0x0A;
    }

    private static BufferedImage leerConLimites(byte[] archivo) {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(archivo))) {
            if (entrada == null) {
                throw new ReglaNegocioException(null, MSG_FORMATO);
            }
            Iterator<ImageReader> lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) {
                throw new ReglaNegocioException(null, MSG_FORMATO);
            }
            ImageReader lector = lectores.next();
            try {
                lector.setInput(entrada, true, true);
                int ancho = lector.getWidth(0);
                int alto = lector.getHeight(0);
                if (ancho < 1
                        || alto < 1
                        || ancho > MAX_LADO_ORIGINAL
                        || alto > MAX_LADO_ORIGINAL
                        || (long) ancho * alto > MAX_PIXELES_ORIGINAL) {
                    throw new ReglaNegocioException(
                            null, "La foto es demasiado grande: máximo 6.000 píxeles por lado.");
                }
                return lector.read(0);
            } finally {
                lector.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ReglaNegocioException regla) {
                throw regla;
            }
            throw new ReglaNegocioException(null, "No se pudo leer la foto. Prueba con otra imagen.");
        }
    }

    private static BufferedImage recortarYReducir(BufferedImage original) {
        int lado = Math.min(original.getWidth(), original.getHeight());
        int x = (original.getWidth() - lado) / 2;
        int y = (original.getHeight() - lado) / 2;
        BufferedImage destino = new BufferedImage(LADO, LADO, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = destino.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            // Fondo blanco para los PNG con transparencia.
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, LADO, LADO);
            g.drawImage(original, 0, 0, LADO, LADO, x, y, x + lado, y + lado, null);
        } finally {
            g.dispose();
        }
        return destino;
    }

    private static byte[] jpeg(BufferedImage imagen, float calidad) {
        ImageWriter escritor = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ImageOutputStream destino = ImageIO.createImageOutputStream(salida)) {
            escritor.setOutput(destino);
            ImageWriteParam parametros = escritor.getDefaultWriteParam();
            parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            parametros.setCompressionQuality(calidad);
            escritor.write(null, new IIOImage(imagen, null, null), parametros);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo crear la miniatura", e);
        } finally {
            escritor.dispose();
        }
        return salida.toByteArray();
    }
}
