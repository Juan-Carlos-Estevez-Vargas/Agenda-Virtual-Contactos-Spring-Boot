package com.estevez.agenda.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class VcardTest {

    @Test
    void leeLoQueExportaAndroidEnVcard21ConQuotedPrintable() {
        String vcf = """
                BEGIN:VCARD
                VERSION:2.1
                N;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:P=C3=A9rez;Jos=C3=A9;;;
                FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:Jos=C3=A9 P=C3=A9rez
                TEL;CELL:300.123.4567
                TEL;HOME:601 555 0000
                EMAIL;HOME:jose@ejemplo.com
                NOTE;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:L=C3=ADnea uno=0D=0A=
                L=C3=ADnea dos
                END:VCARD
                """;
        List<Vcard.Tarjeta> tarjetas = Vcard.leer(vcf);
        assertThat(tarjetas).hasSize(1);
        Vcard.Tarjeta t = tarjetas.getFirst();
        assertThat(t.nombre()).isEqualTo("José Pérez");
        assertThat(t.telefono()).isEqualTo("300 123 4567");
        assertThat(t.telefonos())
                .containsExactly(new Vcard.Dato("300 123 4567", "Móvil"), new Vcard.Dato("601 555 0000", "Casa"));
        assertThat(t.email()).isEqualTo("jose@ejemplo.com");
        assertThat(t.notas()).isEqualTo("Línea uno\r\nLínea dos");
    }

    @Test
    void leeLoQueExportaIphoneEnVcard30ConLineasDobladas() {
        String vcf = "BEGIN:VCARD\r\nVERSION:3.0\r\n"
                + "N:Gómez;Ana;María;;\r\n"
                + "item1.TEL;type=CELL;type=pref:+57 (300) 555-1234\r\n"
                + "item2.EMAIL;type=INTERNET:ana@ejemplo.com\r\n"
                + "ADR;TYPE=HOME:;;Calle 10 # 5-20\\, apto 3;Bogotá;;110111;Colombia\r\n"
                + "BDAY:19900131\r\n"
                + "NOTE:Una nota muy larga que el celular dobló en\r\n"
                + "  dos líneas\r\n"
                + "CATEGORIES:Trabajo,Amigos\r\n"
                + "END:VCARD\r\n";
        Vcard.Tarjeta t = Vcard.leer(vcf).getFirst();
        assertThat(t.nombre()).isEqualTo("Ana María Gómez");
        assertThat(t.telefono()).isEqualTo("+57 (300) 555-1234");
        assertThat(t.direccion()).isEqualTo("Calle 10 # 5-20, apto 3, Bogotá, 110111, Colombia");
        assertThat(t.cumpleanos()).isEqualTo("1990-01-31");
        assertThat(t.notas()).isEqualTo("Una nota muy larga que el celular dobló en dos líneas");
        assertThat(t.categorias()).containsExactly("Trabajo", "Amigos");
    }

    @Test
    void vcard40VariasTarjetasYCasosRaros() {
        String vcf = """
                \uFEFFBEGIN:VCARD
                VERSION:4.0
                FN:Empresa\\; S.A.
                TEL;VALUE=uri;TYPE=cell:tel:+57-300-111-2233
                BDAY:--0415
                END:VCARD
                basura fuera de una tarjeta
                BEGIN:VCARD
                VERSION:3.0
                ORG:Ferretería El Tornillo
                BDAY:1985-07-20T00:00:00Z
                END:VCARD
                """;
        List<Vcard.Tarjeta> tarjetas = Vcard.leer(vcf);
        assertThat(tarjetas).hasSize(2);
        assertThat(tarjetas.get(0).nombre()).isEqualTo("Empresa; S.A.");
        assertThat(tarjetas.get(0).telefono()).isEqualTo("+57-300-111-2233");
        assertThat(tarjetas.get(0).cumpleanos()).isNull();
        assertThat(tarjetas.get(1).nombre()).isEqualTo("Ferretería El Tornillo");
        assertThat(tarjetas.get(1).cumpleanos()).isEqualTo("1985-07-20");
    }

    @Test
    void loQueExportaLaAgendaSeLeeIgual() {
        String vcf = "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Zoe\\, la de \"arriba\"\r\nN:Zoe\\, la de \"arriba\";;;;\r\n"
                + "NOTE:uno\\ndos\r\nEND:VCARD\r\n";
        Vcard.Tarjeta t = Vcard.leer(vcf).getFirst();
        assertThat(t.nombre()).isEqualTo("Zoe, la de \"arriba\"");
        assertThat(t.notas()).isEqualTo("uno\ndos");
    }

    @Test
    void clavesDeDuplicados() {
        assertThat(Claves.nombre("  José   PÉREZ ")).isEqualTo("jose perez");
        assertThat(Claves.telefono("+57 300 123 4567")).isEqualTo(Claves.telefono("3001234567"));
        assertThat(Claves.telefono("123")).isNull();
        assertThat(Claves.email(" Ana@Correo.COM ")).isEqualTo("ana@correo.com");
    }
}
