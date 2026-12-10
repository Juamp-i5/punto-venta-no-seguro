package com.curso.pv.integracion;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/integraciones")
public class IntegracionControlador {

    private final IntegracionServicio servicio;

    public IntegracionControlador(IntegracionServicio servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/consultar-url")
    public Map<String, Object> consultar(@RequestParam String url) {
        return servicio.consultarUrl(url);
    }

    @PostMapping("/enviar")
    public Map<String, Object> enviar(@RequestParam String url, @RequestBody Map<String, Object> cuerpo) {
        return servicio.enviarPost(url, cuerpo);
    }

}