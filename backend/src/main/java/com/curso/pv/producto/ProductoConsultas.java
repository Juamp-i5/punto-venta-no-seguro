package com.curso.pv.producto;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

@Repository
public class ProductoConsultas {

    @PersistenceContext
    private EntityManager em;

    public List<?> buscar(String texto) {
        return em.createNativeQuery("SELECT * FROM productos "
                        + "WHERE (LOWER(nombre) LIKE CONCAT('%', LOWER(:texto), '%') "
                        + "OR LOWER(sku) LIKE CONCAT('%', LOWER(:texto), '%')) "
                        + "AND activo = true ORDER BY nombre", Producto.class)
                .setParameter("texto", texto == null ? "" : texto)
                .getResultList();
    }

    public List<?> buscarPorRango(BigDecimal minimo, BigDecimal maximo) {
        return em.createNativeQuery("SELECT * FROM productos "
                        + "WHERE precio >= :minimo AND precio <= :maximo "
                        + "AND activo = true ORDER BY precio DESC", Producto.class)
                .setParameter("minimo", minimo)
                .setParameter("maximo", maximo)
                .getResultList();
    }

    public Producto porSku(String sku) {
        List<?> resultado = em.createNativeQuery("SELECT * FROM productos WHERE LOWER(sku) = :sku", Producto.class)
                .setParameter("sku", sku == null ? "" : sku.toLowerCase(Locale.ROOT))
                .getResultList();
        return resultado.isEmpty() ? null : (Producto) resultado.get(0);
    }
}
