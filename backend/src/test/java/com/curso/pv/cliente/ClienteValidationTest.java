package com.curso.pv.cliente;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClienteValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rechazaNombreConHtml() {
        Cliente cliente = clienteValido();
        cliente.setNombre("<img src=x onerror=alert(1)>");

        var errores = validator.validate(cliente);

        assertTrue(errores.stream().anyMatch(e -> e.getPropertyPath().toString().equals("nombre")));
    }

    @Test
    void aceptaNombreSinHtml() {
        assertFalse(validator.validate(clienteValido()).iterator().hasNext());
    }

    private Cliente clienteValido() {
        Cliente cliente = new Cliente();
        cliente.setDocumento("DNI-1");
        cliente.setNombre("Maria Gomez");
        return cliente;
    }
}
