package com.healthsys.patient.exportacao;

import com.healthsys.patient.clinico.Profissional;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;

/** Downloads de pacientes (perfis em SecurityConfig). */
@RestController
@RequestMapping("/api/v1/pacientes")
public class ExportacaoController {

    private final ExportacaoService service;

    public ExportacaoController(ExportacaoService service) {
        this.service = service;
    }

    /** GET /api/v1/pacientes/exportar.csv?busca= : todos os pacientes da busca, não só a página da tela. */
    @GetMapping("/exportar.csv")
    public ResponseEntity<StreamingResponseBody> csv(@RequestParam(required = false) String busca) {
        StreamingResponseBody corpo = saida -> service.escreverCsv(busca, saida);
        return anexo(new MediaType("text", "csv", StandardCharsets.UTF_8), "pacientes.csv").body(corpo);
    }

    @GetMapping("/{pacienteId}/ficha.pdf")
    public ResponseEntity<byte[]> ficha(@PathVariable Integer pacienteId, @AuthenticationPrincipal Jwt jwt) {
        byte[] pdf = service.fichaPdf(pacienteId, Profissional.doToken(jwt));
        return anexo(MediaType.APPLICATION_PDF, "ficha-paciente-" + pacienteId + ".pdf").body(pdf);
    }

    private static ResponseEntity.BodyBuilder anexo(MediaType tipo, String nomeDoArquivo) {
        return ResponseEntity.ok()
                .contentType(tipo)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nomeDoArquivo).build().toString())
                .cacheControl(CacheControl.noStore());
    }
}
