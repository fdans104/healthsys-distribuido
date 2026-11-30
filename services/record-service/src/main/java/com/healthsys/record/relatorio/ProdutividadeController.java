package com.healthsys.record.relatorio;

import com.healthsys.record.prontuario.Profissional;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** GET /api/v1/prontuarios/relatorio/produtividade?inicio=&fim= (ADMIN e MEDICO). */
@RestController
public class ProdutividadeController {

    private final RelatorioDeProdutividade relatorios;

    public ProdutividadeController(RelatorioDeProdutividade relatorios) {
        this.relatorios = relatorios;
    }

    @GetMapping("/api/v1/prontuarios/relatorio/produtividade")
    public List<ProdutividadeResponse> produtividade(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate inicio,
                                                     @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate fim,
                                                     @AuthenticationPrincipal Jwt jwt) {
        return relatorios.gerar(inicio, fim, Profissional.doToken(jwt).unidadeId());
    }
}
