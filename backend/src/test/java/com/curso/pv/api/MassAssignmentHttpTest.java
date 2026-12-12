package com.curso.pv.api;

import com.curso.pv.security.LimiteIntentosLogin;
import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.curso.pv.auth.AuthControlador;
import com.curso.pv.cliente.Cliente;
import com.curso.pv.cliente.ClienteConsultas;
import com.curso.pv.cliente.ClienteControlador;
import com.curso.pv.cliente.ClienteRepositorio;
import com.curso.pv.cliente.ClienteServicio;
import com.curso.pv.common.ManejadorGlobalDeErrores;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.pago.Pago;
import com.curso.pv.pago.PagoControlador;
import com.curso.pv.pago.PagoRepositorio;
import com.curso.pv.pago.PagoServicio;
import com.curso.pv.producto.Categoria;
import com.curso.pv.producto.CategoriaConsultas;
import com.curso.pv.producto.CategoriaControlador;
import com.curso.pv.producto.CategoriaRepositorio;
import com.curso.pv.producto.Producto;
import com.curso.pv.producto.ProductoConsultas;
import com.curso.pv.producto.ProductoControlador;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.producto.ProductoServicio;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultas;
import com.curso.pv.usuario.UsuarioControlador;
import com.curso.pv.usuario.UsuarioRepositorio;
import com.curso.pv.usuario.UsuarioServicio;
import com.curso.pv.venta.MovimientoConsultas;
import com.curso.pv.venta.MovimientoInventarioRepositorio;
import com.curso.pv.venta.Venta;
import com.curso.pv.venta.VentaConsultas;
import com.curso.pv.venta.VentaControlador;
import com.curso.pv.venta.VentaItemRepositorio;
import com.curso.pv.venta.VentaRepositorio;
import com.curso.pv.venta.VentaServicio;

class MassAssignmentHttpTest {

    private static final long YO = 3L;

    private final ProductoRepositorio productos = mock(ProductoRepositorio.class);
    private final CategoriaRepositorio categorias = mock(CategoriaRepositorio.class);
    private final VentaRepositorio ventas = mock(VentaRepositorio.class);
    private final PagoRepositorio pagos = mock(PagoRepositorio.class);
    private final ClienteRepositorio clientes = mock(ClienteRepositorio.class);
    private final UsuarioRepositorio usuarios = mock(UsuarioRepositorio.class);
    private final AuthenticationManager autenticador = mock(AuthenticationManager.class);
    private final UsuarioActual sesion = mock(UsuarioActual.class);
    private final MockHttpSession sesionHttp = new MockHttpSession();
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

        when(ventas.findById(12L)).thenReturn(Optional.of(venta(12L, "COMPLETADA")));
        when(ventas.buscarParaCobrar(12L)).thenReturn(Optional.of(venta(12L, "COMPLETADA")));
        when(ventas.save(any(Venta.class))).thenAnswer(i -> i.getArgument(0));
        when(pagos.save(any(Pago.class))).thenAnswer(i -> i.getArgument(0));
        when(clientes.save(any(Cliente.class))).thenAnswer(i -> i.getArgument(0));
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        when(productos.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));
        when(categorias.save(any(Categoria.class))).thenAnswer(i -> i.getArgument(0));

        ServicioAuditoria auditoria = mock(ServicioAuditoria.class);
        VentaServicio ventaServicio = new VentaServicio(ventas, mock(VentaConsultas.class),
                mock(VentaItemRepositorio.class), productos, clientes, mock(MovimientoInventarioRepositorio.class),
                mock(MovimientoConsultas.class), auditoria, sesion);

        ProductoServicio productoServicio = new ProductoServicio(productos, mock(ProductoConsultas.class),
                categorias, mock(CategoriaConsultas.class), auditoria, sesion);

        mvc = MockMvcBuilders.standaloneSetup(
                        new ProductoControlador(productoServicio),
                        new CategoriaControlador(productoServicio),
                        new VentaControlador(ventaServicio),
                        new PagoControlador(new PagoServicio(pagos, ventas, auditoria, sesion)),
                        new ClienteControlador(new ClienteServicio(clientes,
                                mock(ClienteConsultas.class), auditoria, sesion)),
                        new UsuarioControlador(new UsuarioServicio(usuarios,
                                mock(UsuarioConsultas.class), auditoria, sesion,
                                new BCryptPasswordEncoder())),
                        new AuthControlador(autenticador, new HttpSessionSecurityContextRepository(), null, new LimiteIntentosLogin()))
                .setControllerAdvice(new ManejadorGlobalDeErrores())
                .build();
    }

    // ---------------- Carrito: el precio sale de la base ----------------

    @Test
    void elCarritoIgnoraElPrecioQueMandaElCliente() throws Exception {
        mvc.perform(post("/api/ventas/carrito").session(sesionHttp)
                        .param("productoId", "1").param("cantidad", "2").param("precio", "0.01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].precioUnit").value(10.00))
                .andExpect(jsonPath("$[0].subtotal").value(20.00));
    }

    // ---------------- Checkout: descuento maximo 20% ----------------

    @Test
    void elCheckoutRechazaUnDescuentoMayorAl20Porciento() throws Exception {
        mvc.perform(agregar("1", "2")).andExpect(status().isOk()); // subtotal 20.00, 20% = 4.00

        mvc.perform(json(post("/api/ventas/checkout"), "{\"descuento\":4.01}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("El descuento no puede ser mayor al 20% del subtotal"));
        verify(ventas, never()).save(any(Venta.class));

        mvc.perform(json(post("/api/ventas/checkout"), "{\"descuento\":4.00}"))
                .andExpect(status().isOk());
    }

    // ---------------- Cobro: el monto es el total de la venta ----------------

    @Test
    void elCobroUsaElTotalDeLaVentaYNoElMontoDelCliente() throws Exception {
        mvc.perform(json(post("/api/pagos/procesar"),
                        "{\"ventaId\":12,\"metodo\":\"EFECTIVO\",\"monto\":0.01,\"estado\":\"APROBADO\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pago> guardado = ArgumentCaptor.forClass(Pago.class);
        verify(pagos).save(guardado.capture());
        assertEquals(0, new BigDecimal("119.00").compareTo(guardado.getValue().getMonto()),
                "Se cobro el monto que mando el cliente");
    }

    // ---------------- Clientes: sin id ----------------

    @Test
    void crearClienteIgnoraElIdQueMandaElCliente() throws Exception {
        mvc.perform(json(post("/api/clientes"),
                        "{\"id\":1,\"documento\":\"DNI-2000\",\"nombre\":\"Nuevo\",\"creadoEn\":\"2020-01-01T00:00:00\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<Cliente> guardado = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes).save(guardado.capture());
        assertNull(guardado.getValue().getId(), "El id del cliente lo eligio la peticion");
        assertNull(guardado.getValue().getCreadoEn(), "La fecha de creacion la eligio la peticion");
    }

    // ---------------- Productos y categorias: sin id ni ruta de imagen ----------------

    @Test
    void crearProductoYCategoriaIgnoraElIdQueMandaElCliente() throws Exception {
        String producto = "{\"id\":1,\"sku\":\"NUE-001\",\"nombre\":\"Nuevo\",\"precio\":5,\"costo\":3,"
                + "\"stock\":10,\"stockMinimo\":2,\"imagenPath\":\"/etc/passwd\"}";
        mvc.perform(multipart("/api/productos")
                        .file(new MockMultipartFile("producto", "", "application/json", producto.getBytes())))
                .andExpect(status().isOk());

        ArgumentCaptor<Producto> guardado = ArgumentCaptor.forClass(Producto.class);
        verify(productos).save(guardado.capture());
        assertNull(guardado.getValue().getId(), "El id del producto lo eligio la peticion");
        assertNull(guardado.getValue().getImagenPath(), "La ruta de la imagen la eligio la peticion");

        mvc.perform(json(post("/api/categorias"), "{\"id\":1,\"nombre\":\"Nueva\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<Categoria> categoria = ArgumentCaptor.forClass(Categoria.class);
        verify(categorias).save(categoria.capture());
        assertNull(categoria.getValue().getId(), "El id de la categoria lo eligio la peticion");
    }

    // ---------------- Usuarios: rol solo ADMIN o VENDEDOR ----------------

    @Test
    void crearUsuarioRechazaUnRolInventado() throws Exception {
        mvc.perform(json(post("/api/usuarios"),
                        "{\"username\":\"nuevo\",\"password\":\"clave\",\"nombre\":\"Nuevo\",\"rol\":\"SUPERADMIN\"}"))
                .andExpect(status().isBadRequest());
        verify(usuarios, never()).save(any(Usuario.class));
    }

    @Test
    void editarUsuarioSinRolNiActivoConservaLosValoresActuales() throws Exception {
        Usuario admin = new Usuario();
        admin.setId(7L);
        admin.setRol("ADMIN");
        admin.setActivo(false);
        when(usuarios.findById(7L)).thenReturn(Optional.of(admin));

        mvc.perform(json(put("/api/usuarios/7"), "{\"username\":\"jefa\",\"nombre\":\"Jefa\"}"))
                .andExpect(status().isOk());

        assertEquals("ADMIN", admin.getRol(), "Al editar sin rol, el admin perdio su rol");
        assertEquals(false, admin.getActivo(), "Al editar sin activo, el usuario se reactivo");
    }

    // ---------------- Login ----------------

    @Test
    void elLoginRechazaCredencialesIncompletasSinIntentarAutenticar() throws Exception {
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"admin\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"\",\"password\":\"x\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/auth/login"),
                        "{\"username\":\"admin\",\"password\":\"" + "a".repeat(1000) + "\"}"))
                .andExpect(status().isBadRequest());
        verify(autenticador, never()).authenticate(any());
    }

    // ---------------- Utilidades ----------------

    // Se manda el precio real como lo hacia el frontend viejo (el codigo actual lo ignora)
    private MockHttpServletRequestBuilder agregar(String productoId, String cantidad) {
        return post("/api/ventas/carrito").session(sesionHttp)
                .param("productoId", productoId)
                .param("cantidad", cantidad)
                .param("precio", "10.00");
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.session(sesionHttp).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private static Venta venta(Long id, String estado) {
        Venta venta = new Venta();
        venta.setId(id);
        venta.setUsuarioId(YO);
        venta.setEstado(estado);
        venta.setTotal(new BigDecimal("119.00"));
        return venta;
    }
}
