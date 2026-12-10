package com.curso.pv.usuario;

import com.curso.pv.common.BaseEntity;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "usuarios")
public class Usuario extends BaseEntity {

    // DEFENSA (XSS): el username se renderiza en el header; se restringe a un
    // conjunto seguro de caracteres para impedir la inyeccion de HTML
    @Column(name = "username", nullable = false, unique = true)
    @NotBlank
    @Size(min = 3, max = 50)
    @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "El usuario solo admite letras, numeros, punto, guion y guion bajo")
    private String username;

    // VULNERABILIDAD: contrasena en texto plano, sin hash ni salt (ADR 002)
    // WRITE_ONLY: se acepta en las peticiones pero nunca se devuelve en una respuesta
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(name = "password", nullable = false)
    private String password;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @Column(name = "email")
    private String email;

    @Column(name = "rol", nullable = false)
    private String rol = "VENDEDOR";

    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }
}