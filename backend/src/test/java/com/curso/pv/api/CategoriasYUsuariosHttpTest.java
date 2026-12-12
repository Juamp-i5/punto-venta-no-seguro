package com.curso.pv.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.curso.pv.common.ManejadorGlobalDeErrores;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.producto.CategoriaConsultas;
import com.curso.pv.producto.CategoriaControlador;
import com.curso.pv.producto.CategoriaRepositorio;
import com.curso.pv.producto.ProductoConsultas;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.producto.ProductoServicio;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.usuario.UsuarioConsultas;
import com.curso.pv.usuario.UsuarioControlador;
import com.curso.pv.usuario.UsuarioRepositorio;
import com.curso.pv.usuario.UsuarioServicio;

class CategoriasYUsuariosHttpTest {

    private static final long CON_PRODUCTOS = 1L;
    private static final long SIN_PRODUCTOS = 2L;
    private static final long NO_EXISTE = 99L;

    private final CategoriaRepositorio categorias = mock(CategoriaRepositorio.class);
    private final ProductoRepositorio productos = mock(ProductoRepositorio.class);
    private final UsuarioRepositorio usuarios = mock(UsuarioRepositorio.class);
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        when(categorias.existsById(CON_PRODUCTOS)).thenReturn(true);
        when(categorias.existsById(SIN_PRODUCTOS)).thenReturn(true);
        when(categorias.existsById(NO_EXISTE)).thenReturn(false);
        when(categorias.findById(NO_EXISTE)).thenReturn(Optional.empty());
        when(productos.existsByCategoriaId(CON_PRODUCTOS)).thenReturn(true);
        when(productos.existsByCategoriaId(SIN_PRODUCTOS)).thenReturn(false);
        when(usuarios.findById(anyLong())).thenReturn(Optional.empty());

        ServicioAuditoria auditoria = mock(ServicioAuditoria.class);
        UsuarioActual sesion = mock(UsuarioActual.class);
        ProductoServicio productoServicio = new ProductoServicio(productos, mock(ProductoConsultas.class),
                categorias, mock(CategoriaConsultas.class), auditoria, sesion);
        UsuarioServicio usuarioServicio = new UsuarioServicio(usuarios, mock(UsuarioConsultas.class),
                auditoria, sesion, mock(PasswordEncoder.class));

        mvc = MockMvcBuilders.standaloneSetup(
                        new CategoriaControlador(productoServicio),
                        new UsuarioControlador(usuarioServicio))
                .setControllerAdvice(new ManejadorGlobalDeErrores())
                .build();
    }

    @Test
    void borrarUnaCategoriaConProductosResponde409YNoLaBorra() throws Exception {
        mvc.perform(delete("/api/categorias/" + CON_PRODUCTOS))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("La categoria tiene productos"));
        verify(categorias, never()).deleteById(any());
    }

    @Test
    void borrarUnaCategoriaSinProductosLaBorra() throws Exception {
        mvc.perform(delete("/api/categorias/" + SIN_PRODUCTOS))
                .andExpect(status().isOk());
        verify(categorias).deleteById(SIN_PRODUCTOS);
    }

    @Test
    void borrarUnaCategoriaQueNoExisteResponde404() throws Exception {
        mvc.perform(delete("/api/categorias/" + NO_EXISTE))
                .andExpect(status().isNotFound());
        verify(categorias, never()).deleteById(any());
    }

    @Test
    void pedirUnaCategoriaQueNoExisteResponde404() throws Exception {
        mvc.perform(get("/api/categorias/" + NO_EXISTE))
                .andExpect(status().isNotFound());
    }

    @Test
    void pedirUnUsuarioQueNoExisteResponde404() throws Exception {
        mvc.perform(get("/api/usuarios/" + NO_EXISTE))
                .andExpect(status().isNotFound());
    }
}
