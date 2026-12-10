package com.curso.pv.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ConfiguracionEliminadaTest {

    @Test
    void noExisteElControladorQueVolcabaLaConfiguracion() {
        assertFalse(Files.exists(Path.of("src/main/java/com/curso/pv/config/ConfiguracionControlador.java")),
                "Todavia existe el controlador de /api/configuracion y /api/diagnostico");
    }

    @Test
    void elSeedNoInsertaConfiguracion() throws Exception {
        String seed = Files.readString(Path.of("../database/seed.sql"));

        assertTrue(seed.contains("INSERT INTO usuarios"), "No se leyo el seed correcto");
        assertFalse(seed.contains("INSERT INTO configuracion"),
                "El seed todavia inserta filas en configuracion");
    }
}
