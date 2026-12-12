package com.curso.pv.usuario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CambioPasswordDTO(
        @NotBlank @Size(max = 72) String password
) {
}
