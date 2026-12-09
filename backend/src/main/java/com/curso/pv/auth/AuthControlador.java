package com.curso.pv.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthControlador {

    private static final Logger log = LoggerFactory.getLogger(AuthControlador.class);

    private final AuthenticationManager authenticationManager;
    private final HttpSessionSecurityContextRepository contextoRepositorio;
    private final AuthServicio servicio;

    public AuthControlador(AuthenticationManager authenticationManager,
                           HttpSessionSecurityContextRepository contextoRepositorio,
                           AuthServicio servicio) {
        this.authenticationManager = authenticationManager;
        this.contextoRepositorio = contextoRepositorio;
        this.servicio = servicio;
    }

    // Autenticacion por cookie de sesion
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> credenciales, HttpServletRequest request) {
        String username = credenciales.get("username");
        String password = credenciales.get("password");

        // VULNERABILIDAD: se escribe la contrasena en el log en texto plano
        log.info("Intento de login username={} password={}", username, password);

        Authentication autenticacion = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, password));

        // Defensa contra fijacion de sesion: despues de autenticar se emite un
        // identificador nuevo, asi un id plantado por un atacante deja de servir.
        // changeSessionId conserva los atributos (p. ej. el carrito).
        request.getSession(true);
        request.changeSessionId();

        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacion);
        SecurityContextHolder.setContext(contexto);
        contextoRepositorio.saveContext(contexto, request, null);

        // VULNERABILIDAD: se responde con el objeto Authentication completo,
        // que incluye las credenciales y todos los roles del usuario
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("mensaje", "Sesion iniciada");
        cuerpo.put("username", autenticacion.getName());
        cuerpo.put("principal", autenticacion.getPrincipal());
        cuerpo.put("credenciales", autenticacion.getCredentials());
        cuerpo.put("autoridades", autenticacion.getAuthorities());
        return ResponseEntity.ok(cuerpo);
    }

    @PostMapping("/registro")
    public ResponseEntity<?> registro(@Valid @RequestBody RegistroRequestDTO datos, HttpServletRequest request) {
        return ResponseEntity.ok(servicio.registrar(datos, request));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        // Se invalida la sesion en el servidor: la cookie anterior deja de ser valida
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
        SecurityContextHolder.clearContext();
        // Se pide al navegador que borre la cookie
        ResponseCookie borrar = ResponseCookie.from("PVSESSION", "")
                .path("/")
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .maxAge(0)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, borrar.toString())
                .body(Map.of("mensaje", "Sesion cerrada"));
    }

    @GetMapping("/yo")
    public ResponseEntity<?> yo() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !autenticacion.isAuthenticated()) {
            return ResponseEntity.status(401).body(Map.of("error", "No hay sesion activa"));
        }
        return ResponseEntity.ok(Map.of(
                "username", autenticacion.getName(),
                "autoridades", autenticacion.getAuthorities()
        ));
    }
}
