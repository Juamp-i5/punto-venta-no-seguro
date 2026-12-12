package com.curso.pv.producto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ProductoRequestDTO(
        @NotBlank
        @Size(max = 40)
        @Pattern(regexp = "^[^<>]*$", message = "El SKU no puede contener caracteres HTML")
        String sku,
        @NotBlank
        @Size(max = 150)
        @Pattern(regexp = "^[^<>]*$", message = "El nombre no puede contener caracteres HTML")
        String nombre,
        @Size(max = 5000) String descripcion,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal precio,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal costo,
        @NotNull @PositiveOrZero Integer stock,
        @NotNull @PositiveOrZero Integer stockMinimo,
        @Positive Long categoriaId,
        Boolean activo
) {
}
