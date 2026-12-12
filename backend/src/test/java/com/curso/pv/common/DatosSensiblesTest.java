package com.curso.pv.common;

import com.curso.pv.security.LimiteIntentosLogin;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.curso.pv.auth.AuthControlador;
import com.curso.pv.auth.AuthServicio;
import com.curso.pv.log.AuditoriaRepositorio;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.log.Auditoria;
import com.curso.pv.pago.Pago;
import com.curso.pv.pago.PagoControlador;
import com.curso.pv.pago.PagoRepositorio;
import com.curso.pv.pago.PagoServicio;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultas;
import com.curso.pv.usuario.UsuarioControlador;
import com.curso.pv.usuario.UsuarioRepositorio;
import com.curso.pv.usuario.UsuarioServicio;
import com.curso.pv.venta.VentaRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Pruebas rojo/verde del reporte "Datos sensibles" (el numero es el del hallazgo). */
class DatosSensiblesTest {

    private static final String CLAVE = "clave-super-secreta";
    private static final String PAN = "4111111111111111";

    private final BCryptPasswordEncoder codificador = new BCryptPasswordEncoder();
    private final AuthenticationManager manager = mock(AuthenticationManager.class);
    private final UsuarioRepositorio usuarios = mock(UsuarioRepositorio.class);
    private final PagoRepositorio pagos = mock(PagoRepositorio.class);
    private final AuditoriaRepositorio auditorias = mock(AuditoriaRepositorio.class);
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        ServicioAuditoria auditoria = new ServicioAuditoria(auditorias);
        UsuarioActual actual = mock(UsuarioActual.class);
        // Estas pruebas revisan datos sensibles, no BOLA: se usa un ADMIN que ve todas las ventas
        when(actual.esAdmin()).thenReturn(true);
        when(actual.puedeAcceder(any())).thenCallRealMethod();
        VentaRepositorio ventas = mock(VentaRepositorio.class);
        when(ventas.findById(any())).thenReturn(Optional.of(new com.curso.pv.venta.Venta()));
        when(ventas.buscarParaCobrar(any())).thenReturn(Optional.of(new com.curso.pv.venta.Venta()));
        UsuarioConsultas consultas = mock(UsuarioConsultas.class);
        when(usuarios.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        when(pagos.save(any(Pago.class))).thenAnswer(i -> i.getArgument(0));

        mvc = MockMvcBuilders.standaloneSetup(
                        new AuthControlador(manager, new HttpSessionSecurityContextRepository(),
                                new AuthServicio(usuarios, consultas, auditoria, codificador), new LimiteIntentosLogin()),
                        new UsuarioControlador(new UsuarioServicio(usuarios, consultas, auditoria, actual, codificador)),
                        new PagoControlador(new PagoServicio(pagos, ventas, auditoria, actual)))
                .setControllerAdvice(new ManejadorGlobalDeErrores())
                .build();
    }

    // ---------- 01: stack trace ----------

    @Test
    void loginFallidoDevuelve401SinDetallesInternos() throws Exception {
        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("detalle interno"));

        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"x\",\"password\":\"y\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json("{\"error\":\"Usuario o contraseña incorrectos\"}",
                        org.springframework.test.json.JsonCompareMode.STRICT));
    }

    @Test
    void errorInesperadoDevuelve500Generico() throws Exception {
        when(usuarios.findAll()).thenThrow(new IllegalStateException("SELECT secreto FROM tabla"));

        mvc.perform(get("/api/usuarios"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString("secreto"))))
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(jsonPath("$.stackTrace").doesNotExist());
    }

    @Test
    void peticionesMalFormadasConservanUnCodigo4xx() throws Exception {
        mvc.perform(json(post("/api/auth/login"), "{no-es-json")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/usuarios/abc")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/auth/login")).andExpect(status().isMethodNotAllowed());
    }

    // ---------- 04: login ----------

    @Test
    void loginNoDevuelveCredenciales() throws Exception {
        when(manager.authenticate(any())).thenReturn(UsernamePasswordAuthenticationToken.authenticated(
                "admin", CLAVE, List.of(new SimpleGrantedAuthority("ROL_ADMIN"))));

        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"admin\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoridades[0].authority").value("ROL_ADMIN"))
                .andExpect(jsonPath("$.principal").doesNotExist())
                .andExpect(content().string(not(containsString(CLAVE))));
    }

    // ---------- 06: contrasenas de usuarios ----------

    @Test
    void usuariosNoDevuelvenLaContrasena() throws Exception {
        when(usuarios.findAll()).thenReturn(List.of(usuario()));

        mvc.perform(get("/api/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("admin"))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    void registroAceptaLaContrasenaPeroNoLaDevuelveNiLaAudita() throws Exception {
        String cuerpo = "{\"username\":\"nuevo\",\"password\":\"" + CLAVE + "\"}";

        mvc.perform(json(post("/api/auth/registro"), cuerpo))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(CLAVE))));

        assertFalse(auditado().contains(CLAVE));
    }

    @Test
    void crearUsuarioSigueGuardandoLaContrasena() throws Exception {
        mvc.perform(json(post("/api/usuarios"), "{\"username\":\"n\",\"nombre\":\"Nuevo\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        // Se guarda el hash BCrypt, no la contrasena en claro
        assertTrue(codificador.matches(CLAVE, guardado.getValue().getPassword()));
    }

    @Test
    void actualizarSinContrasenaConservaLaActual() throws Exception {
        Usuario existente = usuario();
        when(usuarios.findById(1L)).thenReturn(Optional.of(existente));

        mvc.perform(json(put("/api/usuarios/1"),
                        "{\"username\":\"admin\",\"nombre\":\"Otro\",\"password\":\"\",\"rol\":\"ADMIN\",\"activo\":true}"))
                .andExpect(status().isOk());

        assertEquals(CLAVE, existente.getPassword());
        assertEquals("Otro", existente.getNombre());
    }

    @Test
    void cambiarContrasenaNoLaAceptaEnLaUrlNiLaAudita() throws Exception {
        Usuario existente = usuario();
        when(usuarios.findById(1L)).thenReturn(Optional.of(existente));

        mvc.perform(post("/api/usuarios/1/password").param("password", "otra"))
                .andExpect(status().isBadRequest());
        assertEquals(CLAVE, existente.getPassword());

        mvc.perform(json(post("/api/usuarios/1/password"), "{\"password\":\"clave-nueva\"}"))
                .andExpect(status().isOk());
        assertTrue(codificador.matches("clave-nueva", existente.getPassword()));
        assertFalse(auditado().contains("clave-nueva"));
    }

    // ---------- 07 y 08: tarjetas y pasarela ----------

    @Test
    void pagosDevuelvenLaTarjetaEnmascarada() throws Exception {
        when(pagos.findAll()).thenReturn(List.of(pago()));
        when(pagos.findByVentaId(1L)).thenReturn(List.of(pago()));
        when(pagos.findByNumeroTarjetaEndingWith("1111")).thenReturn(List.of(pago()));

        for (String ruta : List.of("/api/pagos", "/api/pagos/venta/1", "/api/pagos/tarjeta?ultimos4=1111")) {
            mvc.perform(get(ruta))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].numeroTarjeta").value("**** 1111"))
                    .andExpect(content().string(not(containsString("12/30"))));
        }
    }

    @Test
    void noSePuedeBuscarPorElNumeroCompleto() throws Exception {
        mvc.perform(get("/api/pagos/tarjeta").param("ultimos4", PAN)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/pagos/tarjeta").param("numero", PAN)).andExpect(status().isBadRequest());
        verifyNoInteractions(pagos);
    }

    @Test
    void procesarNoFiltraTarjetaNiLlavesEnRespuestaLogNiAuditoria() throws Exception {
        Logger raiz = (Logger) LoggerFactory.getLogger("com.curso.pv");
        ListAppender<ILoggingEvent> capturador = new ListAppender<>();
        capturador.start();
        raiz.addAppender(capturador);
        try {
            mvc.perform(json(post("/api/pagos/procesar"),
                            "{\"ventaId\":1,\"titular\":\"Ana\",\"numeroTarjeta\":\"" + PAN
                                    + "\",\"cvv\":\"987\",\"fechaVencimiento\":\"12/30\",\"monto\":\"10\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.numeroTarjeta").value("**** 1111"))
                    .andExpect(jsonPath("$.apiKeyUtilizada").doesNotExist());
        } finally {
            raiz.detachAppender(capturador);
        }

        assertFalse(auditado().contains(PAN));
        for (ILoggingEvent evento : capturador.list) {
            assertFalse(evento.getFormattedMessage().contains(PAN));
        }
    }

    // ---------- 05 y ADR 003 ----------

    @Test
    void elFrontendNoGuardaNiImprimeDatosSensibles() throws Exception {
        try (var archivos = Files.walk(Path.of("../frontend/src"))) {
            for (Path archivo : archivos.filter(Files::isRegularFile).toList()) {
                String codigo = Files.readString(archivo);
                assertFalse(codigo.contains("localStorage.setItem"), archivo + " guarda en localStorage");
                assertFalse(codigo.contains("console.log"), archivo + " imprime en la consola");
            }
        }
    }

    @Test
    void noHayContrasenasDeMySqlEscritasEnArchivosVersionados() throws Exception {
        for (String archivo : List.of("../docker-compose.yml", "../database/init.sql",
                "src/main/resources/application.yml")) {
            String contenido = Files.readString(Path.of(archivo));
            assertFalse(contenido.contains("root123") || contenido.contains("app123"), archivo);
        }
    }

    @Test
    void laConexionAMySqlVaCifradaYElSqlNoSeEscribeEnElLog() throws Exception {
        String yml = Files.readString(Path.of("src/main/resources/application.yml"));
        assertFalse(yml.contains("show-sql: true") || yml.contains("org.hibernate.SQL: DEBUG"));
        for (String archivo : List.of("src/main/resources/application.yml", "../docker-compose.yml",
                "../.env.example")) {
            String contenido = Files.readString(Path.of(archivo));
            assertFalse(contenido.contains("useSSL=false"), archivo);
        }
    }

    @Test
    void unaIntegracionFallidaNoRevelaLaRedInterna() throws Exception {
        MockMvc integraciones = MockMvcBuilders.standaloneSetup(
                new com.curso.pv.integracion.IntegracionControlador(
                        new com.curso.pv.integracion.IntegracionServicio())).build();

        // /verificar-host se elimino (reporte SSRF); se usa /consultar-url contra un puerto interno cerrado
        integraciones.perform(post("/api/integraciones/consultar-url")
                        .param("url", "http://127.0.0.1:1/"))
                .andExpect(jsonPath("$.estado").value("RECHAZADO"))
                .andExpect(jsonPath("$.error").value("Destino no permitido"))
                .andExpect(content().string(not(containsString("Connection refused"))));
    }

    private String auditado() {
        ArgumentCaptor<Auditoria> registro = ArgumentCaptor.forClass(Auditoria.class);
        verify(auditorias).save(registro.capture());
        return registro.getValue().getDetalles();
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder json(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private static Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setUsername("admin");
        usuario.setPassword(CLAVE);
        return usuario;
    }

    private static Pago pago() {
        Pago pago = new Pago();
        pago.setVentaId(1L);
        pago.setNumeroTarjeta(PAN);
        pago.setFechaVencimiento("12/30");
        return pago;
    }
}
