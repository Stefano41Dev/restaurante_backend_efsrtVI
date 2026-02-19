package com.piero.backend.chat.app.reports.service;

import com.piero.backend.chat.app.exception.ErrorResponse;
import com.piero.backend.chat.app.ordenes.dto.detalleorden.DetalleOrdenResponseDTO;
import com.piero.backend.chat.app.ordenes.dto.orden.OrdenResponseDTO;
import com.piero.backend.chat.app.ordenes.model.DetalleOrden;
import com.piero.backend.chat.app.ordenes.model.Orden;
import com.piero.backend.chat.app.ordenes.model.enums.EstadoOrden;
import com.piero.backend.chat.app.ordenes.service.OrdenService;
import com.piero.backend.chat.app.reports.dto.InformacionAdicionalBoletaRequest;
import com.piero.backend.chat.app.reports.data.DetalleInfo;
import lombok.RequiredArgsConstructor;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final OrdenService ordenService;

    public byte[] generarBoleta(String receipName, Long idOrden, InformacionAdicionalBoletaRequest info){

        OrdenResponseDTO orden = ordenService.obtenerOrdenPorId(idOrden);

        if (info.montoPagado() < orden.montoTotal()) {
            throw new ErrorResponse("El monto pagado no puede ser menor al monto total de la orden", HttpStatus.BAD_REQUEST);
        }

        if (!orden.estadoOrden().toUpperCase().equals(EstadoOrden.PAGADA.name())) {
            throw new ErrorResponse("La orden no se encuentra pagada", HttpStatus.BAD_REQUEST);
        }

        try {
            InputStream receipStream = this.getClass().getResourceAsStream("/reports/" + receipName + ".jasper");
            InputStream logoStream = this.getClass().getResourceAsStream("/images/logo.png");

            Map<String, Object> params = new HashMap<>();
            params.put("LOGO", logoStream);
            params.put("NRO_ORDEN", orden.codigoOrden());
            params.put("NRO_MESA", orden.numeroMesa());
            params.put("FECHA", orden.fechaCreacion());
            params.put("HORA", orden.horaCreacion());
            params.put("SUB_TOTAL", orden.montoSubTotal());
            params.put("IGV", orden.detalles().stream().mapToDouble(DetalleOrdenResponseDTO::igv).sum());
            params.put("IMPORTE_TOTAL", orden.montoTotal());
            params.put("PAGO_CLIENTE", info.montoPagado());
            params.put("CAMBIO_CLIENTE", info.montoPagado() - orden.montoTotal());

            List<DetalleInfo> items = new ArrayList<>();
            orden.detalles().forEach(detalle -> items.add(new DetalleInfo(detalle.nombreItemMenu(), detalle.cantidad(), detalle.precioUnitario(), detalle.total())));

            JRBeanCollectionDataSource dataSource = new JRBeanCollectionDataSource(items);

            JasperPrint jasperPrint = JasperFillManager.fillReport(receipStream, params, dataSource);
            return JasperExportManager.exportReportToPdf(jasperPrint);
        } catch (JRException e) {
            throw new ErrorResponse(e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }

    }
    public ByteArrayInputStream generarExcel(List<OrdenResponseDTO> ordenes) throws IOException {

        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Ordenes");

        // ====== ESTILO HEADER ======
        CellStyle headerStyle = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        headerStyle.setFont(font);
        headerStyle.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        Row headerRow = sheet.createRow(0);

        String[] columnas = {
                "Código Orden", "Mesa", "Estado",
                "Fecha", "Hora",
                "Plato", "Cantidad",
                "Precio Unitario", "IGV",
                "Subtotal Detalle", "Total Detalle",
                "Subtotal Orden", "Total Orden"
        };

        for (int i = 0; i < columnas.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(columnas[i]);
            cell.setCellStyle(headerStyle);
        }

        int rowIdx = 1;

        // ====== DATOS ======
        for (OrdenResponseDTO orden : ordenes) {

            if (orden.detalles() == null || orden.detalles().isEmpty()) {
                continue;
            }

            for (DetalleOrdenResponseDTO detalle : orden.detalles()) {

                Row row = sheet.createRow(rowIdx++);

                row.createCell(0).setCellValue(orden.codigoOrden());
                row.createCell(1).setCellValue(orden.numeroMesa());
                row.createCell(2).setCellValue(orden.estadoOrden());
                row.createCell(3).setCellValue(
                        orden.fechaCreacion() != null ? orden.fechaCreacion().toString() : ""
                );
                row.createCell(4).setCellValue(
                        orden.horaCreacion() != null ? orden.horaCreacion().toString() : ""
                );

                row.createCell(5).setCellValue(detalle.nombreItemMenu());
                row.createCell(6).setCellValue(detalle.cantidad() != null ? detalle.cantidad() : 0);
                row.createCell(7).setCellValue(detalle.precioUnitario() != null ? detalle.precioUnitario() : 0);
                row.createCell(8).setCellValue(detalle.igv() != null ? detalle.igv() : 0);
                row.createCell(9).setCellValue(detalle.subtotal() != null ? detalle.subtotal() : 0);
                row.createCell(10).setCellValue(detalle.total() != null ? detalle.total() : 0);

                row.createCell(11).setCellValue(
                        orden.montoSubTotal() != null ? orden.montoSubTotal() : 0
                );
                row.createCell(12).setCellValue(
                        orden.montoTotal() != null ? orden.montoTotal() : 0
                );
            }
        }

        for (int i = 0; i < columnas.length; i++) {
            sheet.autoSizeColumn(i);
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        workbook.close();

        return new ByteArrayInputStream(out.toByteArray());
    }
}
