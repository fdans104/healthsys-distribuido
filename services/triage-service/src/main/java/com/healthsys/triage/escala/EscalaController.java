package com.healthsys.triage.escala;

import com.healthsys.triage.escala.dto.PlantaoRequest;
import com.healthsys.triage.escala.dto.PlantaoResponse;
import com.healthsys.triage.escala.dto.PresencaEquipeResponse;
import com.healthsys.triage.triagem.Profissional;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Rotas da escala de plantão (quem pode o quê está em SecurityConfig e no EscalaService). */
@RestController
@RequestMapping("/api/v1/agenda")
public class EscalaController {

    private final EscalaService service;

    public EscalaController(EscalaService service) {
        this.service = service;
    }

    /** GET /api/v1/agenda/plantoes?inicio=2026-11-30T00:00:00&fim=2026-12-07T00:00:00&setor=UTI */
    @GetMapping("/plantoes")
    public List<PlantaoResponse> listar(@RequestParam @DateTimeFormat(iso = ISO.DATE_TIME) LocalDateTime inicio,
                                        @RequestParam @DateTimeFormat(iso = ISO.DATE_TIME) LocalDateTime fim,
                                        @RequestParam(required = false) Setor setor,
                                        @RequestParam(required = false) Integer profissionalId,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.listar(inicio, fim, setor, profissionalId, Profissional.doToken(jwt).unidadeId());
    }

    @PostMapping("/plantoes")
    @ResponseStatus(HttpStatus.CREATED)
    public PlantaoResponse escalar(@Valid @RequestBody PlantaoRequest req, @AuthenticationPrincipal Jwt jwt,
                                   @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return service.escalar(req, Profissional.doToken(jwt), authorization);
    }

    @DeleteMapping("/plantoes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        service.remover(id, Profissional.doToken(jwt));
    }

    @PutMapping("/plantoes/{id}/entrada")
    public PlantaoResponse entrada(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.registrarEntrada(id, Profissional.doToken(jwt));
    }

    @PutMapping("/plantoes/{id}/saida")
    public PlantaoResponse saida(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        return service.registrarSaida(id, Profissional.doToken(jwt));
    }

    @GetMapping("/relatorios/plantoes")
    public List<PresencaEquipeResponse> presenca(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate inicio,
                                                 @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate fim,
                                                 @AuthenticationPrincipal Jwt jwt) {
        return service.presencaDaEquipe(inicio, fim, Profissional.doToken(jwt).unidadeId());
    }
}
