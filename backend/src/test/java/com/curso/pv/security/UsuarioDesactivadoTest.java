package com.curso.pv.security;

import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultas;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UsuarioDesactivadoTest {

    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

    private final UsuarioConsultas consultas = mock(UsuarioConsultas.class);
    private final DaoAuthenticationProvider proveedor = crearProveedor();

    @Test
    void unUsuarioDesactivadoNoPuedeIniciarSesion() {
        when(consultas.porUsername("baja")).thenReturn(usuario("baja", false));

        assertThrows(DisabledException.class, () -> proveedor.authenticate(
                new UsernamePasswordAuthenticationToken("baja", "clave")));
    }

    @Test
    void unUsuarioActivoSiPuedeIniciarSesion() {
        when(consultas.porUsername("activo")).thenReturn(usuario("activo", true));

        assertTrue(proveedor.authenticate(
                new UsernamePasswordAuthenticationToken("activo", "clave")).isAuthenticated());
    }

    private DaoAuthenticationProvider crearProveedor() {
        DaoAuthenticationProvider dao = new DaoAuthenticationProvider(new UsuariosDetailsService(consultas));
        dao.setPasswordEncoder(BCRYPT);
        return dao;
    }

    private static Usuario usuario(String username, boolean activo) {
        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setPassword(BCRYPT.encode("clave"));
        usuario.setRol("VENDEDOR");
        usuario.setActivo(activo);
        return usuario;
    }
}
