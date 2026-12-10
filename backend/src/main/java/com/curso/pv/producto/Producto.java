package com.curso.pv.producto;

import com.curso.pv.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Entity
@Table(name = "productos")
public class Producto extends BaseEntity {

    @Column(name = "sku", nullable = false, unique = true)
    @NotBlank
    @Size(max = 40)
    @Pattern(regexp = "^[^<>]*$", message = "El SKU no puede contener caracteres HTML")
    private String sku;

    @Column(name = "nombre", nullable = false)
    @NotBlank
    @Size(max = 150)
    @Pattern(regexp = "^[^<>]*$", message = "El nombre no puede contener caracteres HTML")
    private String nombre;

    // DEFENSA (XSS): la descripcion se sanitiza en ProductoServicio antes de
    // guardarse y al devolverse; el frontend solo recibe HTML de la allowlist
    @Lob
    @Column(name = "descripcion")
    private String descripcion;

    @Column(name = "precio", nullable = false)
    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal precio = BigDecimal.ZERO;

    @Column(name = "costo", nullable = false)
    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal costo = BigDecimal.ZERO;

    @Column(name = "stock", nullable = false)
    @NotNull
    @PositiveOrZero
    private Integer stock = 0;

    @Column(name = "stock_minimo", nullable = false)
    @NotNull
    @PositiveOrZero
    private Integer stockMinimo = 5;

    @Column(name = "categoria_id")
    private Long categoriaId;

    // VULNERABILIDAD: la ruta se construye a partir del nombre de archivo
    // enviado por el cliente (path traversal)
    @Column(name = "imagen_path")
    private String imagenPath;

    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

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

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public BigDecimal getCosto() {
        return costo;
    }

    public void setCosto(BigDecimal costo) {
        this.costo = costo;
    }

    public Integer getStock() {
        return stock;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public Integer getStockMinimo() {
        return stockMinimo;
    }

    public void setStockMinimo(Integer stockMinimo) {
        this.stockMinimo = stockMinimo;
    }

    public Long getCategoriaId() {
        return categoriaId;
    }

    public void setCategoriaId(Long categoriaId) {
        this.categoriaId = categoriaId;
    }

    public String getImagenPath() {
        return imagenPath;
    }

    public void setImagenPath(String imagenPath) {
        this.imagenPath = imagenPath;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }
}