package com.curso.pv.integracion;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IntegracionSsrfTest {

    @Test
    void rechazaUrlInternaYNoDevuelveSuContenido() throws Exception {
        HttpServer interno = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        interno.createContext("/", intercambio -> {
            byte[] cuerpo = "SECRETO-INTERNO".getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(200, cuerpo.length);
            intercambio.getResponseBody().write(cuerpo);
            intercambio.close();
        });
        interno.start();

        try {
            MockMvc mvc = MockMvcBuilders
                    .standaloneSetup(new IntegracionControlador(new IntegracionServicio()))
                    .build();

            String urlInterna = "http://localhost:" + interno.getAddress().getPort() + "/";

            mvc.perform(post("/api/integraciones/consultar-url").param("url", urlInterna))
                    .andExpect(jsonPath("$.estado").value("RECHAZADO"))
                    .andExpect(content().string(not(containsString("SECRETO-INTERNO"))));
        } finally {
            interno.stop(0);
        }
    }

    @Test
    void enviarRechazaUrlInternaYNoLlegaAlServicio() throws Exception {
        AtomicInteger peticionesRecibidas = new AtomicInteger();
        HttpServer interno = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        interno.createContext("/", intercambio -> {
            peticionesRecibidas.incrementAndGet();
            byte[] cuerpo = "SECRETO-INTERNO".getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(200, cuerpo.length);
            intercambio.getResponseBody().write(cuerpo);
            intercambio.close();
        });
        interno.start();

        try {
            MockMvc mvc = MockMvcBuilders
                    .standaloneSetup(new IntegracionControlador(new IntegracionServicio()))
                    .build();

            String urlInterna = "http://localhost:" + interno.getAddress().getPort() + "/";

            mvc.perform(post("/api/integraciones/enviar").param("url", urlInterna)
                            .contentType(APPLICATION_JSON).content("{}"))
                    .andExpect(jsonPath("$.estado").value("RECHAZADO"))
                    .andExpect(content().string(not(containsString("SECRETO-INTERNO"))));

            assertEquals(0, peticionesRecibidas.get(),
                    "El servidor no debe enviar ninguna petición al servicio interno");
        } finally {
            interno.stop(0);
        }
    }

    @Test
    void verificarHostYaNoExiste() throws Exception {
        MockMvc mvc = MockMvcBuilders
                .standaloneSetup(new IntegracionControlador(new IntegracionServicio()))
                .build();

        mvc.perform(get("/api/integraciones/verificar-host")
                        .param("host", "127.0.0.1").param("puerto", "3306"))
                .andExpect(status().isNotFound());
    }
}
