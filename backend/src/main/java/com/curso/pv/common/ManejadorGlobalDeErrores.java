package com.curso.pv.common;

import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

// Al cliente solo se le devuelve un mensaje generico y el codigo HTTP correcto;
// el detalle tecnico (clase, mensaje y stack trace) se queda en el log del servidor.
@RestControllerAdvice
public class ManejadorGlobalDeErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorGlobalDeErrores.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> manejarValidacion(MethodArgumentNotValidException excepcion) {
        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("error", "Datos inválidos");
        respuesta.put("detalles", excepcion.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .toList());
        return ResponseEntity.badRequest().body(respuesta);
    }

    // Mismo mensaje si falla el usuario o la contrasena, para no revelar que cuentas existen
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> manejarAutenticacion(AuthenticationException excepcion) {
        return responder(HttpStatus.UNAUTHORIZED, "Usuario o contraseña incorrectos");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, TypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> manejarPeticionInvalida(Exception excepcion) {
        return responder(HttpStatus.BAD_REQUEST, "Petición inválida");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> manejarArchivoGrande(MaxUploadSizeExceededException excepcion) {
        return responder(HttpStatus.CONTENT_TOO_LARGE, "La imagen no puede pesar más de 2 MB");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> manejarEstado(ResponseStatusException excepcion) {
        int estado = excepcion.getStatusCode().value();
        if ((estado == 400 || estado == 409) && excepcion.getReason() != null) {
            return responder(excepcion.getStatusCode(), excepcion.getReason());
        }
        return manejar(excepcion);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> manejar(Exception excepcion) {
        // Errores propios de Spring MVC (404, 405, parametro faltante...): conservan su codigo
        if (excepcion instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            return responder(error.getStatusCode(), "Petición inválida");
        }
        log.error("Error no controlado", excepcion);
        return responder(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error interno");
    }

    private ResponseEntity<Map<String, Object>> responder(HttpStatusCode estado, String mensaje) {
        return ResponseEntity.status(estado).body(Map.of("error", mensaje));
    }
}