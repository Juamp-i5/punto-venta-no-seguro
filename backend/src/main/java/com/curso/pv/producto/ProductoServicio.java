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

import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.Paths;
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
    public Categoria obtenerCategoria(Long id) {
        return categorias.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La categoria no existe"));
    }

    @Transactional(readOnly = true)
    public List<?> buscarCategorias(String texto) {
        return consultasCategoria.buscar(texto);
    }

    @Transactional
    public Producto crear(ProductoRequestDTO datos, MultipartFile imagen) {
        validarCategoria(datos.categoriaId());
        Producto producto = new Producto();
        copiar(datos, producto);
        if (imagen != null && !imagen.isEmpty()) {
            producto.setImagenPath(subirImagen(imagen));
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
        validarCategoria(datos.categoriaId());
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

    @Transactional
    public void eliminarCategoria(Long id) {
        if (!categorias.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La categoria no existe");
        }
        if (productos.existsByCategoriaId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La categoria tiene productos");
        }
        categorias.deleteById(id);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ELIMINAR", "CATEGORIA", id,
                Map.of("id", id));
    }

    private void validarCategoria(Long categoriaId) {
        if (categoriaId != null && !categorias.existsById(categoriaId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La categoria no existe");
        }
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

    private String subirImagen(MultipartFile imagen) {
        Path destino = AlmacenImagenes.guardar(imagen, Paths.get(DIRECTORIO_SUBIDAS));
        return DIRECTORIO_SUBIDAS + "/" + destino.getFileName();
    }
}
