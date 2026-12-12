package com.curso.pv.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite de intentos de login por cuenta. Complementa al limite por IP de nginx:
 * frena la fuerza bruta contra un usuario aunque el atacante cambie de IP.
 *
 * <p>Cada intento se reserva <em>antes</em> de comprobar la contrasena, en una sola
 * operacion atomica: asi, aunque lleguen muchas peticiones a la vez, nunca se prueban
 * mas de {@link #MAX_FALLOS} contrasenas por cuenta dentro de la {@link #VENTANA}.
 * Un login correcto borra el conteo.
 *
 * <p>Riesgo aceptado: quien conozca un nombre de usuario puede mantener esa cuenta
 * bloqueada enviando {@link #MAX_FALLOS} intentos por minuto. Se prefiere eso a
 * permitir la fuerza bruta; el bloqueo dura como mucho una ventana tras el ultimo
 * intento contado.
 */
public class LimiteIntentosLogin {

    public static final int MAX_FALLOS = 5;
    public static final Duration VENTANA = Duration.ofMinutes(1);
    static final int MAX_CUENTAS_EN_MEMORIA = 10_000;

    private final Clock reloj;
    private final ConcurrentHashMap<String, Deque<Instant>> intentos = new ConcurrentHashMap<>();

    public LimiteIntentosLogin() {
        this(Clock.systemUTC());
    }

    public LimiteIntentosLogin(Clock reloj) {
        this.reloj = reloj;
    }

    /**
     * Reserva un intento para la cuenta. Si quedan intentos, lo cuenta y regresa vacio;
     * si la cuenta esta bloqueada, no cuenta nada y regresa cuanto falta para desbloquearla.
     */
    public Optional<Duration> reservarIntento(String username) {
        String clave = clave(username);
        Instant ahora = reloj.instant();

        if (!intentos.containsKey(clave) && intentos.size() >= MAX_CUENTAS_EN_MEMORIA) {
            liberarEspacio(ahora);
        }

        Duration[] espera = new Duration[1];
        // compute bloquea solo esta clave: revisar y contar es un unico paso atomico
        intentos.compute(clave, (k, lista) -> {
            Deque<Instant> actual = lista == null ? new ArrayDeque<>() : lista;
            descartarViejos(actual, ahora);
            if (actual.size() >= MAX_FALLOS) {
                espera[0] = Duration.between(ahora, actual.peekFirst().plus(VENTANA));
            } else {
                actual.addLast(ahora);
            }
            return actual;
        });
        return Optional.ofNullable(espera[0]);
    }

    /** Un login correcto reinicia el conteo de la cuenta. */
    public void registrarExito(String username) {
        intentos.remove(clave(username));
    }

    int cuentasEnMemoria() {
        return intentos.size();
    }

    /**
     * Mantiene acotada la memoria. Primero quita las cuentas sin intentos recientes;
     * si no alcanza, quita las que no estan bloqueadas (perderlas solo les regala
     * unos pocos intentos). Las bloqueadas se conservan.
     */
    private void liberarEspacio(Instant ahora) {
        for (String clave : intentos.keySet()) {
            intentos.computeIfPresent(clave, (k, lista) -> {
                descartarViejos(lista, ahora);
                return lista.isEmpty() ? null : lista;
            });
        }
        if (intentos.size() < MAX_CUENTAS_EN_MEMORIA) {
            return;
        }
        for (String clave : intentos.keySet()) {
            intentos.computeIfPresent(clave, (k, lista) -> lista.size() >= MAX_FALLOS ? lista : null);
        }
    }

    private static void descartarViejos(Deque<Instant> lista, Instant ahora) {
        Instant limite = ahora.minus(VENTANA);
        while (!lista.isEmpty() && !lista.peekFirst().isAfter(limite)) {
            lista.removeFirst();
        }
    }

    private static String clave(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
