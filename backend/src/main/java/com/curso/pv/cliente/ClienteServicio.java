package com.curso.pv.cliente;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.security.UsuarioActual;

@Service
public class ClienteServicio {

    private final ClienteRepositorio repositorio;
    private final ClienteConsultasInseguras consultas;
    private final ServicioAuditoria auditoria;
    private final UsuarioActual usuarioActual;

    public ClienteServicio(ClienteRepositorio repositorio,
                           ClienteConsultasInseguras consultas,
                           ServicioAuditoria auditoria,
                           UsuarioActual usuarioActual) {
        this.repositorio = repositorio;
        this.consultas = consultas;
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
    }

    @Transactional(readOnly = true)
    public List<Cliente> listar() {
        return repositorio.findAll();
    }

    // VULNERABILIDAD (SQLi): el texto se concatena en la consulta nativa
    @Transactional(readOnly = true)
    public List<?> buscar(String texto) {
        return consultas.buscar(texto);
    }

    @Transactional(readOnly = true)
    public Cliente obtener(Long id) {
        return repositorio.findById(id).orElse(null);
    }

    @Transactional
    public Cliente crear(ClienteRequestDTO datos) {
        Cliente cliente = new Cliente();
        copiar(datos, cliente);
        Cliente guardado = repositorio.save(cliente);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CREAR", "CLIENTE",
                guardado.getId(), datos);
        return guardado;
    }

    @Transactional
    public Cliente actualizar(Long id, ClienteRequestDTO datos) {
        Cliente existente = repositorio.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        copiar(datos, existente);
        Cliente guardado = repositorio.save(existente);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ACTUALIZAR", "CLIENTE", id, datos);
        return guardado;
    }

    @Transactional
    public void eliminar(Long id) {
        repositorio.deleteById(id);
        auditoria.registrar(usuarioActual.id(), usernameActual(), "ELIMINAR", "CLIENTE", id,
                Map.of("id", id));
    }

    private static void copiar(ClienteRequestDTO datos, Cliente cliente) {
        cliente.setDocumento(datos.documento());
        cliente.setNombre(datos.nombre());
        cliente.setEmail(datos.email());
        cliente.setTelefono(datos.telefono());
        cliente.setDireccion(datos.direccion());
        cliente.setActivo(datos.activo() == null || datos.activo());
    }

    private String usernameActual() {
        return usuarioActual.username();
    }
}