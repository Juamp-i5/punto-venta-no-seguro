package com.curso.pv.usuario;

import com.curso.pv.security.UsuarioActual;
import com.curso.pv.log.ServicioAuditoria;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class UsuarioServicio {

    private final UsuarioRepositorio repositorio;
    private final UsuarioConsultas consultas;
    private final ServicioAuditoria auditoria;
    private final UsuarioActual usuarioActual;
    private final PasswordEncoder codificador;

    public UsuarioServicio(UsuarioRepositorio repositorio,
                           UsuarioConsultas consultas,
                           ServicioAuditoria auditoria,
                           UsuarioActual usuarioActual,
                           PasswordEncoder codificador) {
        this.repositorio = repositorio;
        this.consultas = consultas;
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
        this.codificador = codificador;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return repositorio.findAll();
    }

    @Transactional(readOnly = true)
    public List<?> buscar(String texto) {
        return consultas.buscar(texto);
    }

    @Transactional(readOnly = true)
    public List<?> porRol(String rol) {
        return consultas.porRol(rol);
    }

    @Transactional(readOnly = true)
    public Usuario obtener(Long id) {
        return repositorio.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no existe"));
    }

    @Transactional
    public Usuario crear(UsuarioRequestDTO datos) {
        if (datos.password() == null || datos.password().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contrasena es obligatoria");
        }
        Usuario usuario = new Usuario();
        copiar(datos, usuario);
        usuario.setPassword(codificador.encode(datos.password()));
        Usuario guardado = repositorio.save(usuario);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CREAR", "USUARIO",
                guardado.getId(), detalleDe(guardado));
        return guardado;
    }

    @Transactional
    public Usuario actualizar(Long id, UsuarioRequestDTO datos) {
        Usuario existente = repositorio.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        copiar(datos, existente);
        if (datos.password() != null && !datos.password().isBlank()) {
            existente.setPassword(codificador.encode(datos.password()));
        }
        Usuario guardado = repositorio.save(existente);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ACTUALIZAR", "USUARIO", id,
                detalleDe(guardado));
        return guardado;
    }

    private static void copiar(UsuarioRequestDTO datos, Usuario usuario) {
        usuario.setUsername(datos.username());
        usuario.setNombre(datos.nombre());
        usuario.setEmail(datos.email());
        if (datos.rol() != null) {
            usuario.setRol(datos.rol());
        }
        if (datos.activo() != null) {
            usuario.setActivo(datos.activo());
        }
    }

    @Transactional
    public void eliminar(Long id) {
        repositorio.deleteById(id);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ELIMINAR", "USUARIO", id, Map.of("id", id));
    }

    @Transactional
    public void cambiarPassword(Long id, String nuevaPassword) {
        Usuario usuario = repositorio.findById(id).orElse(null);
        if (usuario == null) {
            return;
        }
        usuario.setPassword(codificador.encode(nuevaPassword));
        repositorio.save(usuario);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CAMBIAR_PASSWORD", "USUARIO", id,
                Map.of("id", id));
    }

    // Detalle para la auditoria: nunca incluye la contrasena
    private Map<String, Object> detalleDe(Usuario usuario) {
        Map<String, Object> detalle = new HashMap<>();
        detalle.put("username", usuario.getUsername());
        detalle.put("rol", usuario.getRol());
        detalle.put("activo", usuario.getActivo());
        return detalle;
    }
}