package com.curso.pv.pago;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Al arrancar, recorta a los ultimos 4 digitos los numeros de tarjeta completos
 * que hayan quedado en una base creada antes de este cambio.
 */
@Component
public class MigracionTarjetas implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MigracionTarjetas.class);

    private final PagoRepositorio pagos;

    public MigracionTarjetas(PagoRepositorio pagos) {
        this.pagos = pagos;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        int recortadas = 0;
        for (Pago pago : pagos.findAll()) {
            String actual = pago.getNumeroTarjeta();
            if (actual != null && actual.length() > 4) {
                String recortado = PagoServicio.ultimosCuatro(actual);
                if (!Objects.equals(recortado, actual)) {
                    pago.setNumeroTarjeta(recortado);
                    pagos.save(pago);
                    recortadas++;
                }
            }
        }
        if (recortadas > 0) {
            log.info("Se recortaron {} numeros de tarjeta a sus ultimos 4 digitos", recortadas);
        }
    }
}
