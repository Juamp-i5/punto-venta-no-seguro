package com.curso.pv.venta;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import com.curso.pv.cliente.Cliente;
import com.curso.pv.cliente.ClienteRepositorio;
import com.curso.pv.common.FiltrosConsulta;
import com.curso.pv.common.SanitizadorHtml;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.producto.Producto;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.security.UsuarioActual;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Service
public class VentaServicio {

    private static final BigDecimal IMPUESTO = new BigDecimal("0.19");
    private static final BigDecimal DESCUENTO_MAXIMO = new BigDecimal("0.20");
    private static final LocalDateTime DESDE_POR_DEFECTO = LocalDateTime.of(2000, 1, 1, 0, 0);

private final VentaRepositorio ventas;
    private final VentaConsultas consultasVenta;
    private final VentaItemRepositorio items;
    private final ProductoRepositorio productos;
    private final ClienteRepositorio clientes;
    private final MovimientoInventarioRepositorio movimientos;
    private final MovimientoConsultas consultasMovimiento;
    private final ServicioAuditoria auditoria;
    private final UsuarioActual usuarioActual;

    public VentaServicio(VentaRepositorio ventas,
                         VentaConsultas consultasVenta,
                         VentaItemRepositorio items,
                         ProductoRepositorio productos,
                         ClienteRepositorio clientes,
                         MovimientoInventarioRepositorio movimientos,
                         MovimientoConsultas consultasMovimiento,
                         ServicioAuditoria auditoria,
                         UsuarioActual usuarioActual) {
        this.ventas = ventas;
        this.consultasVenta = consultasVenta;
        this.items = items;
        this.productos = productos;
        this.clientes = clientes;
        this.movimientos = movimientos;
        this.consultasMovimiento = consultasMovimiento;
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
    }

    // ------------------------------------------------------------------
    // Carrito almacenado en la sesion HTTP
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> carritoDe(HttpServletRequest request) {
        HttpSession sesion = request.getSession(true);
        Object existente = sesion.getAttribute("carrito");
        if (existente instanceof List<?> lista && !lista.isEmpty()) {
            return (List<Map<String, Object>>) lista;
        }
        List<Map<String, Object>> carrito = new ArrayList<>();
        sesion.setAttribute("carrito", carrito);
        return carrito;
    }

    public List<Map<String, Object>> verCarrito(HttpServletRequest request) {
        return carritoDe(request);
    }

    public void vaciarCarrito(HttpServletRequest request) {
        request.getSession(true).setAttribute("carrito", new ArrayList<>());
    }

    public List<Map<String, Object>> agregarAlCarrito(Long productoId, Integer cantidad,
                                                       HttpServletRequest request) {
        List<Map<String, Object>> carrito = carritoDe(request);

        Producto producto = productoDisponible(productoId);
        validarCantidad(producto, cantidadEnCarrito(carrito, productoId) + validarPositiva(cantidad));

        BigDecimal precioUnit = producto.getPrecio();
        Map<String, Object> linea = new HashMap<>();
        linea.put("productoId", productoId);
        linea.put("cantidad", cantidad);
        linea.put("precioUnit", precioUnit);
        linea.put("subtotal", precioUnit.multiply(BigDecimal.valueOf(cantidad)));
        carrito.add(linea);

        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "AGREGAR_CARRITO", "PRODUCTO",
                productoId, linea, peticionActual());
        return carrito;
    }

    public void quitarDelCarrito(int indice, HttpServletRequest request) {
        List<Map<String, Object>> carrito = carritoDe(request);
        if (indice >= 0 && indice < carrito.size()) {
            carrito.remove(indice);
        }
    }

    public List<Map<String, Object>> actualizarCantidad(int indice, Integer cantidad, HttpServletRequest request) {
        List<Map<String, Object>> carrito = carritoDe(request);
        if (indice < 0 || indice >= carrito.size()) {
            return carrito;
        }
        if (cantidad == null || cantidad <= 0) {
            carrito.remove(indice);
            return carrito;
        }
        Map<String, Object> linea = carrito.get(indice);
        Long productoId = Long.valueOf(String.valueOf(linea.get("productoId")));
        Producto producto = productoDisponible(productoId);
        int cantidadAnterior = aEntero(linea.get("cantidad"));
        int totalConCambio = cantidadEnCarrito(carrito, productoId) - cantidadAnterior + cantidad;
        validarCantidad(producto, totalConCambio);

        BigDecimal precioUnit = producto.getPrecio();
        linea.put("cantidad", cantidad);
        linea.put("precioUnit", precioUnit);
        linea.put("subtotal", precioUnit.multiply(BigDecimal.valueOf(cantidad.longValue())));
        return carrito;
    }

    private Producto productoDisponible(Long productoId) {
        Producto producto = productoId == null ? null : productos.findById(productoId).orElse(null);
        if (producto == null || Boolean.FALSE.equals(producto.getActivo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Producto no disponible");
        }
        return producto;
    }

    private Long clienteDisponible(Long clienteId) {
        if (clienteId == null) {
            return null;
        }
        Cliente cliente = clientes.findById(clienteId).orElse(null);
        if (cliente == null || Boolean.FALSE.equals(cliente.getActivo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cliente no disponible");
        }
        return clienteId;
    }

    private int validarPositiva(Integer cantidad) {
        if (cantidad == null || cantidad <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La cantidad debe ser mayor a 0");
        }
        return cantidad;
    }

    private void validarCantidad(Producto producto, int cantidadTotal) {
        int stock = producto.getStock() == null ? 0 : producto.getStock();
        if (cantidadTotal > stock) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Stock insuficiente");
        }
    }

    private int cantidadEnCarrito(List<Map<String, Object>> carrito, Long productoId) {
        int total = 0;
        for (Map<String, Object> linea : carrito) {
            if (String.valueOf(productoId).equals(String.valueOf(linea.get("productoId")))) {
                total += aEntero(linea.get("cantidad"));
            }
        }
        return total;
    }

    private int aEntero(Object valor) {
        return valor instanceof Integer i ? i : Integer.parseInt(String.valueOf(valor));
    }

    // ------------------------------------------------------------------
    // Checkout
    // ------------------------------------------------------------------

    @Transactional
    public Map<String, Object> checkout(CheckoutRequestDTO datos, HttpServletRequest request) {
        List<Map<String, Object>> carrito = carritoDe(request);
        Map<String, Object> resultado = new HashMap<>();

        if (carrito.isEmpty()) {
            resultado.put("error", "El carrito esta vacio");
            return resultado;
        }

        Venta venta = new Venta();
        venta.setFolio(generarFolio());

        // El cliente de la venta si se elige en la peticion; el vendedor no (ver abajo)
        venta.setClienteId(clienteDisponible(datos.clienteId()));
        // Defensa BOLA: el vendedor siempre es el de la sesion; un usuarioId en la peticion se ignora
        venta.setUsuarioId(usuarioActual.id());
        // DEFENSA (XSS): las observaciones se guardan como texto plano
        venta.setObservaciones(SanitizadorHtml.aTextoPlano(datos.observaciones()));

        BigDecimal subtotal = BigDecimal.ZERO;
        List<VentaItem> detalles = new ArrayList<>();

        for (Map<String, Object> linea : carrito) {
            Long productoId = Long.valueOf(String.valueOf(linea.get("productoId")));
            int cant = aEntero(linea.get("cantidad"));

            Producto producto = productoDisponible(productoId);
            validarCantidad(producto, cantidadEnCarrito(carrito, productoId));
            BigDecimal precioUnit = producto.getPrecio();

            VentaItem item = new VentaItem();
            item.setProductoId(productoId);
            item.setCantidad(cant);
            item.setPrecioUnit(precioUnit);
            item.setSubtotal(precioUnit.multiply(BigDecimal.valueOf(cant)));
            item.setDescripcion(producto.getNombre());

            subtotal = subtotal.add(item.getSubtotal());
            detalles.add(item);
        }

        BigDecimal descuento = datos.descuento() != null ? datos.descuento() : BigDecimal.ZERO;
        BigDecimal descuentoMaximo = subtotal.multiply(DESCUENTO_MAXIMO);
        if (descuento.compareTo(descuentoMaximo) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El descuento no puede ser mayor al 20% del subtotal");
        }

        BigDecimal impuesto = subtotal.subtract(descuento).multiply(IMPUESTO);
        BigDecimal total = subtotal.subtract(descuento).add(impuesto);

        venta.setSubtotal(subtotal);
        venta.setDescuento(descuento);
        venta.setImpuesto(impuesto);
        venta.setTotal(total);
        venta.setEstado("COMPLETADA");
        venta.setCreadaEn(LocalDateTime.now());

        Venta guardada = ventas.save(venta);

        for (VentaItem item : detalles) {
            item.setVentaId(guardada.getId());
            items.save(item);
            descontarStock(item, guardada.getId());
        }

        vaciarCarrito(request);

        resultado.put("venta", guardada);
        resultado.put("items", detalles);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CHECKOUT", "VENTA",
                guardada.getId(), datos, peticionActual());
        return resultado;
    }

    private void descontarStock(VentaItem item, Long ventaId) {
        Producto producto = productos.findById(item.getProductoId()).orElse(null);
        if (producto == null) {
            return;
        }
        int anterior = producto.getStock();
        int nuevo = anterior - item.getCantidad();
        producto.setStock(nuevo);
        productos.save(producto);

        MovimientoInventario movimiento = new MovimientoInventario();
        movimiento.setProductoId(item.getProductoId());
        movimiento.setTipo("SALIDA");
        movimiento.setCantidad(item.getCantidad());
        movimiento.setStockAnterior(anterior);
        movimiento.setStockNuevo(nuevo);
        movimiento.setUsuarioId(usuarioActual.id());
        movimiento.setVentaId(ventaId);
        movimiento.setMotivo("Venta automatica");
        movimientos.save(movimiento);
    }

    // Defensa BOLA: el ADMIN ve todas las ventas; el VENDEDOR solo las suyas
    @Transactional(readOnly = true)
    public List<Venta> listar() {
        return usuarioActual.esAdmin() ? ventas.findAll() : ventas.findByUsuarioId(usuarioActual.id());
    }

    @Transactional(readOnly = true)
    public Venta obtener(Long id) {
        return ventaVisible(id);
    }

    @Transactional(readOnly = true)
    public List<VentaItem> itemsDe(Long ventaId) {
        ventaVisible(ventaId);
        return items.porVenta(ventaId);
    }

    /**
     * Devuelve la venta solo si el usuario de la sesion es su dueno o ADMIN.
     * Si no existe o es ajena responde 404: asi no se revela que el id existe.
     */
    private Venta ventaVisible(Long id) {
        Venta venta = id == null ? null : ventas.findById(id).orElse(null);
        if (venta == null || !usuarioActual.puedeAcceder(venta.getUsuarioId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return venta;
    }

    @Transactional(readOnly = true)
    public List<?> buscar(String estado, String desde) {
        List<?> resultado = consultasVenta.buscar(
                FiltrosConsulta.opcional(estado, FiltrosConsulta.ESTADOS_VENTA),
                FiltrosConsulta.fecha(desde, DESDE_POR_DEFECTO));
        if (usuarioActual.esAdmin()) {
            return resultado;
        }
        // Defensa BOLA: el VENDEDOR solo ve sus ventas en la busqueda
        Long propio = usuarioActual.id();
        return resultado.stream()
                .filter(fila -> fila instanceof Venta venta && propio != null && propio.equals(venta.getUsuarioId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Venta> porCliente(Long clienteId) {
        // Defensa BOLA: el VENDEDOR solo ve las compras del cliente que el mismo atendio
        return usuarioActual.esAdmin()
                ? ventas.findByClienteId(clienteId)
                : ventas.findByClienteIdAndUsuarioId(clienteId, usuarioActual.id());
    }

    @Transactional
    public Venta anular(Long id, String motivo) {
        // Defensa BOLA: solo el dueno de la venta o un ADMIN puede anularla
        Venta venta = ventaVisible(id);
        venta.setEstado("ANULADA");
        // DEFENSA (XSS): el motivo de anulacion se guarda como texto plano
        venta.setObservaciones(SanitizadorHtml.aTextoPlano(motivo));
        Venta guardada = ventas.save(venta);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ANULAR", "VENTA", id, motivo);
        return guardada;
    }

    @Transactional(readOnly = true)
    public List<MovimientoInventario> movimientosDe(Long productoId) {
        return movimientos.findByProductoId(productoId);
    }

    @Transactional(readOnly = true)
    public List<?> buscarMovimientos(String tipo, String desde) {
        return consultasMovimiento.buscar(
                FiltrosConsulta.opcional(tipo, FiltrosConsulta.TIPOS_MOVIMIENTO),
                FiltrosConsulta.fecha(desde, DESDE_POR_DEFECTO));
    }

    private String generarFolio() {
        return "V-" + LocalDateTime.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private HttpServletRequest peticionActual() {
        var atributos = RequestContextHolder.getRequestAttributes();
        if (atributos instanceof ServletRequestAttributes servlet) {
            return servlet.getRequest();
        }
        return null;
    }
}