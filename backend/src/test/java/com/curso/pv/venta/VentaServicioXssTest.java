package com.curso.pv.venta;

import com.curso.pv.cliente.ClienteRepositorio;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.producto.Producto;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.security.UsuarioActual;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VentaServicioXssTest {

    private static final String PAYLOAD = "<img src=x onerror=alert(document.cookie)>";

    private VentaRepositorio ventas;
    private VentaItemRepositorio items;
    private ProductoRepositorio productos;
    private MovimientoInventarioRepositorio movimientos;
    private UsuarioActual usuarioActual;
    private VentaServicio servicio;

    @BeforeEach
    void preparar() {
        ventas = mock(VentaRepositorio.class);
        items = mock(VentaItemRepositorio.class);
        productos = mock(ProductoRepositorio.class);
        movimientos = mock(MovimientoInventarioRepositorio.class);
        usuarioActual = mock(UsuarioActual.class);

        when(usuarioActual.id()).thenReturn(1L);
        when(usuarioActual.username()).thenReturn("vendedor");
        when(usuarioActual.puedeAcceder(any())).thenCallRealMethod();
        when(ventas.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
        when(items.save(any(VentaItem.class))).thenAnswer(inv -> inv.getArgument(0));

        servicio = new VentaServicio(
                ventas,
                mock(VentaConsultas.class),
                items,
                productos,
                mock(ClienteRepositorio.class),
                movimientos,
                mock(MovimientoConsultas.class),
                mock(ServicioAuditoria.class),
                usuarioActual);
    }

    @Test
    void checkoutSaneaLasObservacionesAntesDeGuardar() {
        HttpServletRequest request = requestConCarrito(List.of(lineaCarrito()));

        Producto producto = new Producto();
        producto.setNombre("Gaseosa Cola 500ml");
        producto.setStock(10);
        when(productos.findById(anyLong())).thenReturn(Optional.of(producto));
        when(productos.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(movimientos.save(any(MovimientoInventario.class))).thenAnswer(inv -> inv.getArgument(0));

        CheckoutRequestDTO datos = new CheckoutRequestDTO(null, PAYLOAD, BigDecimal.ZERO);

        Map<String, Object> resultado = servicio.checkout(datos, request);

        Venta guardada = (Venta) resultado.get("venta");
        assertFalse(guardada.getObservaciones().contains("<img"));
        assertFalse(guardada.getObservaciones().contains("onerror"));
    }

    @Test
    void anularSaneaElMotivoAntesDeGuardar() {
        Venta existente = new Venta();
        existente.setId(5L);
        existente.setEstado("COMPLETADA");
        existente.setUsuarioId(1L); // la venta es del vendedor de la sesion
        when(ventas.findById(5L)).thenReturn(Optional.of(existente));

        Venta guardada = servicio.anular(5L, PAYLOAD);

        assertFalse(guardada.getObservaciones().contains("<img"));
        assertFalse(guardada.getObservaciones().contains("onerror"));
    }

    private static Map<String, Object> lineaCarrito() {
        Map<String, Object> linea = new HashMap<>();
        linea.put("productoId", 1L);
        linea.put("cantidad", 1);
        linea.put("precioUnit", new BigDecimal("5.50"));
        linea.put("subtotal", new BigDecimal("5.50"));
        return linea;
    }

    private static HttpServletRequest requestConCarrito(List<Map<String, Object>> carrito) {
        HttpSession sesion = mock(HttpSession.class);
        when(sesion.getAttribute("carrito")).thenReturn(new ArrayList<>(carrito));
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession(true)).thenReturn(sesion);
        return request;
    }
}
