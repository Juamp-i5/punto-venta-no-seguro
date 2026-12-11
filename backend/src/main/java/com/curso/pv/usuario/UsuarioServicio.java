package com.curso.pv.usuario;

import com.curso.pv.security.UsuarioActual;
import com.curso.pv.log.ServicioAuditoria;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class UsuarioServicio {

    private final UsuarioRepositorio repositorio;
    private final UsuarioConsultasInseguras consultas;
    private final ServicioAuditoria auditoria;
    private final UsuarioActual usuarioActual;
    private final PasswordEncoder codificador;

    public UsuarioServicio(UsuarioRepositorio repositorio,
                           UsuarioConsultasInseguras consultas,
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
        // VULNERABILIDAD (SQLi)
        return consultas.buscar(texto);
    }

    @Transactional(readOnly = true)
    public List<?> porRol(String rol) {
        return consultas.porRol(rol);
    }

    @Transactional(readOnly = true)
    public Usuario obtener(Long id) {
        return repositorio.findById(id).orElse(null);
    }

    @Transactional
    public Usuario crear(Usuario usuario) {
        // VULNERABILIDAD: no se sanea ningun campo
        // Se guarda solo el hash BCrypt (ADR 002)
        if (usuario.getPassword() != null) {
            usuario.setPassword(codificador.encode(usuario.getPassword()));
        }
        Usuario guardado = repositorio.save(usuario);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CREAR", "USUARIO",
                guardado.getId(), detalleDe(guardado));
        return guardado;
    }

    @Transactional
    public Usuario actualizar(Long id, Usuario datos) {
        Usuario existente = repositorio.findById(id).orElse(null);
        if (existente == null) {
            return null;
        }
        existente.setUsername(datos.getUsername());
        // La API ya no devuelve la contrasena: si no llega una nueva se conserva la actual
        if (datos.getPassword() != null && !datos.getPassword().isBlank()) {
            existente.setPassword(codificador.encode(datos.getPassword()));
        }
        existente.setNombre(datos.getNombre());
        existente.setEmail(datos.getEmail());
        // VULNERABILIDAD (BAC): cualquiera puede cambiar el rol de otro usuario
        // sin comprobar que sea administrador ni que el id le pertenezca
        existente.setRol(datos.getRol());
        existente.setActivo(datos.getActivo());
        Usuario guardado = repositorio.save(existente);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ACTUALIZAR", "USUARIO", id,
                detalleDe(guardado));
        return guardado;
    }

    @Transactional
    public void eliminar(Long id) {
        // VULNERABILIDAD: no se valida que exista ni que el usuario tenga permisos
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