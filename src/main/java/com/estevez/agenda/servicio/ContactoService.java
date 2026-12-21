package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.DatoContacto;
import com.estevez.agenda.dominio.Grupo;
import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.repositorio.ContactoRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.hibernate.Hibernate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de los contactos. Cada método recibe el id del usuario de la sesión
 * y solo trabaja con sus contactos.
 */
@Service
@Transactional
public class ContactoService {

    public static final int TAMANO_PAGINA = 10;

    /** Límite por cuenta, para que nadie llene la base. */
    static final int MAX_CONTACTOS = 5_000;

    private final ContactoRepository contactos;
    private final UsuarioRepository usuarios;
    private final GrupoService grupos;
    private final Clock reloj;

    /** Días que un contacto pasa en la papelera antes de borrarse de verdad. */
    public static final int DIAS_PAPELERA = 30;

    public ContactoService(ContactoRepository contactos, UsuarioRepository usuarios, GrupoService grupos, Clock reloj) {
        this.contactos = contactos;
        this.usuarios = usuarios;
        this.grupos = grupos;
        this.reloj = reloj;
    }

    /** Orden del listado. */
    public enum Orden {
        NOMBRE(Sort.by(Sort.Order.desc("favorito"), Sort.Order.asc("nombre"))),
        RECIENTES(Sort.by(Sort.Order.desc("creadoEn"), Sort.Order.desc("id")));

        private final Sort sort;

        Orden(Sort sort) {
            this.sort = sort;
        }

        public static Orden desde(String valor) {
            // Comparación exacta: el enlace del listado siempre manda el valor en minúsculas.
            return "recientes".equals(valor) ? RECIENTES : NOMBRE;
        }
    }

    /** Filtros del listado. Todos son opcionales. */
    public record Filtro(String busqueda, Long grupoId, boolean soloFavoritos, Orden orden) {}

    @Transactional(readOnly = true)
    public Page<Contacto> buscar(Long usuarioId, Filtro filtro, int pagina) {
        return buscar(usuarioId, filtro, pagina, TAMANO_PAGINA);
    }

    /** Igual que el listado, con el tamaño de página elegido (la API permite hasta 100). */
    @Transactional(readOnly = true)
    public Page<Contacto> buscar(Long usuarioId, Filtro filtro, int pagina, int tamano) {
        if (filtro.grupoId() != null) {
            grupos.buscar(usuarioId, filtro.grupoId()); // 404 si el grupo no es suyo
        }
        PageRequest pageable = PageRequest.of(Math.max(pagina, 0), Math.clamp(tamano, 1, 100), filtro.orden().sort);
        Page<Contacto> page = contactos.buscar(
                usuarioId, filtro.grupoId(), filtro.soloFavoritos(), Texto.patronLike(filtro.busqueda()), pageable);
        // La vista corre fuera de la transacción: carga ya las colecciones (una consulta por lote).
        page.forEach(ContactoService::cargarColecciones);
        return page;
    }

    /** Un contacto con sus grupos, teléfonos y correos ya cargados. */
    @Transactional(readOnly = true)
    public Contacto buscarCompleto(Long usuarioId, Long contactoId) {
        Contacto contacto = buscar(usuarioId, contactoId);
        cargarColecciones(contacto);
        return contacto;
    }

    private static void cargarColecciones(Contacto c) {
        Hibernate.initialize(c.getGrupos());
        Hibernate.initialize(c.getOtrosTelefonos());
        Hibernate.initialize(c.getOtrosCorreos());
    }

    @Transactional(readOnly = true)
    public Contacto buscar(Long usuarioId, Long contactoId) {
        return contactos
                .findByIdAndUsuarioId(contactoId, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Contacto no encontrado"));
    }

    @Transactional(readOnly = true)
    public List<Contacto> todos(Long usuarioId) {
        List<Contacto> todos = contactos.findByUsuarioId(usuarioId, Sort.by("nombre"));
        // Quien los usa (exportar, importar) corre fuera de la transacción.
        todos.forEach(c -> {
            Hibernate.initialize(c.getOtrosTelefonos());
            Hibernate.initialize(c.getOtrosCorreos());
        });
        return todos;
    }

    public Contacto crear(Long usuarioId, ContactoForm form) {
        if (contactos.countByUsuarioId(usuarioId) >= MAX_CONTACTOS) {
            throw new ReglaNegocioException(null, "Llegaste al máximo de " + MAX_CONTACTOS + " contactos.");
        }
        Contacto contacto = new Contacto(usuarios.getReferenceById(usuarioId));
        copiar(usuarioId, form, contacto);
        return contactos.save(contacto);
    }

    public Contacto actualizar(Long usuarioId, Long contactoId, ContactoForm form) {
        Contacto contacto = buscar(usuarioId, contactoId);
        copiar(usuarioId, form, contacto);
        return contacto;
    }

    /** Envía el contacto a la papelera (se puede recuperar durante {@link #DIAS_PAPELERA} días). */
    public Contacto eliminar(Long usuarioId, Long contactoId) {
        Contacto contacto = buscar(usuarioId, contactoId);
        contacto.setEliminadoEn(LocalDateTime.now(reloj));
        contactos.flush();
        return contacto;
    }

    @Transactional(readOnly = true)
    public List<Contacto> papelera(Long usuarioId) {
        return contactos.papelera(usuarioId);
    }

    @Transactional(readOnly = true)
    public long contarPapelera(Long usuarioId) {
        return contactos.contarPapelera(usuarioId);
    }

    public void restaurar(Long usuarioId, Long contactoId) {
        if (contactos.restaurar(contactoId, usuarioId) == 0) {
            throw new RecursoNoEncontradoException("Contacto no encontrado en la papelera");
        }
    }

    public void borrarDefinitivo(Long usuarioId, Long contactoId) {
        if (contactos.borrarDeLaPapelera(contactoId, usuarioId) == 0) {
            throw new RecursoNoEncontradoException("Contacto no encontrado en la papelera");
        }
    }

    public int vaciarPapelera(Long usuarioId) {
        return contactos.vaciarPapelera(usuarioId);
    }

    /** Cada día a las 3:30 borra de verdad lo que lleva más de 30 días en la papelera. */
    @Scheduled(cron = "0 30 3 * * *", zone = "${app.zona-horaria:America/Bogota}")
    public int purgarPapelera() {
        return contactos.purgarPapelera(LocalDateTime.now(reloj).minusDays(DIAS_PAPELERA));
    }

    /** Marca o desmarca como favorito y devuelve el estado nuevo. */
    public boolean alternarFavorito(Long usuarioId, Long contactoId) {
        Contacto contacto = buscar(usuarioId, contactoId);
        contacto.setFavorito(!contacto.isFavorito());
        return contacto.isFavorito();
    }

    /** Resumen para la página de inicio. */
    public record Resumen(
            long totalContactos,
            long totalFavoritos,
            long totalGrupos,
            List<Contacto> favoritos,
            List<Cumpleanos> cumpleanos) {}

    /** Un cumpleaños próximo: el contacto, la fecha, en cuántos días y cuántos años cumple. */
    public record Cumpleanos(Contacto contacto, LocalDate fecha, long dias, int edad) {}

    @Transactional(readOnly = true)
    public Resumen resumen(Long usuarioId, LocalDate hoy) {
        return new Resumen(
                contactos.countByUsuarioId(usuarioId),
                contactos.countByUsuarioIdAndFavoritoTrue(usuarioId),
                grupos.listar(usuarioId).size(),
                contactos.findTop6ByUsuarioIdAndFavoritoTrueOrderByNombreAsc(usuarioId),
                proximosCumpleanos(usuarioId, hoy, 30));
    }

    /** Cumpleaños de hoy a {@code dias} días, del más cercano al más lejano. */
    @Transactional(readOnly = true)
    public List<Cumpleanos> proximosCumpleanos(Long usuarioId, LocalDate hoy, int dias) {
        return contactos.findByUsuarioIdAndFechaNacimientoIsNotNull(usuarioId).stream()
                .map(c -> cumpleanos(c, hoy))
                .filter(c -> c.dias() <= dias)
                .sorted(Comparator.comparingLong(Cumpleanos::dias)
                        .thenComparing(c -> c.contacto().getNombre()))
                .toList();
    }

    static Cumpleanos cumpleanos(Contacto contacto, LocalDate hoy) {
        LocalDate nacimiento = contacto.getFechaNacimiento();
        MonthDay dia = MonthDay.from(nacimiento);
        // atYear ajusta el 29 de febrero al 28 en años no bisiestos.
        LocalDate proximo = dia.atYear(hoy.getYear());
        if (proximo.isBefore(hoy)) {
            proximo = dia.atYear(hoy.getYear() + 1);
        }
        return new Cumpleanos(
                contacto, proximo, ChronoUnit.DAYS.between(hoy, proximo), proximo.getYear() - nacimiento.getYear());
    }

    private void copiar(Long usuarioId, ContactoForm form, Contacto contacto) {
        contacto.setNombre(form.getNombre().strip());
        contacto.setTelefono(Texto.limpiar(form.getTelefono()));
        contacto.setEmail(Texto.normalizarEmail(form.getEmail()));
        contacto.setFechaNacimiento(form.getFechaNacimiento());
        contacto.setDireccion(Texto.limpiar(form.getDireccion()));
        contacto.setNotas(Texto.limpiar(form.getNotas()));
        contacto.setFavorito(form.isFavorito());
        // Cada grupo debe ser del mismo usuario: si no, 404.
        Set<Grupo> elegidos = new LinkedHashSet<>();
        form.getGrupoIds().stream()
                .filter(Objects::nonNull)
                .distinct()
                .forEach(id -> elegidos.add(grupos.buscar(usuarioId, id)));
        contacto.getGrupos().clear();
        contacto.getGrupos().addAll(elegidos);

        List<DatoContacto> telefonos = new ArrayList<>();
        for (ContactoForm.TelefonoForm t : form.getOtrosTelefonos()) {
            String valor = Texto.limpiar(t.getValor());
            if (valor != null && !valor.equals(contacto.getTelefono())) {
                telefonos.add(new DatoContacto(valor, t.getEtiqueta()));
            }
        }
        List<DatoContacto> correos = new ArrayList<>();
        for (ContactoForm.CorreoForm c : form.getOtrosCorreos()) {
            String valor = Texto.normalizarEmail(c.getValor());
            if (valor != null && !valor.equals(contacto.getEmail())) {
                correos.add(new DatoContacto(valor, c.getEtiqueta()));
            }
        }
        reemplazar(contacto.getOtrosTelefonos(), telefonos.stream().distinct().toList());
        reemplazar(contacto.getOtrosCorreos(), correos.stream().distinct().toList());
    }

    private static void reemplazar(List<DatoContacto> destino, List<DatoContacto> nuevos) {
        List<DatoContacto> limitados = nuevos.subList(0, Math.min(nuevos.size(), ContactoForm.MAX_ADICIONALES));
        destino.clear();
        destino.addAll(limitados);
    }
}
