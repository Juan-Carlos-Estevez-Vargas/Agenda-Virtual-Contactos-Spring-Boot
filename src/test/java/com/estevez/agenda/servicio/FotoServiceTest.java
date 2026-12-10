package com.estevez.agenda.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.estevez.agenda.dominio.FotoContacto;
import com.estevez.agenda.dominio.ReglaNegocioException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

public class FotoServiceTest {

    /** Imagen de prueba con ruido, para que no se comprima demasiado. */
    public static byte[] imagen(String formato, int ancho, int alto) throws IOException {
        BufferedImage img = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(30, 60, 200, 120));
        g.fillRect(0, 0, ancho, alto);
        g.dispose();
        Random r = new Random(7);
        for (int i = 0; i < Math.min(ancho * alto, 200_000); i++) {
            img.setRGB(r.nextInt(ancho), r.nextInt(alto), r.nextInt() | 0xFF000000);
        }
        BufferedImage salida = img;
        if (formato.equals("jpeg")) {
            salida = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
            salida.getGraphics().drawImage(img, 0, 0, null);
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(salida, formato, bytes);
        return bytes.toByteArray();
    }

    private static BufferedImage leer(byte[] jpeg) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(jpeg));
    }

    @Test
    void jpegYPngQuedanComoMiniaturaCuadradaJpeg() throws IOException {
        for (String formato : new String[] {"jpeg", "png"}) {
            byte[] mini = FotoService.miniatura(imagen(formato, 900, 600));
            assertThat(mini).hasSizeLessThanOrEqualTo(FotoContacto.MAX_BYTES);
            assertThat(mini[0] & 0xFF).isEqualTo(0xFF);
            assertThat(mini[1] & 0xFF).isEqualTo(0xD8);
            BufferedImage leida = leer(mini);
            assertThat(leida.getWidth()).isEqualTo(FotoService.LADO);
            assertThat(leida.getHeight()).isEqualTo(FotoService.LADO);
        }
    }

    @Test
    void rechazaLoQueNoEsJpegNiPng() throws IOException {
        assertThatThrownBy(() -> FotoService.miniatura(imagen("gif", 50, 50)))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("JPEG o PNG");
        assertThatThrownBy(() -> FotoService.miniatura("<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> FotoService.miniatura(null)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void rechazaArchivosCortadosOImagenesGigantes() throws IOException {
        byte[] png = imagen("png", 100, 100);
        byte[] cortado = java.util.Arrays.copyOf(png, 40);
        assertThatThrownBy(() -> FotoService.miniatura(cortado)).isInstanceOf(ReglaNegocioException.class);

        byte[] ancho = imagen("png", FotoService.MAX_LADO_ORIGINAL + 1, 2);
        assertThatThrownBy(() -> FotoService.miniatura(ancho))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("demasiado grande");
    }
}
