package com.curso.pv.venta;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VentaRepositorio extends JpaRepository<Venta, Long> {

    List<Venta> findByClienteId(Long clienteId);

    List<Venta> findByUsuarioId(Long usuarioId);

    List<Venta> findByClienteIdAndUsuarioId(Long clienteId, Long usuarioId);

    // Bloquea la fila hasta el fin de la transaccion: dos cobros simultaneos de la misma venta se hacen en fila
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Venta v where v.id = :id")
    Optional<Venta> buscarParaCobrar(@Param("id") Long id);
}