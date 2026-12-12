package com.curso.pv.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UsuarioRequestDTO(
        @NotBlank
        @Size(max = 50)
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "El usuario solo admite letras, numeros, punto, guion y guion bajo")
        String username,
        @Size(max = 72) String password,
        @NotBlank
        @Size(max = 100)
        @Pattern(regexp = "^[^<>]*$", message = "El nombre no puede contener caracteres HTML")
        String nombre,
        @Email(message = "Email no valido")
        @Size(max = 120)
        String email,
        @Pattern(regexp = "ADMIN|VENDEDOR", message = "El rol solo puede ser ADMIN o VENDEDOR")
        String rol,
        Boolean activo
) {
}
