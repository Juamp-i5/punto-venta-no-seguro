package com.curso.pv.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimiteIntentosLoginTest {

    private final RelojManual reloj = new RelojManual();
    private final LimiteIntentosLogin limite = new LimiteIntentosLogin(reloj);

    @Test
    void permiteCincoIntentosYBloqueaElSexto() {
        agotar("admin");

        assertTrue(limite.reservarIntento("admin").isPresent());
    }

    @Test
    void elBloqueoNoDependeDeMayusculasNiEspacios() {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS; i++) {
            assertTrue(limite.reservarIntento(i % 2 == 0 ? "Admin" : " ADMIN ").isEmpty());
        }
        assertTrue(limite.reservarIntento("admin").isPresent());
    }

    @Test
    void laEsperaEsLoQueFaltaParaQueSalgaElIntentoMasViejo() {
        agotar("admin");
        reloj.avanzar(Duration.ofSeconds(45));

        assertEquals(Optional.of(Duration.ofSeconds(15)), limite.reservarIntento("admin"));
    }

    @Test
    void elBloqueoTerminaAlPasarLaVentana() {
        agotar("admin");
        reloj.avanzar(LimiteIntentosLogin.VENTANA.plusSeconds(1));

        assertTrue(limite.reservarIntento("admin").isEmpty());
    }

    @Test
    void losIntentosRechazadosNoAlarganElBloqueo() {
        agotar("admin");
        for (int i = 0; i < 20; i++) {
            limite.reservarIntento("admin");
        }
        reloj.avanzar(LimiteIntentosLogin.VENTANA.plusSeconds(1));

        assertTrue(limite.reservarIntento("admin").isEmpty());
    }

    @Test
    void unLoginCorrectoReiniciaElConteo() {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS - 1; i++) {
            limite.reservarIntento("admin");
        }
        limite.registrarExito("admin");

        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS; i++) {
            assertTrue(limite.reservarIntento("admin").isEmpty());
        }
    }

    @Test
    void bloquearUnaCuentaNoAfectaAOtras() {
        agotar("admin");

        assertTrue(limite.reservarIntento("vendedor").isEmpty());
    }

    /** Rojo/verde: con revisar-y-luego-registrar, peticiones simultaneas superaban el limite. */
    @Test
    void peticionesSimultaneasNoSuperanElLimite() throws Exception {
        LimiteIntentosLogin limiteReal = new LimiteIntentosLogin();
        int hilos = 64;
        ExecutorService ejecutor = Executors.newFixedThreadPool(hilos);
        CountDownLatch salida = new CountDownLatch(1);
        try {
            List<Future<Boolean>> resultados = new ArrayList<>();
            for (int i = 0; i < hilos; i++) {
                resultados.add(ejecutor.submit(() -> {
                    salida.await();
                    return limiteReal.reservarIntento("admin").isEmpty();
                }));
            }
            salida.countDown();

            int permitidos = 0;
            for (Future<Boolean> resultado : resultados) {
                if (resultado.get(10, TimeUnit.SECONDS)) {
                    permitidos++;
                }
            }
            assertEquals(LimiteIntentosLogin.MAX_FALLOS, permitidos);
        } finally {
            ejecutor.shutdownNow();
        }
    }

    @Test
    void laMemoriaQuedaAcotadaYConservaLasCuentasBloqueadas() {
        agotar("admin");
        for (int i = 0; i < LimiteIntentosLogin.MAX_CUENTAS_EN_MEMORIA + 500; i++) {
            limite.reservarIntento("inventado" + i);
        }

        assertTrue(limite.cuentasEnMemoria() <= LimiteIntentosLogin.MAX_CUENTAS_EN_MEMORIA);
        assertTrue(limite.reservarIntento("admin").isPresent());
    }

    @Test
    void lasCuentasViejasSeLiberanAlLlenarseLaMemoria() {
        for (int i = 0; i < LimiteIntentosLogin.MAX_CUENTAS_EN_MEMORIA; i++) {
            limite.reservarIntento("inventado" + i);
        }
        reloj.avanzar(LimiteIntentosLogin.VENTANA.plusSeconds(1));
        limite.reservarIntento("nuevo");

        assertEquals(1, limite.cuentasEnMemoria());
        assertFalse(limite.reservarIntento("nuevo").isPresent());
    }

    private void agotar(String usuario) {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS; i++) {
            assertTrue(limite.reservarIntento(usuario).isEmpty());
        }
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
