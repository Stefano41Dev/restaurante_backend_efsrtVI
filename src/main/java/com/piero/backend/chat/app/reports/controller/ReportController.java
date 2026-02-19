package com.piero.backend.chat.app.reports.controller;

import com.piero.backend.chat.app.ordenes.dto.orden.OrdenResponseDTO;
import com.piero.backend.chat.app.ordenes.model.Orden;
import com.piero.backend.chat.app.ordenes.service.OrdenService;
import com.piero.backend.chat.app.reports.dto.InformacionAdicionalBoletaRequest;
import com.piero.backend.chat.app.reports.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final OrdenService ordenService;
    @PostMapping("/boleta/{id}")
    public ResponseEntity<byte[]> generarBoleta(
            @PathVariable Long id,
            @RequestBody InformacionAdicionalBoletaRequest info
    ) {
        byte[] report = reportService.generarBoleta("boleta_venta", id, info);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.add("Content-Disposition", "inline; filename=boleta.pdf");
        return new ResponseEntity<>(report, headers, HttpStatus.OK);
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportar(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) throws IOException {

        List<OrdenResponseDTO> ordenes;

        if (page != null && size != null) {
            ordenes = ordenService
                    .obtenerOrdenesPorEstado(PageRequest.of(page, size), "PAGADA")
                    .getContent();
            System.out.println(ordenes.size());
        } else {
            ordenes = ordenService.listarTodasConDetalles();
            System.out.println(ordenes.size());
        }

        ByteArrayInputStream excel =
                reportService.generarExcel(ordenes);

        byte[] bytes = excel.readAllBytes();

        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=ordenes.xlsx")
                .contentType(
                        MediaType.parseMediaType(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        )
                )
                .contentLength(bytes.length)
                .body(bytes);
    }
}
