package com.curso.pv.security;

import com.curso.pv.auth.AuthServicio;
import com.curso.pv.auth.RegistroRequestDTO;
import com.curso.pv.config.SecurityConfig;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.usuario.MigracionContrasenas;
import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultasInseguras;
import com.curso.pv.usuario.UsuarioRepositorio;
import com.curso.pv.usuario.UsuarioRequestDTO;
import com.curso.pv.usuario.UsuarioServicio;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas rojo/verde de "cifrado en reposo" 01: las contrasenas se guardan
 * como hash BCrypt. Usan el mismo codificador que la aplicacion (SecurityConfig).
 */
class ContrasenasConHashTest {

    private static final Pattern HASH_BCRYPT = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$.{53}$");

    private final PasswordEncoder codificador = new SecurityConfig().codificadorDeContrasenas();
    private final UsuarioRepositorio usuarios = mock(UsuarioRepositorio.class);

    @Test
    void registroGuardaElHashYNoLaContrasena() {
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        AuthServicio servicio = new AuthServicio(usuarios, mock(UsuarioConsultasInseguras.class),
                mock(ServicioAuditoria.class), codificador);

        servicio.registrar(new RegistroRequestDTO("nuevo", "mi-clave", null, null), mock(HttpServletRequest.class));

        String guardada = guardado().getPassword();
        assertNotEquals("mi-clave", guardada);
        assertTrue(HASH_BCRYPT.matcher(guardada).matches(), "No es un hash BCrypt: " + guardada);
        assertTrue(codificador.matches("mi-clave", guardada));
    }

    @Test
    void crearYCambiarContrasenaGuardanElHash() {
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        UsuarioServicio servicio = new UsuarioServicio(usuarios, mock(UsuarioConsultasInseguras.class),
                mock(ServicioAuditoria.class), mock(UsuarioActual.class), codificador);

        Usuario nuevo = servicio.crear(new UsuarioRequestDTO("otro", "clave-1", "Otro", null, "VENDEDOR", true));
        assertTrue(HASH_BCRYPT.matcher(nuevo.getPassword()).matches());

        when(usuarios.findById(1L)).thenReturn(Optional.of(nuevo));
        servicio.cambiarPassword(1L, "clave-2");
        assertTrue(HASH_BCRYPT.matcher(nuevo.getPassword()).matches());
        assertTrue(codificador.matches("clave-2", nuevo.getPassword()));
    }

    @Test
    void elLoginYaNoAceptaUnaContrasenaGuardadaEnClaro() {
        // Si alguien escribe una contrasena en claro directo en la base, ya no sirve para entrar
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(username ->
                User.withUsername("admin").password("admin").authorities(Autoridades.de("ADMIN")).build());
        proveedor.setPasswordEncoder(codificador);

        assertThrows(BadCredentialsException.class, () ->
                proveedor.authenticate(new UsernamePasswordAuthenticationToken("admin", "admin")));
    }

    @Test
    void elSeedNoTieneContrasenasEnClaroYLasDeSiempreSiguenSirviendo() throws Exception {
        String seed = Files.readString(Path.of("../database/seed.sql"));
        Map<String, String> esperadas = Map.of("admin", "admin", "admin2", "123456",
                "vendedor", "vendedor", "cajero", "cajero");

        Matcher fila = Pattern.compile("\\('(\\w+)',\\s*'([^']*)'").matcher(
                seed.substring(seed.indexOf("INSERT INTO usuarios"), seed.indexOf(";", seed.indexOf("INSERT INTO usuarios"))));
        int revisadas = 0;
        while (fila.find()) {
            String username = fila.group(1);
            String password = fila.group(2);
            assertTrue(HASH_BCRYPT.matcher(password).matches(), "Contrasena en claro en el seed para " + username);
            assertTrue(codificador.matches(esperadas.get(username), password), "Hash incorrecto para " + username);
            revisadas++;
        }
        assertEquals(4, revisadas);
    }

    @Test
    void laMigracionHasheaLasContrasenasViejasYNoTocaLosHashes() {
        Usuario enClaro = new Usuario();
        enClaro.setUsername("viejo");
        enClaro.setPassword("vendedor");
        Usuario conHash = new Usuario();
        conHash.setUsername("nuevo");
        String hash = codificador.encode("otra");
        conHash.setPassword(hash);
        when(usuarios.findAll()).thenReturn(List.of(enClaro, conHash));

        new MigracionContrasenas(usuarios, codificador).run(null);

        assertTrue(codificador.matches("vendedor", enClaro.getPassword()));
        assertEquals(hash, conHash.getPassword());
    }

    private Usuario guardado() {
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(captor.capture());
        return captor.getValue();
    }
}
