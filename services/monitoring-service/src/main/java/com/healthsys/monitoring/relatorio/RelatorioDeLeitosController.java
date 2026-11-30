package com.healthsys.monitoring.relatorio;

import com.healthsys.monitoring.leito.Profissional;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** GET /api/v1/leitos/relatorio?inicio=2026-11-01&fim=2026-11-30 (ADMIN e MEDICO). */
@RestController
public class RelatorioDeLeitosController {

    private final RelatorioDeLeitos relatorios;

    public RelatorioDeLeitosController(RelatorioDeLeitos relatorios) {
        this.relatorios = relatorios;
    }

    @GetMapping("/api/v1/leitos/relatorio")
    public RelatorioLeitosResponse relatorio(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate inicio,
                                             @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate fim,
                                             @AuthenticationPrincipal Jwt jwt) {
        return relatorios.gerar(inicio, fim, Profissional.doToken(jwt).unidadeId());
    }
}
