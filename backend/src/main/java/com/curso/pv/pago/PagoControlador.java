package com.curso.pv.pago;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/pagos")
// VULNERABILIDAD (BAC): sin control de acceso, cualquiera consulta o ejecuta pagos
public class PagoControlador {

    private final PagoServicio servicio;

    public PagoControlador(PagoServicio servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/procesar")
    public Map<String, Object> procesar(@Valid @RequestBody PagoRequestDTO datos) {
        return servicio.procesar(datos);
    }

    @GetMapping
    public List<PagoRespuestaDTO> listar() {
        return servicio.listar();
    }

    @GetMapping("/venta/{ventaId}")
    public List<PagoRespuestaDTO> porVenta(@PathVariable Long ventaId) {
        return servicio.porVenta(ventaId);
    }

    // Solo los ultimos 4 digitos: el numero completo no debe viajar en la URL
    @GetMapping("/tarjeta")
    public List<PagoRespuestaDTO> porTarjeta(@RequestParam String ultimos4) {
        return servicio.porTarjeta(ultimos4);
    }
}
