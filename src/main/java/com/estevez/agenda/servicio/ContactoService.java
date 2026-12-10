package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.formulario.ContactoForm;
import com.estevez.agenda.repositorio.ContactoRepository;
import com.estevez.agenda.repositorio.UsuarioRepository;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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

    public ContactoService(ContactoRepository contactos, UsuarioRepository usuarios, GrupoService grupos) {
        this.contactos = contactos;
        this.usuarios = usuarios;
        this.grupos = grupos;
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
        if (filtro.grupoId() != null) {
            grupos.buscar(usuarioId, filtro.grupoId()); // 404 si el grupo no es suyo
        }
        PageRequest pageable = PageRequest.of(Math.max(pagina, 0), TAMANO_PAGINA, filtro.orden().sort);
        return contactos.buscar(
                usuarioId, filtro.grupoId(), filtro.soloFavoritos(), Texto.patronLike(filtro.busqueda()), pageable);
    }

    @Transactional(readOnly = true)
    public Contacto buscar(Long usuarioId, Long contactoId) {
        return contactos
                .findByIdAndUsuarioId(contactoId, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Contacto no encontrado"));
    }

    @Transactional(readOnly = true)
    public List<Contacto> todos(Long usuarioId) {
        return contactos.findByUsuarioId(usuarioId, Sort.by("nombre"));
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

    public void eliminar(Long usuarioId, Long contactoId) {
        contactos.delete(buscar(usuarioId, contactoId));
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
        // El grupo debe ser del mismo usuario: si no, 404.
        contacto.setGrupo(form.getGrupoId() == null ? null : grupos.buscar(usuarioId, form.getGrupoId()));
    }
}
