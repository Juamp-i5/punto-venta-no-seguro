package com.curso.pv.venta;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public class VentaConsultas {

    @PersistenceContext
    private EntityManager em;

    public List<?> buscar(String estado, LocalDateTime desde) {
        return em.createNativeQuery("SELECT * FROM ventas "
                        + "WHERE (:todos = true OR estado = :estado) "
                        + "AND creada_en >= :desde "
                        + "ORDER BY creada_en DESC", Venta.class)
                .setParameter("todos", estado == null)
                .setParameter("estado", estado == null ? "" : estado)
                .setParameter("desde", desde)
                .getResultList();
    }

    public List<?> porFolio(String folio) {
        return em.createNativeQuery("SELECT * FROM ventas WHERE folio LIKE CONCAT('%', :folio, '%')", Venta.class)
                .setParameter("folio", folio == null ? "" : folio)
                .getResultList();
    }
}
