package com.curso.pv.config;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import com.curso.pv.auth.AuthControlador;
import com.curso.pv.auth.AuthServicio;
import com.curso.pv.reporte.ReporteControlador;
import com.curso.pv.reporte.ReporteServicio;
import com.curso.pv.security.Autoridades;
import com.curso.pv.security.UsuariosDetailsService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = ControlDeAccesoTest.ConfiguracionDePrueba.class)
class ControlDeAccesoTest {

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
    void sinSesionConfiguracionDevuelve401() throws Exception {
        mvc.perform(get("/api/configuracion"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sinSesionDiagnosticoDevuelve401() throws Exception {
        mvc.perform(get("/api/diagnostico"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sinSesionEstructuraBaseDatosDevuelve401() throws Exception {
        mvc.perform(get("/api/reportes/base-datos"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void clienteAutenticadoNoAccedeALaApi() throws Exception {
        Sesion sesion = iniciarSesion("cliente", "cliente");

        mvc.perform(get("/api/configuracion").session(sesion.http()))
                .andExpect(status().isForbidden());
    }

    @Test
    void losEndpointsQueVolcabanSecretosYaNoExisten() throws Exception {
        Sesion sesion = iniciarSesion("vendedor", "vendedor");

        for (String ruta : new String[]{"/api/diagnostico", "/api/configuracion",
                "/api/configuracion/variables", "/api/auth/sesion", "/api/pagos/configuracion"}) {
            mvc.perform(get(ruta).session(sesion.http())).andExpect(status().isNotFound());
        }
    }

    // ---------- RBAC: el rol se revisa en el servidor ----------

    @Test
    void vendedorNoAccedeAFuncionesDeAdmin() throws Exception {
        Sesion sesion = iniciarSesion("vendedor", "vendedor");

        mvc.perform(get("/api/usuarios").session(sesion.http())).andExpect(status().isForbidden());
        mvc.perform(conCsrf(put("/api/usuarios/3"), sesion)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(conCsrf(post("/api/usuarios/1/password"), sesion)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"x\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/reportes/ventas").session(sesion.http())).andExpect(status().isForbidden());
        mvc.perform(conCsrf(post("/api/integraciones/consultar-url"), sesion).param("url", "http://x"))
                .andExpect(status().isForbidden());
        mvc.perform(conCsrf(post("/api/ventas/1/anular"), sesion)).andExpect(status().isForbidden());
        mvc.perform(conCsrf(delete("/api/productos/1"), sesion)).andExpect(status().isForbidden());
        mvc.perform(conCsrf(put("/api/productos/1"), sesion)).andExpect(status().isForbidden());
        mvc.perform(conCsrf(post("/api/categorias"), sesion)).andExpect(status().isForbidden());
        mvc.perform(conCsrf(delete("/api/clientes/1"), sesion)).andExpect(status().isForbidden());
    }

    @Test
    void vendedorSigueViendoElResumenDelInicio() throws Exception {
        Sesion sesion = iniciarSesion("vendedor", "vendedor");

        mvc.perform(get("/api/reportes/resumen").session(sesion.http())).andExpect(status().isOk());
    }

    @Test
    void adminSiAccedeALosReportes() throws Exception {
        Sesion sesion = iniciarSesion("admin", "admin");

        mvc.perform(get("/api/reportes/ventas").session(sesion.http())).andExpect(status().isOk());
    }

    // ---------- HTTP Basic: no hay otra puerta de entrada que el login ----------

    @Test
    void httpBasicNoAutenticaAunqueLasCredencialesSeanCorrectas() throws Exception {
        String basic = java.util.Base64.getEncoder().encodeToString("admin:admin".getBytes());

        mvc.perform(get("/api/reportes/ventas").header("Authorization", "Basic " + basic))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Usuario desactivado con la sesion abierta ----------

    @Test
    void desactivarAUnUsuarioCierraLaSesionQueYaTenia() throws Exception {
        ConfiguracionDePrueba.TEMPORAL_ACTIVO.set(true);
        Sesion sesion = iniciarSesion("temporal", "temporal");
        mvc.perform(get("/api/reportes/resumen").session(sesion.http())).andExpect(status().isOk());

        ConfiguracionDePrueba.TEMPORAL_ACTIVO.set(false);

        mvc.perform(get("/api/reportes/resumen").session(sesion.http())).andExpect(status().isUnauthorized());
        assertTrue(sesion.http().isInvalid(), "La sesion del usuario desactivado debe cerrarse");
    }

    private Sesion iniciarSesion(String username, String password) throws Exception {
        String cuerpo = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";

        MvcResult resultado = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession sesion = (MockHttpSession) resultado.getRequest().getSession(false);
        assertNotNull(sesion, "El login debe crear una sesion");
        Cookie csrf = resultado.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(csrf, "El login debe emitir la cookie XSRF-TOKEN");
        return new Sesion(sesion, csrf);
    }

    private MockHttpServletRequestBuilder conCsrf(MockHttpServletRequestBuilder peticion, Sesion sesion) {
        return peticion.session(sesion.http())
                .cookie(sesion.csrf())
                .header("X-XSRF-TOKEN", sesion.csrfToken());
    }

    private record Sesion(MockHttpSession http, Cookie csrf) {
        String csrfToken() {
            return csrf.getValue();
        }
    }

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, AuthControlador.class,
            ReporteControlador.class})
    static class ConfiguracionDePrueba {

        private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();
        static final java.util.concurrent.atomic.AtomicBoolean TEMPORAL_ACTIVO =
                new java.util.concurrent.atomic.AtomicBoolean(true);

        @Bean
        UsuariosDetailsService usuariosDetailsService() {
            UsuariosDetailsService servicio = mock(UsuariosDetailsService.class);
            // thenAnswer crea un User nuevo en cada login: Spring borra la contrasena del User ya usado
            when(servicio.loadUserByUsername("vendedor")).thenAnswer(i ->
                    User.withUsername("vendedor")
                            .password(BCRYPT.encode("vendedor"))
                            .authorities(Autoridades.de("VENDEDOR"))
                            .build());
            when(servicio.loadUserByUsername("admin")).thenAnswer(i ->
                    User.withUsername("admin")
                            .password(BCRYPT.encode("admin"))
                            .authorities(Autoridades.de("ADMIN"))
                            .build());
            when(servicio.loadUserByUsername("temporal")).thenAnswer(i ->
                    User.withUsername("temporal")
                            .password(BCRYPT.encode("temporal"))
                            .authorities(Autoridades.de("VENDEDOR"))
                            .disabled(!TEMPORAL_ACTIVO.get())
                            .build());
            when(servicio.loadUserByUsername("cliente")).thenAnswer(i ->
                    User.withUsername("cliente")
                            .password(BCRYPT.encode("cliente"))
                            .authorities(Autoridades.de("CLIENTE"))
                            .build());
            return servicio;
        }

        @Bean
        ReporteServicio reporteServicio() {
            return mock(ReporteServicio.class);
        }

        @Bean
        AuthServicio authServicio() {
            return mock(AuthServicio.class);
        }
    }
}
