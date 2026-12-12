package com.curso.pv.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite de intentos fallidos por cuenta. Complementa al limite por IP de nginx:
 * frena la fuerza bruta contra un usuario aunque el atacante cambie de IP.
 */
public class LimiteIntentosLogin {

    public static final int MAX_FALLOS = 5;
    public static final Duration VENTANA = Duration.ofMinutes(1);
    private static final int MAX_CUENTAS_EN_MEMORIA = 10_000;

    private final Clock reloj;
    private final Map<String, Deque<Instant>> fallos = new ConcurrentHashMap<>();

    public LimiteIntentosLogin() {
        this(Clock.systemUTC());
    }

    public LimiteIntentosLogin(Clock reloj) {
        this.reloj = reloj;
    }

    public boolean bloqueado(String username) {
        Deque<Instant> intentos = fallos.get(clave(username));
        if (intentos == null) {
            return false;
        }
        synchronized (intentos) {
            descartarViejos(intentos);
            return intentos.size() >= MAX_FALLOS;
        }
    }

    public void registrarFallo(String username) {
        if (fallos.size() >= MAX_CUENTAS_EN_MEMORIA) {
            limpiar();
        }
        Deque<Instant> intentos = fallos.computeIfAbsent(clave(username), k -> new ArrayDeque<>());
        synchronized (intentos) {
            descartarViejos(intentos);
            intentos.addLast(reloj.instant());
        }
    }

    public void registrarExito(String username) {
        fallos.remove(clave(username));
    }

    private void limpiar() {
        fallos.entrySet().removeIf(entrada -> {
            synchronized (entrada.getValue()) {
                descartarViejos(entrada.getValue());
                return entrada.getValue().isEmpty();
            }
        });
    }

    private void descartarViejos(Deque<Instant> intentos) {
        Instant limite = reloj.instant().minus(VENTANA);
        while (!intentos.isEmpty() && !intentos.peekFirst().isAfter(limite)) {
            intentos.removeFirst();
        }
    }

    private static String clave(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
