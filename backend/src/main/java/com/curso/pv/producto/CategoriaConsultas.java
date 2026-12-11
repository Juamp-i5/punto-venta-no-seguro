package com.curso.pv.producto;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class CategoriaConsultas {

    @PersistenceContext
    private EntityManager em;

    public List<?> buscar(String texto) {
        return em.createNativeQuery("SELECT * FROM categorias "
                        + "WHERE LOWER(nombre) LIKE CONCAT('%', LOWER(:texto), '%') ORDER BY nombre", Categoria.class)
                .setParameter("texto", texto == null ? "" : texto)
                .getResultList();
    }
}
