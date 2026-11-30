package com.healthsys.patient.paciente;

import com.healthsys.patient.clinico.Profissional;
import com.healthsys.patient.paciente.dto.PacienteRequest;
import com.healthsys.patient.paciente.dto.PacienteResponse;
import com.healthsys.patient.paciente.dto.PaginaResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/** Endpoints REST do cadastro de pacientes (regras de acesso em SecurityConfig). */
@RestController
@RequestMapping("/api/v1/pacientes")
public class PacienteController {

    private final PacienteService service;

    public PacienteController(PacienteService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PacienteResponse> criar(@Valid @RequestBody PacienteRequest req,
                                                  @AuthenticationPrincipal Jwt jwt) {
        PacienteResponse criado = service.criar(req, Profissional.doToken(jwt));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(criado.id()).toUri();
        return ResponseEntity.created(location).body(criado); // 201 + header Location
    }

    /** GET /api/v1/pacientes?busca=maria&page=0&size=20&sort=nome,asc  (busca aceita também o CPF: 529.982) */
    @GetMapping
    public PaginaResponse<PacienteResponse> listar(
            @RequestParam(required = false) String busca,
            @PageableDefault(size = 20, sort = "nome") Pageable pageable) {
        return service.listar(busca, pageable);
    }

    @GetMapping("/{id}")
    public PacienteResponse buscar(@PathVariable Integer id) {
        return service.buscarPorId(id);
    }

    @PutMapping("/{id}")
    public PacienteResponse atualizar(@PathVariable Integer id, @Valid @RequestBody PacienteRequest req,
                                      @AuthenticationPrincipal Jwt jwt) {
        return service.atualizar(id, req, Profissional.doToken(jwt));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable Integer id, @AuthenticationPrincipal Jwt jwt) {
        service.remover(id, Profissional.doToken(jwt));
        return ResponseEntity.noContent().build(); // 204
    }
}
