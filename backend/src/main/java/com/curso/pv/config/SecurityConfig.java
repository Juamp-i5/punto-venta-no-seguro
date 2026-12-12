package com.curso.pv.config;

import com.curso.pv.security.Autoridades;
import com.curso.pv.security.CsrfCookieFilter;
import com.curso.pv.security.FiltroUsuarioActivo;
import com.curso.pv.security.LimiteIntentosLogin;
import com.curso.pv.security.UsuariosDetailsService;
import org.springframework.boot.web.server.servlet.CookieSameSiteSupplier;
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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain cadenaDeSeguridad(HttpSecurity http,
                                                 HttpSessionSecurityContextRepository contextoRepositorio,
                                                 UsuariosDetailsService usuarios) throws Exception {
        http
                // DEFENSA (CSRF): token en cookie legible por la SPA, que lo devuelve
                // en la cabecera X-XSRF-TOKEN. Se usa el handler sin XOR para que el
                // valor de la cookie coincida con la cabecera. Login y registro quedan
                // exentos porque antes de autenticarse todavia no hay token disponible.
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .ignoringRequestMatchers(
                                PathPatternRequestMatcher.pathPattern(HttpMethod.POST, "/api/auth/login"),
                                PathPatternRequestMatcher.pathPattern(HttpMethod.POST, "/api/auth/registro")))
                // DEFENSA (CSRF): emite la cookie XSRF-TOKEN en cada respuesta
                // para que la SPA pueda devolver el token en X-XSRF-TOKEN.
                .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)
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

                .securityContext(contexto -> contexto.securityContextRepository(contextoRepositorio))

                // RBAC en el servidor: la API pide sesion y ademas el rol adecuado.
                // Las reglas se evaluan en orden; la primera que coincide decide.
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/registro").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/salud").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // Solo ADMIN: administracion de usuarios, reportes, integraciones,
                        // anular ventas y mantener el catalogo
                        .requestMatchers("/api/usuarios/**").hasAuthority(Autoridades.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/reportes/resumen")
                                .hasAnyAuthority(Autoridades.ADMIN, Autoridades.VENDEDOR)
                        .requestMatchers("/api/reportes/**").hasAuthority(Autoridades.ADMIN)
                        .requestMatchers("/api/integraciones/**").hasAuthority(Autoridades.ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/ventas/*/anular").hasAuthority(Autoridades.ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/productos/**", "/api/categorias/**")
                                .hasAuthority(Autoridades.ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/productos/**", "/api/categorias/**")
                                .hasAuthority(Autoridades.ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/productos/**", "/api/categorias/**",
                                "/api/clientes/**").hasAuthority(Autoridades.ADMIN)

                        // ADMIN y VENDEDOR: vender, cobrar, consultar catalogo y clientes
                        .requestMatchers("/api/**").hasAnyAuthority(Autoridades.ADMIN, Autoridades.VENDEDOR)
                        .anyRequest().permitAll())
                .exceptionHandling(excepciones -> excepciones
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))

                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())

                .addFilterAfter(new FiltroUsuarioActivo(usuarios), AnonymousAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public LimiteIntentosLogin limiteIntentosLogin() {
        return new LimiteIntentosLogin();
    }

    @Bean
    public CookieSameSiteSupplier cookieDeSesionMismoSitio() {
        // DEFENSA (CSRF): refuerzo en codigo del SameSite de la cookie de sesion,
        // ademas de la configuracion en application.yml.
        return CookieSameSiteSupplier.ofStrict().whenHasName("PVSESSION");
    }

    @Bean
    public HttpSessionSecurityContextRepository contextoRepositorio() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityContextRepository securityContextRepository(HttpSessionSecurityContextRepository repositorio) {
        return repositorio;
    }

    @Bean
    public PasswordEncoder codificadorDeContrasenas() {
        // ADR 002: hash BCrypt con sal por usuario; nunca se guarda ni se compara en claro
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider proveedorDeAutenticacion(UsuariosDetailsService detailsService,
                                                              PasswordEncoder codificador) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(detailsService);
        proveedor.setPasswordEncoder(codificador);
        return proveedor;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }
}
