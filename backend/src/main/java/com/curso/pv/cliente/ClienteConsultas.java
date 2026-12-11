package com.curso.pv.cliente;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ClienteConsultas {

    @PersistenceContext
    private EntityManager em;

    public List<?> buscar(String texto) {
        return em.createNativeQuery("SELECT * FROM clientes "
                        + "WHERE (LOWER(nombre) LIKE CONCAT('%', LOWER(:texto), '%') "
                        + "OR documento LIKE CONCAT('%', :texto, '%')) "
                        + "AND activo = true ORDER BY nombre", Cliente.class)
                .setParameter("texto", texto == null ? "" : texto)
                .getResultList();
    }
}
