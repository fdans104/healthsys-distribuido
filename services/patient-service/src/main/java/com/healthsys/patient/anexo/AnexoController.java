package com.healthsys.patient.anexo;

import com.healthsys.patient.clinico.Profissional;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Foto e anexos do paciente (perfis em SecurityConfig; a regra do laudo está no AnexoService). */
@RestController
@RequestMapping("/api/v1/pacientes/{pacienteId}")
public class AnexoController {

    private final AnexoService service;

    public AnexoController(AnexoService service) {
        this.service = service;
    }

    /** multipart/form-data com os campos "arquivo" e "categoria". */
    @PostMapping(path = "/anexos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AnexoResponse enviar(@PathVariable Integer pacienteId,
                                @RequestParam("arquivo") MultipartFile arquivo,
                                @RequestParam("categoria") CategoriaAnexo categoria,
                                @AuthenticationPrincipal Jwt jwt) {
        return service.enviar(pacienteId, categoria, arquivo, Profissional.doToken(jwt));
    }

    @GetMapping("/anexos")
    public List<AnexoResponse> listar(@PathVariable Integer pacienteId, @AuthenticationPrincipal Jwt jwt) {
        return service.listar(pacienteId, Profissional.doToken(jwt));
    }

    @GetMapping("/anexos/{anexoId}/conteudo")
    public ResponseEntity<Resource> conteudo(@PathVariable Integer pacienteId, @PathVariable Long anexoId,
                                             @AuthenticationPrincipal Jwt jwt) {
        return responder(service.conteudo(pacienteId, anexoId, Profissional.doToken(jwt)),
                ContentDisposition.attachment());
    }

    @GetMapping("/foto")
    public ResponseEntity<Resource> foto(@PathVariable Integer pacienteId, @AuthenticationPrincipal Jwt jwt) {
        return responder(service.foto(pacienteId, Profissional.doToken(jwt)), ContentDisposition.inline());
    }

    private static ResponseEntity<Resource> responder(ArquivoParaDownload arquivo,
                                                      ContentDisposition.Builder disposicao) {
        String cabecalho = disposicao.filename(arquivo.nome(), StandardCharsets.UTF_8).build().toString();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(arquivo.tipoConteudo()))
                .header(HttpHeaders.CONTENT_DISPOSITION, cabecalho)
                .cacheControl(CacheControl.noStore()) // dado pessoal: o navegador não guarda cópia
                .body(arquivo.recurso());
    }
}
