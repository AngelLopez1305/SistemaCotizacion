package com.ETS.Cotizacion.model;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Data
public class formatoEntrada {

    private Integer numero;
    private String codArticulo;
    private String articulo;
    private Integer cantidad;
    private String proveedor;
    private String codProdProv;
    private Double costoProveedorConIgv;

}
