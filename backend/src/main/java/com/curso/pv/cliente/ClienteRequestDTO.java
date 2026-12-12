package com.curso.pv.cliente;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClienteRequestDTO(
        @NotBlank
        @Size(max = 20)
        @Pattern(regexp = "^[A-Za-z0-9-]+$", message = "El documento solo admite letras, numeros y guion")
        String documento,
        @NotBlank
        @Size(max = 120)
        @Pattern(regexp = "^[^<>]*$", message = "El nombre no puede contener caracteres HTML")
        String nombre,
        @Email(message = "Email no valido")
        @Size(max = 120)
        String email,
        @Pattern(regexp = "^$|^[0-9 +()-]{6,30}$", message = "Telefono no valido")
        String telefono,
        @Size(max = 255)
        @Pattern(regexp = "^[^<>]*$", message = "La direccion no puede contener caracteres HTML")
        String direccion,
        Boolean activo
) {
}
