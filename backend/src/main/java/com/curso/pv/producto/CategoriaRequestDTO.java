package com.curso.pv.producto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoriaRequestDTO(
        @NotBlank
        @Size(max = 100)
        @Pattern(regexp = "^[^<>]*$", message = "El nombre no puede contener caracteres HTML")
        String nombre,
        @Size(max = 255)
        @Pattern(regexp = "^[^<>]*$", message = "La descripcion no puede contener caracteres HTML")
        String descripcion
) {
}
