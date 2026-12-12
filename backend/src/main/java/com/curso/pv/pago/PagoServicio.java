package com.curso.pv.pago;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.venta.Venta;
import com.curso.pv.venta.VentaRepositorio;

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
    public Map<String, Object> procesar(PagoRequestDTO datos) {
        Map<String, Object> respuesta = new HashMap<>();

        Long ventaId = datos.ventaId();
        String metodo = datos.metodo() != null ? datos.metodo() : "TARJETA";
        String titular = null;
        String numeroTarjeta = null;
        String vencimiento = null;
        if ("TARJETA".equals(metodo)) {
            validarTarjeta(datos);
            titular = datos.titular();
            numeroTarjeta = datos.numeroTarjeta();
            vencimiento = datos.fechaVencimiento();
        }

        // Ni llaves de la pasarela ni datos de la tarjeta en el log
        log.info("Procesando pago de la venta {}", ventaId);

        // Defensa BOLA: solo se cobra una venta que existe y es del usuario de la sesion (o ADMIN)
        Venta venta = visible(ventas.buscarParaCobrar(ventaId).orElse(null));
        if ("ANULADA".equals(venta.getEstado())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se puede cobrar una venta anulada");
        }
        if (pagos.existsByVentaIdAndEstado(ventaId, "APROBADO")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La venta ya fue cobrada");
        }

        BigDecimal monto = venta.getTotal();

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

    private static void validarTarjeta(PagoRequestDTO datos) {
        String digitos = datos.numeroTarjeta() == null ? "" : datos.numeroTarjeta().replaceAll("\\D", "");
        if (datos.titular() == null || datos.titular().isBlank()
                || digitos.length() < 12 || digitos.length() > 19
                || datos.fechaVencimiento() == null || datos.fechaVencimiento().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos de tarjeta incompletos o no validos");
        }
    }

    /** Deja solo los ultimos 4 digitos; un numero de menos de 12 digitos no es una tarjeta y no se guarda. */
    static String ultimosCuatro(String numero) {
        if (numero == null) {
            return null;
        }
        String digitos = numero.replaceAll("\\D", "");
        return digitos.length() < 12 ? null : digitos.substring(digitos.length() - 4);
    }

    // Defensa BOLA: el ADMIN ve todos los pagos; el VENDEDOR solo los de sus ventas
    @Transactional(readOnly = true)
    public List<PagoRespuestaDTO> listar() {
        return visibles(pagos.findAll()).stream().map(PagoRespuestaDTO::de).toList();
    }

    @Transactional(readOnly = true)
    public List<PagoRespuestaDTO> porVenta(Long ventaId) {
        ventaVisible(ventaId);
        return pagos.findByVentaId(ventaId).stream().map(PagoRespuestaDTO::de).toList();
    }

    /** 404 si la venta no existe o es ajena: no se revela que el id existe. */
    private Venta ventaVisible(Long ventaId) {
        return visible(ventaId == null ? null : ventas.findById(ventaId).orElse(null));
    }

    private Venta visible(Venta venta) {
        if (venta == null || !usuarioActual.puedeAcceder(venta.getUsuarioId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return venta;
    }

    private List<Pago> visibles(List<Pago> lista) {
        if (usuarioActual.esAdmin()) {
            return lista;
        }
        Set<Long> propias = ventas.findByUsuarioId(usuarioActual.id()).stream()
                .map(Venta::getId).collect(Collectors.toSet());
        return lista.stream().filter(pago -> propias.contains(pago.getVentaId())).toList();
    }

    @Transactional(readOnly = true)
    public List<PagoRespuestaDTO> porTarjeta(String ultimos4) {
        if (ultimos4 == null || !ultimos4.matches("[0-9]{4}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return visibles(pagos.findByNumeroTarjetaEndingWith(ultimos4)).stream().map(PagoRespuestaDTO::de).toList();
    }
}
