package com.curso.pv.producto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CategoriaValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rechazaDescripcionConHtml() {
        Categoria categoria = categoriaValida();
        categoria.setDescripcion("<script>alert(1)</script>");

        var errores = validator.validate(categoria);

        assertTrue(errores.stream().anyMatch(e -> e.getPropertyPath().toString().equals("descripcion")));
    }

    @Test
    void aceptaDescripcionSinHtml() {
        assertFalse(validator.validate(categoriaValida()).iterator().hasNext());
    }

    private Categoria categoriaValida() {
        Categoria categoria = new Categoria();
        categoria.setNombre("Bebidas");
        categoria.setDescripcion("Gaseosas y jugos");
        return categoria;
    }
}
