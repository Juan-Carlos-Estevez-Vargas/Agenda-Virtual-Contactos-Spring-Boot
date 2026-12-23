package com.estevez.agenda.servicio;

import com.estevez.agenda.dominio.Grupo;
import com.estevez.agenda.dominio.RecursoNoEncontradoException;
import com.estevez.agenda.dominio.ReglaNegocioException;
import com.estevez.agenda.repositorio.GrupoRepository;
import com.estevez.agenda.repositorio.GrupoRepository.GrupoConTotal;
import com.estevez.agenda.repositorio.UsuarioRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Grupos propios de cada usuario. */
@Service
@Transactional
public class GrupoService {

    /** Límite por cuenta, para que nadie llene la base de grupos. */
    static final int MAX_GRUPOS = 50;

    private final GrupoRepository grupos;
    private final UsuarioRepository usuarios;

    public GrupoService(GrupoRepository grupos, UsuarioRepository usuarios) {
        this.grupos = grupos;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<Grupo> listar(Long usuarioId) {
        return grupos.findByUsuarioIdOrderByNombreAsc(usuarioId);
    }

    @Transactional(readOnly = true)
    public List<GrupoConTotal> resumen(Long usuarioId) {
        return grupos.resumen(usuarioId);
    }

    @Transactional(readOnly = true)
    public Grupo buscar(Long usuarioId, Long grupoId) {
        return grupos.findByIdAndUsuarioId(grupoId, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Grupo no encontrado"));
    }

    public Grupo crear(Long usuarioId, String nombre) {
        String limpio = validarNombre(usuarioId, nombre, null);
        if (grupos.countByUsuarioId(usuarioId) >= MAX_GRUPOS) {
            throw new ReglaNegocioException("nombre", "Puedes tener hasta " + MAX_GRUPOS + " grupos.");
        }
        return grupos.save(new Grupo(usuarios.getReferenceById(usuarioId), limpio));
    }

    /** Busca un grupo por nombre o lo crea (para la importación). */
    public Grupo buscarOCrear(Long usuarioId, String nombre) {
        String limpio = Texto.limpiar(nombre);
        return grupos.findByUsuarioIdAndNombreIgnoreCase(usuarioId, limpio).orElseGet(() -> crear(usuarioId, limpio));
    }

    public Grupo renombrar(Long usuarioId, Long grupoId, String nombre) {
        Grupo grupo = buscar(usuarioId, grupoId);
        grupo.setNombre(validarNombre(usuarioId, nombre, grupoId));
        return grupo;
    }

    /** Borra el grupo. Sus contactos no se borran: solo salen del grupo. */
    public void eliminar(Long usuarioId, Long grupoId) {
        grupos.delete(buscar(usuarioId, grupoId));
    }

    private String validarNombre(Long usuarioId, String nombre, Long grupoId) {
        String limpio = Texto.limpiar(nombre);
        if (limpio == null || limpio.length() > 40) {
            throw new ReglaNegocioException("nombre", "El nombre debe tener entre 1 y 40 caracteres.");
        }
        boolean repetido = grupoId == null
                ? grupos.existsByUsuarioIdAndNombreIgnoreCase(usuarioId, limpio)
                : grupos.existsByUsuarioIdAndNombreIgnoreCaseAndIdNot(usuarioId, limpio, grupoId);
        if (repetido) {
            throw new ReglaNegocioException("nombre", "Ya tienes un grupo con ese nombre.");
        }
        return limpio;
    }
}
