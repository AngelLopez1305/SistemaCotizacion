package com.ETS.Cotizacion.Repository;


import com.ETS.Cotizacion.model.margenEstandarizado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface estandarizacionMargenesRepository extends JpaRepository<margenEstandarizado, Long>{

    Optional<margenEstandarizado> findByArticuloAndCantidad(String articulo, int cantidad);

}
