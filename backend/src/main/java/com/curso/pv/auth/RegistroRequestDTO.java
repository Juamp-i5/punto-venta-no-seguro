package com.curso.pv.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistroRequestDTO(
        @NotBlank
        @Size(min = 3, max = 50)
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "El usuario solo admite letras, numeros, punto, guion y guion bajo")
        String username,
        @NotBlank @Size(max = 255) String password,
        @Pattern(regexp = "^[^<>]*$", message = "El nombre no puede contener caracteres HTML")
        @Size(max = 100) String nombre,
        @Size(max = 120) String email
) {
}
