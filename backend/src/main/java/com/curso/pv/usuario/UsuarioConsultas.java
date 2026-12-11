package com.curso.pv.usuario;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class UsuarioConsultas {

    @PersistenceContext
    private EntityManager em;

    public Usuario porUsername(String username) {
        List<?> resultado = em.createNativeQuery(
                        "SELECT * FROM usuarios WHERE username = :username", Usuario.class)
                .setParameter("username", username == null ? "" : username)
                .getResultList();
        return resultado.isEmpty() ? null : (Usuario) resultado.get(0);
    }

    public List<?> buscar(String texto) {
        return em.createNativeQuery("SELECT * FROM usuarios "
                        + "WHERE LOWER(nombre) LIKE CONCAT('%', LOWER(:texto), '%') "
                        + "OR LOWER(username) LIKE CONCAT('%', LOWER(:texto), '%') "
                        + "ORDER BY nombre", Usuario.class)
                .setParameter("texto", texto == null ? "" : texto)
                .getResultList();
    }

    public List<?> porRol(String rol) {
        return em.createNativeQuery(
                        "SELECT * FROM usuarios WHERE rol = :rol AND activo = true ORDER BY nombre", Usuario.class)
                .setParameter("rol", rol == null ? "" : rol)
                .getResultList();
    }
}
