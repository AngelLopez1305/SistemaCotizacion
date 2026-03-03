package com.ETS.Cotizacion.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class formatoSalida {

    private Integer numero;
    private String codArticulo;
    private String articulo;
    private Integer cantidad;
    private Double costoTotalNoIgv;
    private String proveedor;
    private String codProdProv;
    private String observaciones;
    private Double costoSinIgv;
    private Integer porcentaje;

}
