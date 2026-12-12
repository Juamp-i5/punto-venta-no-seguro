package com.curso.pv.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * DEFENSA (CSRF): fuerza la materializacion del token en cada peticion para que
 * la cookie XSRF-TOKEN se emita en la respuesta. Sin esto, el token solo se
 * generaria al llegar una peticion de estado sin token (demasiado tarde): la SPA
 * no tendria de donde leerlo antes de hacer su primera peticion POST/PUT/DELETE.
 */
public class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrfToken != null) {
            csrfToken.getToken();
        }
        filterChain.doFilter(request, response);
    }
}
