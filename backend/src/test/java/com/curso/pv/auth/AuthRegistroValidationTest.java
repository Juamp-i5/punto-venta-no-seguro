package com.curso.pv.auth;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthRegistroValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rechazaUsernameConHtml() {
        RegistroRequestDTO dto = dto("<img src=x onerror=alert(1)>");

        var errores = validator.validate(dto);

        assertTrue(errores.stream().anyMatch(e -> e.getPropertyPath().toString().equals("username")));
    }

    @Test
    void rechazaUsernameConEspacios() {
        RegistroRequestDTO dto = dto("usuario malicioso");

        var errores = validator.validate(dto);

        assertTrue(errores.stream().anyMatch(e -> e.getPropertyPath().toString().equals("username")));
    }

    @Test
    void aceptaUsernameSeguro() {
        assertFalse(validator.validate(dto("vendedor")).iterator().hasNext());
    }

    private RegistroRequestDTO dto(String username) {
        return new RegistroRequestDTO(username, "password", "Nombre", "x@x.local");
    }
}
