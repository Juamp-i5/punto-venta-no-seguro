package com.curso.pv.producto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rojo con la version anterior (nombre del cliente concatenado a la ruta); verde con AlmacenImagenes. */
class PathTraversalTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    @TempDir
    Path raiz;

    @Test
    void unNombreConPuntosNoSaleDelDirectorioDeSubidas() throws Exception {
        Path subidas = raiz.resolve("uploads");

        Path guardada = AlmacenImagenes.guardar(
                new MockMultipartFile("imagen", "../../fuera.png", "image/png", PNG), subidas);

        assertEquals(subidas.toAbsolutePath().normalize(), guardada.getParent());
        assertFalse(Files.exists(raiz.resolve("fuera.png")));
        assertFalse(guardada.getFileName().toString().contains("fuera"));
    }

    @Test
    void laExtensionSaleDelContenidoYNoDelNombre() {
        Path guardada = AlmacenImagenes.guardar(
                new MockMultipartFile("imagen", "shell.jsp", "application/octet-stream", PNG), raiz);

        assertTrue(guardada.getFileName().toString().endsWith(".png"));
    }

    @Test
    void rechazaUnArchivoQueNoEsImagenAunqueDigaPng() {
        byte[] html = "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8);

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> AlmacenImagenes.guardar(
                new MockMultipartFile("imagen", "foto.png", "image/png", html), raiz));

        assertEquals(400, error.getStatusCode().value());
        assertEquals(0, raiz.toFile().list().length);
    }

    @Test
    void rechazaUnaImagenDeMasDe2Mb() {
        byte[] grande = Arrays.copyOf(PNG, (int) AlmacenImagenes.TAMANO_MAXIMO + 1);

        assertThrows(ResponseStatusException.class, () -> AlmacenImagenes.guardar(
                new MockMultipartFile("imagen", "grande.png", "image/png", grande), raiz));
    }

    @Test
    void aceptaJpgPngYWebp() {
        assertEquals(".jpg", AlmacenImagenes.extensionPorFirma(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}));
        assertEquals(".png", AlmacenImagenes.extensionPorFirma(PNG));
        assertEquals(".webp", AlmacenImagenes.extensionPorFirma("RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1)));
    }
}
