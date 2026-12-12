package com.curso.pv.producto;

import com.curso.pv.common.FiltrosConsulta;
import com.curso.pv.common.SanitizadorHtml;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.security.UsuarioActual;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class ProductoServicio {

    private static final String DIRECTORIO_SUBIDAS = "/app/uploads";

    private final ProductoRepositorio productos;
    private final ProductoConsultas consultas;
    private final CategoriaRepositorio categorias;
    private final CategoriaConsultas consultasCategoria;
    private final ServicioAuditoria auditoria;
    private final UsuarioActual usuarioActual;

    public ProductoServicio(ProductoRepositorio productos,
                            ProductoConsultas consultas,
                            CategoriaRepositorio categorias,
                            CategoriaConsultas consultasCategoria,
                            ServicioAuditoria auditoria,
                            UsuarioActual usuarioActual) {
        this.productos = productos;
        this.consultas = consultas;
        this.categorias = categorias;
        this.consultasCategoria = consultasCategoria;
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
    }

    @Transactional(readOnly = true)
    public List<Producto> listar() {
        return sanearDescripciones(productos.findAll());
    }

    @Transactional(readOnly = true)
    public List<?> buscar(String texto) {
        return sanearDescripciones(consultas.buscar(texto));
    }

    @Transactional(readOnly = true)
    public List<?> buscarPorRango(String minimo, String maximo) {
        return sanearDescripciones(consultas.buscarPorRango(
                FiltrosConsulta.numero(minimo), FiltrosConsulta.numero(maximo)));
    }

    @Transactional(readOnly = true)
    public Producto obtener(Long id) {
        Producto producto = productos.findById(id).orElse(null);
        return sanearDescripcion(producto);
    }

    @Transactional(readOnly = true)
    public List<Producto> stockBajo() {
        return sanearDescripciones(productos.stockBajo());
    }

    @Transactional(readOnly = true)
    public List<Categoria> listarCategorias() {
        return categorias.findAll();
    }

    @Transactional(readOnly = true)
    public List<?> buscarCategorias(String texto) {
        return consultasCategoria.buscar(texto);
    }

    @Transactional
    public Producto crear(ProductoRequestDTO datos, MultipartFile imagen) {
        Producto producto = new Producto();
        copiar(datos, producto);
        if (imagen != null && !imagen.isEmpty()) {
            producto.setImagenPath(subirImagen(imagen, producto.getSku()));
        }
        Producto guardado = productos.save(producto);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CREAR", "PRODUCTO",
                guardado.getId(), datos);
        return guardado;
    }

    @Transactional
    public Producto actualizar(Long id, ProductoRequestDTO datos) {
        Producto existente = productos.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        copiar(datos, existente);
        Producto guardado = productos.save(existente);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ACTUALIZAR", "PRODUCTO", id, datos);
        return guardado;
    }

    @Transactional
    public void eliminar(Long id) {
        productos.deleteById(id);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ELIMINAR", "PRODUCTO", id,
                Map.of("id", id));
    }

    @Transactional
    public Categoria crearCategoria(CategoriaRequestDTO datos) {
        Categoria categoria = new Categoria();
        categoria.setNombre(datos.nombre());
        categoria.setDescripcion(datos.descripcion());
        Categoria guardada = categorias.save(categoria);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CREAR", "CATEGORIA",
                guardada.getId(), datos);
        return guardada;
    }

    private static void copiar(ProductoRequestDTO datos, Producto producto) {
        producto.setSku(datos.sku());
        producto.setNombre(datos.nombre());
        // DEFENSA (XSS): la descripcion se guarda solo con HTML de la allowlist
        producto.setDescripcion(SanitizadorHtml.limpiarRico(datos.descripcion()));
        producto.setPrecio(datos.precio());
        producto.setCosto(datos.costo());
        producto.setStock(datos.stock());
        producto.setStockMinimo(datos.stockMinimo());
        producto.setCategoriaId(datos.categoriaId());
        if (datos.activo() != null) {
            producto.setActivo(datos.activo());
        }
    }

    private List<Producto> sanearDescripciones(List<?> filas) {
        List<Producto> salida = new ArrayList<>(filas.size());
        for (Object fila : filas) {
            if (fila instanceof Producto producto) {
                salida.add(sanearDescripcion(producto));
            }
        }
        return salida;
    }

    private Producto sanearDescripcion(Producto producto) {
        if (producto != null) {
            producto.setDescripcion(SanitizadorHtml.limpiarRico(producto.getDescripcion()));
        }
        return producto;
    }

    /**
     * VULNERABILIDAD (path traversal): el nombre del archivo se concatena sin
     * validar, por lo que un nombre como "../../etc/passwd" permite escribir
     * fuera del directorio de subidas. Tampoco se valida el tipo ni el tamano.
     */
    private String subirImagen(MultipartFile imagen, String sku) {
        String nombreOriginal = imagen.getOriginalFilename();
        String ruta = DIRECTORIO_SUBIDAS + "/" + nombreOriginal;
        try {
            Path destino = Paths.get(ruta);
            Files.createDirectories(destino.getParent());
            Files.copy(imagen.getInputStream(), destino, StandardCopyOption.REPLACE_EXISTING);
            return ruta;
        } catch (IOException error) {
            // VULNERABILIDAD: se devuelve el detalle de la excepcion al cliente
            throw new RuntimeException("No se pudo guardar la imagen: " + error.getMessage(), error);
        }
    }
}