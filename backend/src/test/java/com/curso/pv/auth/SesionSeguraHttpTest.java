package com.curso.pv.auth;

import com.curso.pv.security.LimiteIntentosLogin;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import com.curso.pv.common.ManejadorGlobalDeErrores;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.usuario.UsuarioConsultas;
import com.curso.pv.usuario.UsuarioRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas rojo/verde de gestion de sesiones: fallan con el codigo vulnerable
 * y pasan con las correcciones.
 */
class SesionSeguraHttpTest {

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        AuthenticationManager manager = mock(AuthenticationManager.class);
        when(manager.authenticate(any())).thenReturn(UsernamePasswordAuthenticationToken.authenticated(
                "vendedor", null, List.of(new SimpleGrantedAuthority("ROLE_VENDEDOR"))));

        AuthServicio servicio = new AuthServicio(mock(UsuarioRepositorio.class),
                mock(UsuarioConsultas.class), mock(ServicioAuditoria.class), new BCryptPasswordEncoder());

        mvc = MockMvcBuilders
                .standaloneSetup(new AuthControlador(manager, new HttpSessionSecurityContextRepository(), servicio, new LimiteIntentosLogin()))
                .setControllerAdvice(new ManejadorGlobalDeErrores())
                .build();
    }

    @Test
    void loginCambiaElIdentificadorDeSesion() throws Exception {
        // El atacante planta este identificador en la victima antes del login
        MockHttpSession sesion = new MockHttpSession(null, "id-plantado-por-atacante");

        mvc.perform(post("/api/auth/login").session(sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"vendedor\",\"password\":\"vendedor\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").doesNotExist());

        assertNotEquals("id-plantado-por-atacante", sesion.getId());
    }

    @Test
    void logoutInvalidaLaSesionEnElServidor() throws Exception {
        MockHttpSession sesion = new MockHttpSession();

        mvc.perform(post("/api/auth/logout").session(sesion))
                .andExpect(status().isOk());

        assertTrue(sesion.isInvalid());
    }

    @Test
    void noExistenEndpointsQueExponenOFijanLaSesion() throws Exception {
        // Sin el manejador global (hoy responde 200 con stacktrace a todo, se corrige aparte)
        MockMvc sinManejador = MockMvcBuilders.standaloneSetup(new AuthControlador(
                mock(AuthenticationManager.class), new HttpSessionSecurityContextRepository(),
                mock(AuthServicio.class), new LimiteIntentosLogin())).build();

        sinManejador.perform(post("/api/auth/fijar-sesion").param("sessionId", "abc"))
                .andExpect(status().isNotFound());
        sinManejador.perform(get("/api/auth/sesion"))
                .andExpect(status().isNotFound());
    }

    @Test
    void cookieDeSesionConfiguradaDeFormaSegura() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Properties p = yaml.getObject();

        assertEquals("true", p.getProperty("server.servlet.session.cookie.http-only"));
        assertEquals("${SESSION_COOKIE_SECURE:true}", p.getProperty("server.servlet.session.cookie.secure"));
        assertEquals("strict", p.getProperty("server.servlet.session.cookie.same-site"));
        assertEquals("30m", p.getProperty("server.servlet.session.timeout"));
        assertEquals("false", p.getProperty("server.servlet.session.persistent"));
    }
}
