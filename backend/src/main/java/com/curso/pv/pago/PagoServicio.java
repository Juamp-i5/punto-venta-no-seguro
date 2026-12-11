package com.curso.pv.pago;

import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.venta.VentaRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PagoServicio {

    private static final Logger log = LoggerFactory.getLogger(PagoServicio.class);

    private final PagoRepositorio pagos;
    private final VentaRepositorio ventas;
    private final ServicioAuditoria auditoria;
    private final UsuarioActual usuarioActual;

    public PagoServicio(PagoRepositorio pagos,
                        VentaRepositorio ventas,
                        ServicioAuditoria auditoria,
                        UsuarioActual usuarioActual) {
        this.pagos = pagos;
        this.ventas = ventas;
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
    }

    /**
     * La pasarela es simulada. Del numero de tarjeta solo se guardan los ultimos
     * 4 digitos (reporte "cifrado en reposo" 03): el PAN completo nunca llega a la base.
     */
    @Transactional
    public Map<String, Object> procesar(Map<String, Object> datos) {
        Map<String, Object> respuesta = new HashMap<>();

        Long ventaId = Long.valueOf(String.valueOf(datos.get("ventaId")));
        String metodo = (String) datos.getOrDefault("metodo", "TARJETA");
        String titular = (String) datos.get("titular");
        String numeroTarjeta = (String) datos.get("numeroTarjeta");
        String vencimiento = (String) datos.get("fechaVencimiento");

        // Ni llaves de la pasarela ni datos de la tarjeta en el log
        log.info("Procesando pago de la venta {}", ventaId);

        // VULNERABILIDAD: no se valida que la venta exista ni que el monto coincida
        BigDecimal monto = datos.get("monto") != null
                ? new BigDecimal(String.valueOf(datos.get("monto")))
                : BigDecimal.ZERO;

        Pago pago = new Pago();
        pago.setVentaId(ventaId);
        pago.setMetodo(metodo);
        pago.setTitular(titular);
        pago.setNumeroTarjeta(ultimosCuatro(numeroTarjeta));
        pago.setFechaVencimiento(vencimiento);
        pago.setMonto(monto);
        pago.setEstado("APROBADO");
        pago.setReferencia("TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());

        Pago guardado = pagos.save(pago);

        // Solo datos del cobro: nada de la tarjeta se copia a la auditoria
        Map<String, Object> detalle = new HashMap<>();
        detalle.put("metodo", metodo);
        detalle.put("monto", monto);
        detalle.put("referencia", guardado.getReferencia());
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "PAGO", "VENTA",
                ventaId, detalle);

        respuesta.put("estado", guardado.getEstado());
        respuesta.put("referencia", guardado.getReferencia());
        respuesta.put("monto", guardado.getMonto());
        respuesta.put("numeroTarjeta", PagoRespuestaDTO.enmascarar(guardado.getNumeroTarjeta()));
        return respuesta;
    }

    /** Deja solo los ultimos 4 digitos; un numero de menos de 12 digitos no es una tarjeta y no se guarda. */
    static String ultimosCuatro(String numero) {
        if (numero == null) {
            return null;
        }
        String digitos = numero.replaceAll("\\D", "");
        return digitos.length() < 12 ? null : digitos.substring(digitos.length() - 4);
    }

    @Transactional(readOnly = true)
    public List<PagoRespuestaDTO> listar() {
        return pagos.findAll().stream().map(PagoRespuestaDTO::de).toList();
    }

    @Transactional(readOnly = true)
    public List<PagoRespuestaDTO> porVenta(Long ventaId) {
        return pagos.findByVentaId(ventaId).stream().map(PagoRespuestaDTO::de).toList();
    }

    @Transactional(readOnly = true)
    public List<PagoRespuestaDTO> porTarjeta(String ultimos4) {
        if (ultimos4 == null || !ultimos4.matches("[0-9]{4}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return pagos.findByNumeroTarjetaEndingWith(ultimos4).stream().map(PagoRespuestaDTO::de).toList();
    }
}
