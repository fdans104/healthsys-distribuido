package com.healthsys.record.exportacao;

import com.healthsys.record.paciente.PacienteClient;
import com.healthsys.record.paciente.PacienteResumo;
import com.healthsys.record.prontuario.Profissional;
import com.healthsys.record.prontuario.ProntuarioService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/** Prontuário em PDF. Só médico e enfermeiro (regra GET /api/v1/prontuarios/** do SecurityConfig). */
@RestController
@RequestMapping("/api/v1/prontuarios/{pacienteId}")
public class ExportacaoController {

    private final ProntuarioService prontuarios;
    private final PacienteClient pacientes;

    public ExportacaoController(ProntuarioService prontuarios, PacienteClient pacientes) {
        this.prontuarios = prontuarios;
        this.pacientes = pacientes;
    }

    @GetMapping("/prontuario.pdf")
    public ResponseEntity<byte[]> prontuario(@PathVariable Integer pacienteId, @AuthenticationPrincipal Jwt jwt,
                                             @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        // Confirma o paciente (404 se não existir, 503 se o patient-service estiver fora) e obtém o nome.
        PacienteResumo paciente = pacientes.buscar(pacienteId, authorization);
        byte[] pdf = ProntuarioPdf.gerar(paciente, prontuarios.prontuario(pacienteId),
                Profissional.doToken(jwt).nome(), LocalDateTime.now());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("prontuario-paciente-" + pacienteId + ".pdf").build().toString())
                .cacheControl(CacheControl.noStore())
                .body(pdf);
    }
}
