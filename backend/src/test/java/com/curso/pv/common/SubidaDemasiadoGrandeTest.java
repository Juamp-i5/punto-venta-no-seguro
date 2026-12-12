package com.curso.pv.common;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.servlet.autoconfigure.MultipartAutoConfiguration;
import org.springframework.boot.tomcat.autoconfigure.servlet.TomcatServletWebServerAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Con Tomcat real: MockMvc no aplica spring.servlet.multipart.max-file-size
@SpringBootTest(
        classes = SubidaDemasiadoGrandeTest.Aplicacion.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.servlet.multipart.max-file-size=2MB",
                "spring.servlet.multipart.max-request-size=3MB"
        })
class SubidaDemasiadoGrandeTest {

    @LocalServerPort
    int puerto;

    @Test
    void unArchivoDeMasDe2MbResponde413ConUnMensajeClaro() throws Exception {
        byte[] archivo = new byte[2 * 1024 * 1024 + 1];
        String limite = "----limite";
        ByteArrayOutputStream cuerpo = new ByteArrayOutputStream();
        cuerpo.write(("--" + limite + "\r\nContent-Disposition: form-data; name=\"imagen\"; filename=\"a.png\"\r\n"
                + "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        cuerpo.write(archivo);
        cuerpo.write(("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpResponse<String> respuesta = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/subir"))
                        .header("Content-Type", "multipart/form-data; boundary=" + limite)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(cuerpo.toByteArray()))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(413, respuesta.statusCode());
        assertTrue(respuesta.body().contains("La imagen no puede pesar más de 2 MB"));
    }

    @SpringBootConfiguration
    @ImportAutoConfiguration({PropertyPlaceholderAutoConfiguration.class, TomcatServletWebServerAutoConfiguration.class,
            DispatcherServletAutoConfiguration.class, WebMvcAutoConfiguration.class, MultipartAutoConfiguration.class,
            HttpMessageConvertersAutoConfiguration.class, JacksonAutoConfiguration.class})
    @Import({ManejadorGlobalDeErrores.class, Aplicacion.Subida.class})
    static class Aplicacion {

        @RestController
        static class Subida {
            @PostMapping("/subir")
            String subir(@RequestPart("imagen") MultipartFile imagen) {
                return "ok";
            }
        }
    }
}
