package com.ETS.Cotizacion.model;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;

@Data
@Entity
@Table (name = "margen_estandarizacion")
public class margenEstandarizado implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "articulo", nullable = false, length = 100)
    private String articulo;

    @Column(name = "cantidad")
    private int cantidad;

    @Column(name = "margen")
    private double margen;

}
