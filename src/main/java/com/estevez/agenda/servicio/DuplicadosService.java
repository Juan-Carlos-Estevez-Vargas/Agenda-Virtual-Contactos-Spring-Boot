package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Contacto;
import com.estevez.agenda.dominio.FotoContacto;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.repositorio.ContactoRepository;
import com.estevez.agenda.repositorio.FotoContactoRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Encuentra contactos repetidos y los fusiona en uno.
 *
 * <p>Dos contactos van al mismo grupo si comparten teléfono (últimos 10
 * dígitos), correo o nombre (sin tildes ni mayúsculas). La persona elige qué
 * grupos fusionar: nada se fusiona solo.
 */
@Service
@Transactional
public class DuplicadosService {

    static final int MAX_NOTAS = 500;

    private final ContactoService contactos;
    private final ContactoRepository repositorio;
    private final FotoContactoRepository fotos;
    private final Clock reloj;

    public DuplicadosService(
            ContactoService contactos, ContactoRepository repositorio, FotoContactoRepository fotos, Clock reloj) {
        this.contactos = contactos;
        this.repositorio = repositorio;
        this.fotos = fotos;
        this.reloj = reloj;
    }

    /** Un grupo de posibles duplicados y por qué se juntaron. */
    public record Grupo(List<Contacto> contactos, Set<String> motivos) {}

    @Transactional(readOnly = true)
    public List<Grupo> buscar(Long usuarioId) {
        List<Contacto> todos = contactos.todos(usuarioId);
        UnionFind uf = new UnionFind(todos.size());
        Map<Integer, Set<String>> motivosPorRaiz = new HashMap<>();
        List<int[]> uniones = new ArrayList<>();
        List<String> motivoDeUnion = new ArrayList<>();
        unir(todos, c -> Claves.telefono(c.getTelefono()), "mismo teléfono", uniones, motivoDeUnion);
        unir(todos, c -> Claves.email(c.getEmail()), "mismo correo", uniones, motivoDeUnion);
        unir(todos, c -> Claves.nombre(c.getNombre()), "mismo nombre", uniones, motivoDeUnion);
        for (int[] u : uniones) {
            uf.unir(u[0], u[1]);
        }
        for (int i = 0; i < uniones.size(); i++) {
            motivosPorRaiz
                    .computeIfAbsent(uf.raiz(uniones.get(i)[0]), k -> new LinkedHashSet<>())
                    .add(motivoDeUnion.get(i));
        }
        Map<Integer, List<Contacto>> porRaiz = new LinkedHashMap<>();
        for (int i = 0; i < todos.size(); i++) {
            porRaiz.computeIfAbsent(uf.raiz(i), k -> new ArrayList<>()).add(todos.get(i));
        }
        return porRaiz.entrySet().stream()
                .filter(e -> e.getValue().size() > 1)
                .map(e -> new Grupo(
                        e.getValue().stream()
                                .sorted(Comparator.comparing(DuplicadosService::completitud)
                                        .reversed()
                                        .thenComparing(Contacto::getId))
                                .toList(),
                        motivosPorRaiz.getOrDefault(e.getKey(), Set.of())))
                .sorted(Comparator.comparing(g -> g.contactos().get(0).getNombre()))
                .toList();
    }

    @Transactional(readOnly = true)
    public int contar(Long usuarioId) {
        return buscar(usuarioId).size();
    }

    /**
     * Fusiona {@code otros} en {@code principalId}: completa los datos que le
     * falten al principal, junta las notas, conserva el favorito y la foto, y
     * borra los demás. Todos deben ser de la persona (si no, 404).
     */
    public Contacto fusionar(Long usuarioId, Long principalId, List<Long> otrosIds) {
        Contacto principal = contactos.buscar(usuarioId, principalId);
        List<Contacto> otros = otrosIds.stream()
                .distinct()
                .filter(id -> !id.equals(principalId))
                .map(id -> contactos.buscar(usuarioId, id))
                .toList();
        if (otros.isEmpty()) {
            throw new ReglaNegocioException(null, "Elige al menos dos contactos para fusionar.");
        }
        List<String> notas = new ArrayList<>();
        if (principal.getNotas() != null) {
            notas.add(principal.getNotas());
        }
        for (Contacto otro : otros) {
            if (principal.getTelefono() == null) {
                principal.setTelefono(otro.getTelefono());
            }
            if (principal.getEmail() == null) {
                principal.setEmail(otro.getEmail());
            }
            if (principal.getFechaNacimiento() == null) {
                principal.setFechaNacimiento(otro.getFechaNacimiento());
            }
            if (principal.getDireccion() == null) {
                principal.setDireccion(otro.getDireccion());
            }
            if (principal.getGrupo() == null) {
                principal.setGrupo(otro.getGrupo());
            }
            if (otro.isFavorito()) {
                principal.setFavorito(true);
            }
            if (otro.getNotas() != null && !notas.contains(otro.getNotas())) {
                notas.add(otro.getNotas());
            }
            if (!principal.isConFoto() && otro.isConFoto()) {
                Optional<FotoContacto> foto = fotos.findById(otro.getId());
                if (foto.isPresent()) {
                    fotos.save(
                            new FotoContacto(principal.getId(), foto.get().getContenido(), LocalDateTime.now(reloj)));
                    principal.setConFoto(true);
                }
            }
        }
        String juntas = String.join("\n", notas);
        principal.setNotas(
                juntas.isEmpty() ? null : juntas.length() > MAX_NOTAS ? juntas.substring(0, MAX_NOTAS) : juntas);
        repositorio.deleteAll(otros);
        return principal;
    }

    /** Cuántos campos tiene llenos: el más completo queda como principal sugerido. */
    static int completitud(Contacto c) {
        int n = 0;
        for (Object campo : new Object[] {
            c.getTelefono(), c.getEmail(), c.getFechaNacimiento(), c.getDireccion(), c.getNotas(), c.getGrupo()
        }) {
            if (campo != null) {
                n++;
            }
        }
        return n + (c.isConFoto() ? 1 : 0) + (c.isFavorito() ? 1 : 0);
    }

    private static void unir(
            List<Contacto> todos,
            Function<Contacto, String> clave,
            String motivo,
            List<int[]> uniones,
            List<String> motivos) {
        Map<String, Integer> primero = new HashMap<>();
        for (int i = 0; i < todos.size(); i++) {
            String k = clave.apply(todos.get(i));
            if (k == null) {
                continue;
            }
            Integer anterior = primero.putIfAbsent(k, i);
            if (anterior != null) {
                uniones.add(new int[] {anterior, i});
                motivos.add(motivo);
            }
        }
    }

    private static final class UnionFind {

        private final int[] padre;

        UnionFind(int n) {
            padre = new int[n];
            for (int i = 0; i < n; i++) {
                padre[i] = i;
            }
        }

        int raiz(int i) {
            while (padre[i] != i) {
                padre[i] = padre[padre[i]];
                i = padre[i];
            }
            return i;
        }

        void unir(int a, int b) {
            padre[raiz(a)] = raiz(b);
        }
    }
}
