package com.curso.pv.config;

import com.curso.pv.security.CodificadorEnClaro;
import com.curso.pv.security.UsuariosDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain cadenaDeSeguridad(HttpSecurity http,
                                                 HttpSessionSecurityContextRepository contextoRepositorio) throws Exception {
        http
                // VULNERABILIDAD: sin proteccion CSRF
                .csrf(csrf -> csrf.disable())
                .cors(cors -> { })
                // DEFENSA (XSS): cabeceras de seguridad para la API y el reporte HTML
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'"))
                        .contentTypeOptions(contentType -> { })
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))

                // Defensa contra fijacion de sesion: si Spring autentica (p. ej. por un filtro),
                // se cambia el identificador de sesion. El login manual de AuthControlador
                // tambien lo cambia de forma explicita.
                .sessionManagement(sesion -> sesion
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixacion -> fixacion.changeSessionId()))

                // VULNERABILIDAD: se reutiliza la sesion existente sin validar su origen
                .securityContext(contexto -> contexto.securityContextRepository(contextoRepositorio))

                // La API solo es accesible con una sesion de VENDEDOR o ADMIN.
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/registro").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/salud").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/**").hasAnyAuthority("ROL_ADMIN", "ROL_VENDEDOR")
                        .anyRequest().permitAll())
                .exceptionHandling(excepciones -> excepciones
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))

                // VULNERABILIDAD: HTTP Basic habilitado, las credenciales viajan en cada peticion
                .httpBasic(basic -> { })
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable());

        return http.build();
    }

    @Bean
    public HttpSessionSecurityContextRepository contextoRepositorio() {
        // VULNERABILIDAD: la sesion se guarda tal cual en el contenedor, sin cifrar
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityContextRepository securityContextRepository(HttpSessionSecurityContextRepository repositorio) {
        return repositorio;
    }

    @Bean
    public DaoAuthenticationProvider proveedorDeAutenticacion(UsuariosDetailsService detailsService) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(detailsService);
        // VULNERABILIDAD: comparacion de contrasenas en texto plano
        proveedor.setPasswordEncoder(new CodificadorEnClaro());
        return proveedor;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }
}
