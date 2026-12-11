package com.curso.pv.common;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Set;

/** Valida los filtros con formato fijo; lo que no lo cumple responde 400. */
public final class FiltrosConsulta {

    public static final Set<String> ESTADOS_VENTA = Set.of("COMPLETADA", "ANULADA", "PENDIENTE");
    public static final Set<String> TIPOS_MOVIMIENTO = Set.of("ENTRADA", "SALIDA", "AJUSTE");

    private static final DateTimeFormatter FECHA_HORA_CON_ESPACIO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FiltrosConsulta() {
    }

    /** Valor de la lista permitida, en mayusculas, o null si viene vacio (sin filtro). */
    public static String opcional(String valor, Set<String> permitidos) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String normalizado = valor.trim().toUpperCase(Locale.ROOT);
        if (!permitidos.contains(normalizado)) {
            throw invalido();
        }
        return normalizado;
    }

    /**
     * Acepta "2024-01-01", "2024-01-01T10:00:00" o "2024-01-01 10:00:00".
     * Si viene vacio devuelve el valor por defecto.
     */
    public static LocalDateTime fecha(String valor, LocalDateTime porDefecto) {
        if (valor == null || valor.isBlank()) {
            return porDefecto;
        }
        String texto = valor.trim();
        try {
            if (texto.length() == 10) {
                return LocalDate.parse(texto).atStartOfDay();
            }
            if (texto.indexOf('T') > 0) {
                return LocalDateTime.parse(texto);
            }
            return LocalDateTime.parse(texto, FECHA_HORA_CON_ESPACIO);
        } catch (DateTimeParseException error) {
            throw invalido();
        }
    }

    public static BigDecimal numero(String valor) {
        if (valor == null || valor.isBlank()) {
            throw invalido();
        }
        try {
            return new BigDecimal(valor.trim());
        } catch (NumberFormatException error) {
            throw invalido();
        }
    }

    private static ResponseStatusException invalido() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Filtro invalido");
    }
}
