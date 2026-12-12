package com.curso.pv.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.filter.CorsFilter;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Pruebas rojo/verde de CORS: fallan con setAllowedOriginPatterns(List.of("*"))
 * y pasan con origenes explicitos.
 */
class CorsConfigTest {

    @Test
    void corsPermiteSoloLosOrigenesExplicitos() throws Exception {
        CorsConfig config = new CorsConfig();
        Field campo = CorsConfig.class.getDeclaredField("origenesPermitidos");
        campo.setAccessible(true);
        campo.set(config, List.of("http://localhost:5173"));

        CorsFilter filtro = config.corsFilter();

        MockHttpServletRequest permitida = new MockHttpServletRequest("GET", "/api/salud");
        permitida.addHeader("Origin", "http://localhost:5173");
        MockHttpServletResponse respuestaPermitida = new MockHttpServletResponse();
        filtro.doFilter(permitida, respuestaPermitida, (req, res) -> { });

        assertEquals("http://localhost:5173",
                respuestaPermitida.getHeader("Access-Control-Allow-Origin"));
        assertEquals("true", respuestaPermitida.getHeader("Access-Control-Allow-Credentials"));
    }

    @Test
    void corsRechazaOrigenesNoPermitidos() throws Exception {
        CorsConfig config = new CorsConfig();
        Field campo = CorsConfig.class.getDeclaredField("origenesPermitidos");
        campo.setAccessible(true);
        campo.set(config, List.of("http://localhost:5173"));

        CorsFilter filtro = config.corsFilter();

        MockHttpServletRequest maliciosa = new MockHttpServletRequest("GET", "/api/salud");
        maliciosa.addHeader("Origin", "https://atacante.example");
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        filtro.doFilter(maliciosa, respuesta, (req, res) -> { });

        assertNull(respuesta.getHeader("Access-Control-Allow-Origin"),
                "Un origen fuera de la lista no debe recibir cabeceras CORS");
    }
}
