package com.curso.pv.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.List;

/** Convierte el rol guardado en la base (ADMIN, VENDEDOR) en la autoridad de Spring (ROL_ADMIN, ROL_VENDEDOR). */
public final class Autoridades {

    public static final String ADMIN = "ROL_ADMIN";
    public static final String VENDEDOR = "ROL_VENDEDOR";

    private Autoridades() {
    }

    public static Collection<GrantedAuthority> de(String rol) {
        return List.of(new SimpleGrantedAuthority("ROL_" + rol));
    }
}
