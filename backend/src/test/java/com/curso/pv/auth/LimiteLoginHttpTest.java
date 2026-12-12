package com.curso.pv.auth;

import com.curso.pv.common.ManejadorGlobalDeErrores;
import com.curso.pv.security.LimiteIntentosLogin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Prueba rojo/verde: sin el limite, el sexto intento seguiria respondiendo 401. */
class LimiteLoginHttpTest {

    private AuthenticationManager manager;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        manager = mock(AuthenticationManager.class);
        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("mala"));

        mvc = MockMvcBuilders
                .standaloneSetup(new AuthControlador(manager, new HttpSessionSecurityContextRepository(),
                        mock(AuthServicio.class), new LimiteIntentosLogin()))
                .setControllerAdvice(new ManejadorGlobalDeErrores())
                .build();
    }

    @Test
    void despuesDeCincoFallosElLoginResponde429() throws Exception {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS; i++) {
            intentar("admin", "incorrecta").andExpect(status().isUnauthorized());
        }

        intentar("admin", "incorrecta")
                .andExpect(status().isTooManyRequests())
                // Lo que falta para desbloquear: entre 1 y 60 segundos
                .andExpect(header().string("Retry-After", matchesPattern("[1-9]|[1-5][0-9]|60")));
    }

    @Test
    void mientrasEstaBloqueadaNiSiquieraSePruebaLaContrasena() throws Exception {
        for (int i = 0; i < LimiteIntentosLogin.MAX_FALLOS; i++) {
            intentar("admin", "incorrecta");
        }

        intentar("admin", "admin").andExpect(status().isTooManyRequests());
        verify(manager, times(LimiteIntentosLogin.MAX_FALLOS)).authenticate(any());
    }

    private org.springframework.test.web.servlet.ResultActions intentar(String usuario, String contrasena)
            throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + usuario + "\",\"password\":\"" + contrasena + "\"}"));
    }
}
