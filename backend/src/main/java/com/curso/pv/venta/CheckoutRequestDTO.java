package com.curso.pv.venta;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CheckoutRequestDTO(
        @Positive Long clienteId,
        @Size(max = 500) String observaciones,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal descuento
) {
}
