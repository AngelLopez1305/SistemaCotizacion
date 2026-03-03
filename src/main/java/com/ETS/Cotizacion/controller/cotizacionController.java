package com.ETS.Cotizacion.controller;


import com.ETS.Cotizacion.service.CotizacionServices;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/cotizacion")
@RequiredArgsConstructor
public class cotizacionController {

    private final CotizacionServices cotizacionServices;

    @PostMapping(value = "/procesar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> procesarExcel(@RequestParam("file") MultipartFile file) {
        try {
            // Procesar el archivo y obtener el Excel de salida en bytes
            byte[] excelBytes = cotizacionServices.procesarExcelYGenerarSalida(file);

            // Configurar cabeceras para la descarga del archivo
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment", "resultados_cotizacion.xlsx");
            headers.setContentLength(excelBytes.length);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(excelBytes);
        } catch (IllegalArgumentException e) {
            // Error de validación: archivo vacío o formato incorrecto
            return ResponseEntity.badRequest().body(null);
        } catch (IOException e) {
            // Error de entrada/salida al leer el archivo
            return ResponseEntity.internalServerError().build();
        } catch (RuntimeException e) {
            // Error de negocio: margen no encontrado, etc.
            return ResponseEntity.badRequest().body(null);
        }
    }

}
