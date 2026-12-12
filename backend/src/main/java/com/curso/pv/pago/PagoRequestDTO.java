package com.curso.pv.pago;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PagoRequestDTO(
        @NotNull @Positive Long ventaId,
        @Pattern(regexp = "TARJETA|EFECTIVO|TRANSFERENCIA", message = "Metodo de pago no valido")
        String metodo,
        @Size(max = 100)
        @Pattern(regexp = "^[^<>]*$", message = "El titular no puede contener caracteres HTML")
        String titular,
        @Pattern(regexp = "^$|^[0-9 -]{12,23}$", message = "Numero de tarjeta no valido")
        String numeroTarjeta,
        @Pattern(regexp = "^$|^(0[1-9]|1[0-2])/[0-9]{2}$", message = "La fecha de vencimiento debe ser MM/AA")
        String fechaVencimiento
) {
}
