package com.ETS.Cotizacion.service;

import com.ETS.Cotizacion.Repository.estandarizacionMargenesRepository;
import com.ETS.Cotizacion.model.formatoEntrada;
import com.ETS.Cotizacion.model.formatoSalida;
import com.ETS.Cotizacion.model.margenEstandarizado;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CotizacionServices {

    private final estandarizacionMargenesRepository margenRepository;
    private static final BigDecimal IGV = BigDecimal.valueOf(1.18);

    // =====================================================
    // MÉTODOS AUXILIARES PARA LEER CELDAS DE EXCEL
    // =====================================================

    private String obtenerStringCelda(Cell cell) {
        if (cell == null) return "";
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue().trim();
            case NUMERIC:
                // Si es numérico, lo convertimos a String (útil para códigos)
                return String.valueOf((long) cell.getNumericCellValue());
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            default:
                return "";
        }
    }

    private Integer obtenerIntegerCelda(Cell cell) {
        if (cell == null) return 0;
        switch (cell.getCellType()) {
            case NUMERIC:
                return (int) cell.getNumericCellValue();
            case STRING:
                try {
                    return Integer.parseInt(cell.getStringCellValue().trim());
                } catch (NumberFormatException e) {
                    return 0;
                }
            default:
                return 0;
        }
    }

    private Double obtenerDoubleCelda(Cell cell) {
        if (cell == null) return 0.0;
        switch (cell.getCellType()) {
            case NUMERIC:
                return cell.getNumericCellValue();
            case STRING:
                try {
                    return Double.parseDouble(cell.getStringCellValue().trim());
                } catch (NumberFormatException e) {
                    return 0.0;
                }
            default:
                return 0.0;
        }
    }

    // =====================================================
    // VALIDACIÓN DEL ARCHIVO DE ENTRADA
    // =====================================================

    private void validarArchivo(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("El archivo está vacío");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.endsWith(".xlsx")) {
            throw new IllegalArgumentException("Formato no válido. Debe ser un archivo .xlsx");
        }
    }

    // =====================================================
    // LECTURA DEL EXCEL DE ENTRADA
    // =====================================================

    private List<formatoEntrada> leerExcel(MultipartFile file) throws IOException {
        List<formatoEntrada> entradas = new ArrayList<>();

        try (InputStream is = file.getInputStream(); Workbook workbook = new XSSFWorkbook(is)) {
            Sheet sheet = workbook.getSheetAt(0); // Primera hoja
            Iterator<Row> rowIterator = sheet.iterator();

            // Saltar la primera fila si es encabezado (opcional, asumimos que sí)
            if (rowIterator.hasNext()) rowIterator.next();

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();
                formatoEntrada entrada = new formatoEntrada();

                // Leer celdas en orden: Nº, Cód. Artíc., Artículo, Cant., Proveedor, Cód. Prod. Prov., Costo proveedor con IGV
                entrada.setNumero(obtenerIntegerCelda(row.getCell(0)));
                entrada.setCodArticulo(obtenerStringCelda(row.getCell(1)));
                entrada.setArticulo(obtenerStringCelda(row.getCell(2)));
                entrada.setCantidad(obtenerIntegerCelda(row.getCell(3)));
                entrada.setProveedor(obtenerStringCelda(row.getCell(4)));
                entrada.setCodProdProv(obtenerStringCelda(row.getCell(5)));
                entrada.setCostoProveedorConIgv(obtenerDoubleCelda(row.getCell(6)));

                entradas.add(entrada);
            }
        }
        return entradas;
    }

    // =====================================================
    // PROCESAMIENTO DE LAS ENTRADAS (CÁLCULOS)
    // =====================================================

    private List<formatoSalida> procesarEntradas(List<formatoEntrada> entradas) {
        List<formatoSalida> salidas = new ArrayList<>();

        for (formatoEntrada entrada : entradas) {
            // Buscar el margen en la base de datos por artículo y cantidad
            Optional<margenEstandarizado> margenOpt = margenRepository.findByArticuloAndCantidad(
                    entrada.getArticulo(), entrada.getCantidad());

            if (margenOpt.isEmpty()) {
                throw new RuntimeException("No se encontró margen para el artículo: "
                        + entrada.getArticulo() + " con cantidad: " + entrada.getCantidad());
            }

            double porcentaje = margenOpt.get().getMargen();

            // Calcular costo sin IGV
            BigDecimal costoConIgv = BigDecimal.valueOf(entrada.getCostoProveedorConIgv());
            BigDecimal costoSinIgv = costoConIgv.divide(IGV, 3, RoundingMode.HALF_UP);

            // Calcular precio de venta sin IGV (Costo Total NO IGV)
            BigDecimal factor = BigDecimal.ONE.add(BigDecimal.valueOf(porcentaje / 100));
            BigDecimal precioVenta = costoSinIgv.multiply(factor).setScale(3, RoundingMode.HALF_UP);

            // Construir objeto de salida
            formatoSalida salida = new formatoSalida();
            salida.setNumero(entrada.getNumero());
            salida.setCodArticulo(entrada.getCodArticulo());
            salida.setArticulo(entrada.getArticulo());
            salida.setCantidad(entrada.getCantidad());
            salida.setCostoTotalNoIgv(precioVenta.doubleValue());
            salida.setProveedor(entrada.getProveedor());
            salida.setCodProdProv(entrada.getCodProdProv());
            salida.setObservaciones("Precio proveedor con IGV: S/ " + entrada.getCostoProveedorConIgv());
            salida.setCostoSinIgv(costoSinIgv.doubleValue());
            salida.setPorcentaje((int) porcentaje); // Si quieres decimales, cambia a double

            salidas.add(salida);
        }
        return salidas;
    }

    // =====================================================
    // GENERACIÓN DEL EXCEL DE SALIDA
    // =====================================================

    private byte[] generarExcelSalida(List<formatoSalida> salidas) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Resultados");

            // Estilo para encabezados (negrita)
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            // Encabezados de columna
            String[] headers = {
                    "Nº", "Cód. Artíc.", "Artículo", "Cant.",
                    "Costo Total (S/.) NO IGV", "Proveedor", "Cód. Prod. Prov.",
                    "Observaciones", "COSTO S/.", "%"
            };

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Llenar filas con datos
            int rowNum = 1;
            for (formatoSalida s : salidas) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(s.getNumero());
                row.createCell(1).setCellValue(s.getCodArticulo());
                row.createCell(2).setCellValue(s.getArticulo());
                row.createCell(3).setCellValue(s.getCantidad());
                row.createCell(4).setCellValue(s.getCostoTotalNoIgv());
                row.createCell(5).setCellValue(s.getProveedor());
                row.createCell(6).setCellValue(s.getCodProdProv());
                row.createCell(7).setCellValue(s.getObservaciones());
                row.createCell(8).setCellValue(s.getCostoSinIgv());
                row.createCell(9).setCellValue(s.getPorcentaje());
            }

            // Ajustar ancho de columnas automáticamente
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    // =====================================================
    // MÉTODO PRINCIPAL: ORQUESTA TODO EL PROCESO
    // =====================================================

    public byte[] procesarExcelYGenerarSalida(MultipartFile file) throws IOException {
        // 1. Validar archivo
        validarArchivo(file);

        // 2. Leer Excel de entrada
        List<formatoEntrada> entradas = leerExcel(file);

        // 3. Procesar entradas (calcular precios)
        List<formatoSalida> salidas = procesarEntradas(entradas);

        // 4. Generar y devolver el Excel de salida como arreglo de bytes
        return generarExcelSalida(salidas);
    }


}
