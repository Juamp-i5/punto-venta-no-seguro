package com.curso.pv.venta;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.curso.pv.cliente.ClienteRepositorio;
import com.curso.pv.common.ManejadorGlobalDeErrores;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.pago.Pago;
import com.curso.pv.pago.PagoControlador;
import com.curso.pv.pago.PagoRepositorio;
import com.curso.pv.pago.PagoServicio;
import com.curso.pv.producto.Producto;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.security.UsuarioActual;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Pruebas rojo/verde de BOLA en ventas y pagos (Broken Access Control 05).
 * En la sesion esta el VENDEDOR con id 3. La venta 12 es suya; la 13 es de otro vendedor (id 7).
 */
class BolaVentasYPagosTest {

    private static final long YO = 3L;
    private static final long OTRO = 7L;

    private final VentaRepositorio ventas = mock(VentaRepositorio.class);
    private final VentaItemRepositorio items = mock(VentaItemRepositorio.class);
    private final PagoRepositorio pagos = mock(PagoRepositorio.class);
    private final ProductoRepositorio productos = mock(ProductoRepositorio.class);
    private final UsuarioActual sesion = mock(UsuarioActual.class);
    private VentaServicio ventaServicio;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        when(sesion.id()).thenReturn(YO);
        when(sesion.username()).thenReturn("vendedor");
        when(sesion.esAdmin()).thenReturn(false);
        when(sesion.puedeAcceder(any())).thenCallRealMethod();

        Venta mia = venta(12L, YO);
        Venta ajena = venta(13L, OTRO);
        when(ventas.findById(12L)).thenReturn(Optional.of(mia));
        when(ventas.findById(13L)).thenReturn(Optional.of(ajena));
        when(ventas.buscarParaCobrar(12L)).thenReturn(Optional.of(mia));
        when(ventas.buscarParaCobrar(13L)).thenReturn(Optional.of(ajena));
        when(ventas.findAll()).thenReturn(List.of(mia, ajena));
        when(ventas.findByUsuarioId(YO)).thenReturn(List.of(mia));
        when(ventas.findByClienteId(1L)).thenReturn(List.of(mia, ajena));
        when(ventas.findByClienteIdAndUsuarioId(1L, YO)).thenReturn(List.of(mia));
        when(ventas.save(any(Venta.class))).thenAnswer(i -> i.getArgument(0));
        when(pagos.findAll()).thenReturn(List.of(pago(12L), pago(13L)));
        when(pagos.findByVentaId(13L)).thenReturn(List.of(pago(13L)));
        when(pagos.save(any(Pago.class))).thenAnswer(i -> i.getArgument(0));

        ServicioAuditoria auditoria = mock(ServicioAuditoria.class);
        ventaServicio = new VentaServicio(ventas, mock(VentaConsultas.class), items, productos, mock(ClienteRepositorio.class),
                mock(MovimientoInventarioRepositorio.class), mock(MovimientoConsultas.class),
                auditoria, sesion);
        mvc = MockMvcBuilders.standaloneSetup(
                        new VentaControlador(ventaServicio),
                        new PagoControlador(new PagoServicio(pagos, ventas, auditoria, sesion)))
                .setControllerAdvice(new ManejadorGlobalDeErrores())
                .build();
    }

    @Test
    void vendedorNoVeLaVentaDeOtroNiSusProductos() throws Exception {
        mvc.perform(get("/api/ventas/13")).andExpect(status().isNotFound());
        mvc.perform(get("/api/ventas/13/items")).andExpect(status().isNotFound());
    }

    @Test
    void vendedorSiVeSuPropiaVenta() throws Exception {
        mvc.perform(get("/api/ventas/12")).andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(YO));
    }

    @Test
    void adminSiVeLaVentaDeOtro() throws Exception {
        when(sesion.esAdmin()).thenReturn(true);

        mvc.perform(get("/api/ventas/13")).andExpect(status().isOk());
    }

    @Test
    void vendedorNoAnulaLaVentaDeOtro() throws Exception {
        mvc.perform(post("/api/ventas/13/anular")).andExpect(status().isNotFound());

        verify(ventas, never()).save(any(Venta.class));
    }

    @Test
    void losListadosSoloTraenSusVentas() throws Exception {
        mvc.perform(get("/api/ventas")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].usuarioId").value(YO));
        mvc.perform(get("/api/ventas/cliente/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].usuarioId").value(YO));
    }

    @Test
    void vendedorNoVeNiCobraLosPagosDeUnaVentaAjena() throws Exception {
        mvc.perform(get("/api/pagos/venta/13")).andExpect(status().isNotFound());
        mvc.perform(get("/api/pagos")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].ventaId").value(12));

        mvc.perform(post("/api/pagos/procesar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ventaId\":13,\"metodo\":\"EFECTIVO\",\"monto\":\"10\"}"))
                .andExpect(status().isNotFound());
        verify(pagos, never()).save(any(Pago.class));
    }

    @Test
    void elCheckoutIgnoraElUsuarioIdQueMandaElCliente() {
        Producto producto = new Producto();
        producto.setNombre("Gaseosa");
        producto.setStock(10);
        when(productos.findById(anyLong())).thenReturn(Optional.of(producto));
        when(productos.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));

        CheckoutRequestDTO datos = new CheckoutRequestDTO(null, null, null);

        Map<String, Object> resultado = ventaServicio.checkout(datos, requestConCarrito());

        assertEquals(YO, ((Venta) resultado.get("venta")).getUsuarioId(),
                "La venta quedo a nombre del usuario que mando el cliente");
    }

    private static Venta venta(Long id, Long usuarioId) {
        Venta venta = new Venta();
        venta.setId(id);
        venta.setUsuarioId(usuarioId);
        venta.setClienteId(1L);
        return venta;
    }

    private static Pago pago(Long ventaId) {
        Pago pago = new Pago();
        pago.setVentaId(ventaId);
        return pago;
    }

    private static HttpServletRequest requestConCarrito() {
        Map<String, Object> linea = new HashMap<>();
        linea.put("productoId", 1L);
        linea.put("cantidad", 1);
        linea.put("precioUnit", new BigDecimal("5.50"));
        linea.put("subtotal", new BigDecimal("5.50"));
        HttpSession sesionHttp = mock(HttpSession.class);
        when(sesionHttp.getAttribute("carrito")).thenReturn(new ArrayList<>(List.of(linea)));
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession(true)).thenReturn(sesionHttp);
        return request;
    }
}
