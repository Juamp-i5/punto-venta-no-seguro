package com.curso.pv.config;

import com.curso.pv.auth.AuthControlador;
import com.curso.pv.auth.AuthServicio;
import com.curso.pv.security.Autoridades;
import com.curso.pv.security.UsuariosDetailsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas rojo/verde de CSRF: fallan con csrf().disable() y pasan con la
 * proteccion activa (token en cookie XSRF-TOKEN devuelto en X-XSRF-TOKEN).
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = CsrfTest.ConfiguracionDePrueba.class)
class CsrfTest {

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        FilterChainProxy cadenaDeSeguridad =
                contexto.getBean("springSecurityFilterChain", FilterChainProxy.class);
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(cadenaDeSeguridad)
                .build();
    }

    @Test
    void peticionDeEstadoSinTokenCsrfEsRechazada() throws Exception {
        // Con csrf().disable() esto devolveria 401; con CSRF activo es 403.
        mvc.perform(post("/api/prueba"))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginNoExigeTokenCsrf() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"vendedor\",\"password\":\"vendedor\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void loginEmiteLaCookieDelTokenCsrf() throws Exception {
        MvcResult resultado = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"vendedor\",\"password\":\"vendedor\"}"))
                .andExpect(status().isOk())
                .andReturn();

        assertNotNull(resultado.getResponse().getCookie("XSRF-TOKEN"),
                "El login debe emitir la cookie XSRF-TOKEN para que la SPA la devuelva");
    }

    @Test
    void peticionDeEstadoConTokenCsrfValidoLlegaAlControlador() throws Exception {
        MvcResult login = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"vendedor\",\"password\":\"vendedor\"}"))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession sesion = (MockHttpSession) login.getRequest().getSession(false);
        jakarta.servlet.http.Cookie cookie = login.getResponse().getCookie("XSRF-TOKEN");
        String token = cookie.getValue();

        // El navegador reenvia la cookie y axios la cabecera; en MockMvc hay que
        // simular ambas para que el token leido del request coincida.
        mvc.perform(post("/api/prueba").session(sesion)
                        .cookie(cookie)
                        .header("X-XSRF-TOKEN", token))
                .andExpect(status().isOk());
    }

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, AuthControlador.class})
    static class ConfiguracionDePrueba {

        private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

        @Bean
        UsuariosDetailsService usuariosDetailsService() {
            UsuariosDetailsService servicio = mock(UsuariosDetailsService.class);
            when(servicio.loadUserByUsername("vendedor")).thenAnswer(i ->
                    User.withUsername("vendedor")
                            .password(BCRYPT.encode("vendedor"))
                            .authorities(Autoridades.de("VENDEDOR"))
                            .build());
            return servicio;
        }

        @Bean
        AuthServicio authServicio() {
            return mock(AuthServicio.class);
        }

        @Bean
        PruebaControlador pruebaControlador() {
            return new PruebaControlador();
        }
    }

    @RestController
    static class PruebaControlador {
        @PostMapping("/api/prueba")
        Map<String, String> prueba() {
            return Map.of("ok", "true");
        }
    }
}
