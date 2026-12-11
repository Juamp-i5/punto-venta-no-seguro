package com.curso.pv.producto;

import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

/** El nombre lo genera el servidor y el tipo se decide por los bytes, no por el nombre ni el Content-Type. */
final class AlmacenImagenes {

    static final long TAMANO_MAXIMO = 2L * 1024 * 1024;

    private AlmacenImagenes() {
    }

    static Path guardar(MultipartFile imagen, Path directorio) {
        if (imagen.getSize() > TAMANO_MAXIMO) {
            throw invalida();
        }
        try {
            byte[] contenido = imagen.getBytes();
            String extension = extensionPorFirma(contenido);
            if (extension == null) {
                throw invalida();
            }
            Path base = directorio.toAbsolutePath().normalize();
            Path destino = base.resolve(UUID.randomUUID() + extension).normalize();
            if (!destino.startsWith(base)) {
                throw invalida();
            }
            Files.createDirectories(base);
            Files.write(destino, contenido, StandardOpenOption.CREATE_NEW);
            return destino;
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo guardar la imagen", error);
        }
    }

    static String extensionPorFirma(byte[] b) {
        if (empiezaCon(b, 0xFF, 0xD8, 0xFF)) {
            return ".jpg";
        }
        if (empiezaCon(b, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return ".png";
        }
        if (b.length >= 12 && empiezaCon(b, 'R', 'I', 'F', 'F')
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return ".webp";
        }
        return null;
    }

    private static boolean empiezaCon(byte[] b, int... firma) {
        if (b.length < firma.length) {
            return false;
        }
        for (int i = 0; i < firma.length; i++) {
            if ((b[i] & 0xFF) != firma[i]) {
                return false;
            }
        }
        return true;
    }

    private static ResponseStatusException invalida() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "La imagen debe ser JPG, PNG o WEBP de hasta 2 MB");
    }
}
