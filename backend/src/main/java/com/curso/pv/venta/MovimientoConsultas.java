package com.curso.pv.venta;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public class MovimientoConsultas {

    @PersistenceContext
    private EntityManager em;

    public List<?> buscar(String tipo, LocalDateTime desde) {
        return em.createNativeQuery("SELECT * FROM movimientos_inventario "
                        + "WHERE (:todos = true OR tipo = :tipo) "
                        + "AND registrado_en >= :desde "
                        + "ORDER BY registrado_en DESC", MovimientoInventario.class)
                .setParameter("todos", tipo == null)
                .setParameter("tipo", tipo == null ? "" : tipo)
                .setParameter("desde", desde)
                .getResultList();
    }
}
