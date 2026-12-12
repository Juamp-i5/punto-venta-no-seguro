package com.curso.pv.api;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.curso.pv.cliente.Cliente;
import com.curso.pv.cliente.ClienteRepositorio;
import com.curso.pv.common.ManejadorGlobalDeErrores;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.pago.Pago;
import com.curso.pv.pago.PagoControlador;
import com.curso.pv.pago.PagoRepositorio;
import com.curso.pv.pago.PagoServicio;
import com.curso.pv.producto.CategoriaConsultas;
import com.curso.pv.producto.CategoriaRepositorio;
import com.curso.pv.producto.Producto;
import com.curso.pv.producto.ProductoConsultas;
import com.curso.pv.producto.ProductoControlador;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.producto.ProductoServicio;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.venta.MovimientoConsultas;
import com.curso.pv.venta.MovimientoInventarioRepositorio;
import com.curso.pv.venta.Venta;
import com.curso.pv.venta.VentaConsultas;
import com.curso.pv.venta.VentaControlador;
import com.curso.pv.venta.VentaItemRepositorio;
import com.curso.pv.venta.VentaRepositorio;
import com.curso.pv.venta.VentaServicio;

import jakarta.persistence.LockModeType;

/** Rojo antes del fix (cobro doble aceptado, referencias inexistentes llegaban a la base); verde despues. */
class ReglasDeNegocioHttpTest {

    private static final long YO = 3L;
    private static final String PRODUCTO =
            "{\"sku\":\"NUE-001\",\"nombre\":\"Nuevo\",\"precio\":5,\"costo\":3,\"stock\":10,\"stockMinimo\":2,"
                    + "\"categoriaId\":%d}";

    private final ProductoRepositorio productos = mock(ProductoRepositorio.class);
    private final CategoriaRepositorio categorias = mock(CategoriaRepositorio.class);
    private final VentaRepositorio ventas = mock(VentaRepositorio.class);
    private final PagoRepositorio pagos = mock(PagoRepositorio.class);
    private final ClienteRepositorio clientes = mock(ClienteRepositorio.class);
    private final UsuarioActual sesion = mock(UsuarioActual.class);
    private final MockHttpSession sesionHttp = new MockHttpSession();
    private final List<Pago> pagosGuardados = new ArrayList<>();
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        when(sesion.id()).thenReturn(YO);
        when(sesion.username()).thenReturn("vendedor");
        when(sesion.puedeAcceder(any())).thenCallRealMethod();

        Producto producto = new Producto();
        producto.setId(1L);
        producto.setNombre("Gaseosa");
        producto.setPrecio(new BigDecimal("10.00"));
        producto.setStock(5);
        when(productos.findById(1L)).thenReturn(Optional.of(producto));
        when(productos.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));

        Venta venta = new Venta();
        venta.setId(12L);
        venta.setUsuarioId(YO);
        venta.setEstado("COMPLETADA");
        venta.setTotal(new BigDecimal("119.00"));
        when(ventas.buscarParaCobrar(12L)).thenReturn(Optional.of(venta));
        when(ventas.save(any(Venta.class))).thenAnswer(i -> i.getArgument(0));

        when(pagos.save(any(Pago.class))).thenAnswer(i -> {
            pagosGuardados.add(i.getArgument(0));
            return i.getArgument(0);
        });
        when(pagos.existsByVentaIdAndEstado(anyLong(), eq("APROBADO"))).thenAnswer(i -> pagosGuardados.stream()
                .anyMatch(p -> p.getVentaId().equals(i.getArgument(0)) && "APROBADO".equals(p.getEstado())));

        Cliente activo = new Cliente();
        activo.setId(1L);
        when(clientes.findById(1L)).thenReturn(Optional.of(activo));
        when(clientes.findById(99L)).thenReturn(Optional.empty());

        when(categorias.existsById(1L)).thenReturn(true);
        when(categorias.existsById(99L)).thenReturn(false);

        ServicioAuditoria auditoria = mock(ServicioAuditoria.class);
        VentaServicio ventaServicio = new VentaServicio(ventas, mock(VentaConsultas.class),
                mock(VentaItemRepositorio.class), productos, clientes, mock(MovimientoInventarioRepositorio.class),
                mock(MovimientoConsultas.class), auditoria, sesion);
        ProductoServicio productoServicio = new ProductoServicio(productos, mock(ProductoConsultas.class),
                categorias, mock(CategoriaConsultas.class), auditoria, sesion);

        mvc = MockMvcBuilders.standaloneSetup(
                        new VentaControlador(ventaServicio),
                        new ProductoControlador(productoServicio),
                        new PagoControlador(new PagoServicio(pagos, ventas, auditoria, sesion)))
                .setControllerAdvice(new ManejadorGlobalDeErrores())
                .build();
    }

    // ---------------- Cobro repetido ----------------

    @Test
    void unaVentaNoSePuedeCobrarDosVeces() throws Exception {
        String pago = "{\"ventaId\":12,\"metodo\":\"EFECTIVO\"}";

        mvc.perform(json(post("/api/pagos/procesar"), pago)).andExpect(status().isOk());
        mvc.perform(json(post("/api/pagos/procesar"), pago))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("La venta ya fue cobrada"));

        assertEquals(1, pagosGuardados.size(), "Se guardo un segundo cobro de la misma venta");
    }

    @Test
    void elCobroBloqueaLaVentaParaQueDosCobrosSimultaneosNoPasenLosDos() throws Exception {
        Lock bloqueo = VentaRepositorio.class.getMethod("buscarParaCobrar", Long.class).getAnnotation(Lock.class);

        assertNotNull(bloqueo, "La venta se lee sin bloqueo al cobrar");
        assertEquals(LockModeType.PESSIMISTIC_WRITE, bloqueo.value());
    }

    // ---------------- Referencias inexistentes ----------------

    @Test
    void elCheckoutConUnClienteInexistenteResponde400SinGuardar() throws Exception {
        mvc.perform(post("/api/ventas/carrito").session(sesionHttp).param("productoId", "1").param("cantidad", "1"))
                .andExpect(status().isOk());

        mvc.perform(json(post("/api/ventas/checkout"), "{\"clienteId\":99}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Cliente no disponible"));
        verify(ventas, never()).save(any(Venta.class));

        mvc.perform(json(post("/api/ventas/checkout"), "{\"clienteId\":1}")).andExpect(status().isOk());
    }

    @Test
    void crearOEditarUnProductoConUnaCategoriaInexistenteResponde400SinGuardar() throws Exception {
        mvc.perform(multipart("/api/productos").file(producto(99)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("La categoria no existe"));
        mvc.perform(json(put("/api/productos/1"), PRODUCTO.formatted(99)))
                .andExpect(status().isBadRequest());
        verify(productos, never()).save(any(Producto.class));

        mvc.perform(multipart("/api/productos").file(producto(1))).andExpect(status().isOk());
    }

    private static MockMultipartFile producto(long categoriaId) {
        return new MockMultipartFile("producto", "", "application/json",
                PRODUCTO.formatted(categoriaId).getBytes());
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.session(sesionHttp).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }
}
