package com.curso.pv.producto;

import com.curso.pv.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "categorias")
public class Categoria extends BaseEntity {

    @Column(name = "nombre", nullable = false, unique = true)
    @NotBlank
    @Size(max = 100)
    @Pattern(regexp = "^[^<>]*$", message = "El nombre no puede contener caracteres HTML")
    private String nombre;

    // DEFENSA (XSS): la descripcion no puede contener caracteres HTML
    @Column(name = "descripcion")
    @Pattern(regexp = "^[^<>]*$", message = "La descripcion no puede contener caracteres HTML")
    private String descripcion;

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }
}