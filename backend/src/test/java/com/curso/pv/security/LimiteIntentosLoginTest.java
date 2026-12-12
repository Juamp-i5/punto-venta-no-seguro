package com.curso.pv.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimiteIntentosLoginTest {

    private final RelojManual reloj = new RelojManual();
    private final LimiteIntentosLogin limite = new LimiteIntentosLogin(reloj);

    @Test
    void cincoFallosSeguidosBloqueanLaCuenta() {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS - 1; i++) {
            limite.registrarFallo("admin");
        }
        assertFalse(limite.bloqueado("admin"));

        limite.registrarFallo("admin");
        assertTrue(limite.bloqueado("admin"));
    }

    @Test
    void elBloqueoNoDependeDeMayusculasNiEspacios() {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS; i++) {
            limite.registrarFallo(i % 2 == 0 ? "Admin" : " ADMIN ");
        }
        assertTrue(limite.bloqueado("admin"));
    }

    @Test
    void elBloqueoTerminaAlPasarLaVentana() {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS; i++) {
            limite.registrarFallo("admin");
        }
        reloj.avanzar(LimiteIntentosLogin.VENTANA.plusSeconds(1));

        assertFalse(limite.bloqueado("admin"));
    }

    @Test
    void unLoginCorrectoReiniciaElConteo() {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS - 1; i++) {
            limite.registrarFallo("admin");
        }
        limite.registrarExito("admin");
        limite.registrarFallo("admin");

        assertFalse(limite.bloqueado("admin"));
    }

    @Test
    void bloquearUnaCuentaNoAfectaAOtras() {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS; i++) {
            limite.registrarFallo("admin");
        }
        assertFalse(limite.bloqueado("vendedor"));
    }

    private static final class RelojManual extends Clock {
        private Instant ahora = Instant.parse("2026-01-01T00:00:00Z");

        void avanzar(Duration duracion) {
            ahora = ahora.plus(duracion);
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }
    }
}
