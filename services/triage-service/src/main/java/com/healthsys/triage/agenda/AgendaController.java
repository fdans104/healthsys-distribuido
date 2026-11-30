package com.healthsys.triage.agenda;

import com.healthsys.triage.agenda.dto.AgendamentoRequest;
import com.healthsys.triage.agenda.dto.AgendamentoResponse;
import com.healthsys.triage.agenda.dto.CancelamentoRequest;
import com.healthsys.triage.agenda.dto.CheckinRequest;
import com.healthsys.triage.agenda.dto.ComparecimentoResponse;
import com.healthsys.triage.agenda.dto.ConclusaoRequest;
import com.healthsys.triage.triagem.Profissional;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Rotas da agenda (quem pode o quê está em SecurityConfig e no AgendaService). */
@RestController
@RequestMapping("/api/v1/agenda")
public class AgendaController {

    private final AgendaService service;

    public AgendaController(AgendaService service) {
        this.service = service;
    }

    @PostMapping("/consultas")
    @ResponseStatus(HttpStatus.CREATED)
    public AgendamentoResponse agendar(@Valid @RequestBody AgendamentoRequest req, @AuthenticationPrincipal Jwt jwt,
                                       @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return service.agendar(req, Profissional.doToken(jwt), authorization);
    }

    /** GET /api/v1/agenda/consultas?inicio=2026-11-30T00:00:00&fim=2026-12-07T00:00:00&medicoId=3 */
    @GetMapping("/consultas")
    public List<AgendamentoResponse> listar(@RequestParam @DateTimeFormat(iso = ISO.DATE_TIME) LocalDateTime inicio,
                                            @RequestParam @DateTimeFormat(iso = ISO.DATE_TIME) LocalDateTime fim,
                                            @RequestParam(required = false) Integer medicoId,
                                            @AuthenticationPrincipal Jwt jwt) {
        return service.listar(inicio, fim, medicoId, Profissional.doToken(jwt));
    }

    @PutMapping("/consultas/checkin")
    public AgendamentoResponse checkin(@Valid @RequestBody CheckinRequest req, @AuthenticationPrincipal Jwt jwt) {
        return service.fazerCheckin(req.codigo(), Profissional.doToken(jwt));
    }

    @PutMapping("/consultas/{id}/cancelar")
    public AgendamentoResponse cancelar(@PathVariable Integer id, @Valid @RequestBody CancelamentoRequest req,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.cancelar(id, req, Profissional.doToken(jwt));
    }

    @PutMapping("/consultas/{id}/concluir")
    public AgendamentoResponse concluir(@PathVariable Integer id, @Valid @RequestBody ConclusaoRequest req,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.concluir(id, req.versao(), Profissional.doToken(jwt));
    }

    @GetMapping("/relatorios/comparecimento")
    public List<ComparecimentoResponse> comparecimento(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate inicio,
                                                       @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate fim,
                                                       @AuthenticationPrincipal Jwt jwt) {
        return service.comparecimento(inicio, fim, Profissional.doToken(jwt).unidadeId());
    }

    @GetMapping("/relatorios/comparecimento.csv")
    public ResponseEntity<byte[]> comparecimentoCsv(@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate inicio,
                                                    @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate fim,
                                                    @AuthenticationPrincipal Jwt jwt) {
        String csv = ComparecimentoCsv.gerar(
                service.comparecimento(inicio, fim, Profissional.doToken(jwt).unidadeId()));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("comparecimento.csv").build().toString())
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
