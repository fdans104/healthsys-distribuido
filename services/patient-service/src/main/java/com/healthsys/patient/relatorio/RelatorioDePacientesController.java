package com.healthsys.patient.relatorio;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** GET /api/v1/pacientes/relatorio?inicio=&fim= (ADMIN e MEDICO). Sem datas: os últimos 30 dias. */
@RestController
public class RelatorioDePacientesController {

    private final RelatorioDePacientes relatorios;

    public RelatorioDePacientesController(RelatorioDePacientes relatorios) {
        this.relatorios = relatorios;
    }

    @GetMapping("/api/v1/pacientes/relatorio")
    public RelatorioPacientesResponse relatorio(
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fim) {
        LocalDate ate = fim == null ? LocalDate.now() : fim;
        return relatorios.gerar(inicio == null ? ate.minusDays(29) : inicio, ate);
    }
}
