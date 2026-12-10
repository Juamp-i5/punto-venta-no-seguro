package com.curso.pv.pago;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Vista de un pago para el cliente. La entidad Pago nunca se serializa:
 * la tarjeta sale enmascarada y la fecha de vencimiento no se expone.
 */
public record PagoRespuestaDTO(
        Long id,
        Long ventaId,
        String metodo,
        String titular,
        String numeroTarjeta,
        BigDecimal monto,
        String estado,
        String referencia,
        LocalDateTime procesadoEn
) {

    public static PagoRespuestaDTO de(Pago pago) {
        return new PagoRespuestaDTO(pago.getId(), pago.getVentaId(), pago.getMetodo(), pago.getTitular(),
                enmascarar(pago.getNumeroTarjeta()), pago.getMonto(), pago.getEstado(),
                pago.getReferencia(), pago.getProcesadoEn());
    }

    /** Deja visibles solo los ultimos 4 digitos; los valores cortos se ocultan por completo. */
    static String enmascarar(String numero) {
        if (numero == null || numero.isBlank()) {
            return null;
        }
        String digitos = numero.replaceAll("\\D", "");
        return digitos.length() < 12 ? "****" : "**** " + digitos.substring(digitos.length() - 4);
    }
}
