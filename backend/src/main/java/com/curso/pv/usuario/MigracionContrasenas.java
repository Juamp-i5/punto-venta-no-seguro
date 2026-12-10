package com.curso.pv.usuario;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

/**
 * Al arrancar, convierte a BCrypt las contrasenas que sigan en claro en una base
 * creada antes de este cambio. Asi no hace falta borrar el volumen de MySQL y
 * los usuarios siguen entrando con la misma contrasena. Si ya es un hash, no se toca.
 */
@Component
public class MigracionContrasenas implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MigracionContrasenas.class);
    private static final Pattern HASH_BCRYPT = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$.{53}$");

    private final UsuarioRepositorio usuarios;
    private final PasswordEncoder codificador;

    public MigracionContrasenas(UsuarioRepositorio usuarios, PasswordEncoder codificador) {
        this.usuarios = usuarios;
        this.codificador = codificador;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        int migradas = 0;
        for (Usuario usuario : usuarios.findAll()) {
            String actual = usuario.getPassword();
            if (actual != null && !HASH_BCRYPT.matcher(actual).matches()) {
                usuario.setPassword(codificador.encode(actual));
                usuarios.save(usuario);
                migradas++;
            }
        }
        if (migradas > 0) {
            log.info("Se convirtieron {} contrasenas en claro a BCrypt", migradas);
        }
    }
}
