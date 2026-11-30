package com.healthsys.notification.mensagem;

import com.healthsys.notification.mensagem.dto.ConversaResponse;
import com.healthsys.notification.mensagem.dto.MensagemRequest;
import com.healthsys.notification.mensagem.dto.MensagemResponse;
import com.healthsys.notification.notificacao.Profissional;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** RF17: mensagens entre médicos e enfermeiros (só esses perfis: ver SecurityConfig). */
@RestController
@RequestMapping("/api/v1/mensagens")
public class MensagemController {

    private final MensagemService service;

    public MensagemController(MensagemService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MensagemResponse enviar(@Valid @RequestBody MensagemRequest req, @AuthenticationPrincipal Jwt jwt) {
        return service.enviar(req, Profissional.doToken(jwt), jwt.getTokenValue());
    }

    @GetMapping("/conversas")
    public List<ConversaResponse> conversas(@AuthenticationPrincipal Jwt jwt) {
        return service.conversas(Profissional.doToken(jwt));
    }

    @GetMapping("/com/{usuarioId}")
    public List<MensagemResponse> conversaCom(@PathVariable Integer usuarioId, @AuthenticationPrincipal Jwt jwt) {
        return service.conversaCom(usuarioId, Profissional.doToken(jwt));
    }

    @PutMapping("/com/{usuarioId}/lidas")
    public Map<String, Long> marcarLidas(@PathVariable Integer usuarioId, @AuthenticationPrincipal Jwt jwt) {
        return Map.of("marcadas", service.marcarLidas(usuarioId, Profissional.doToken(jwt)));
    }

    @GetMapping("/nao-lidas")
    public Map<String, Long> naoLidas(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("total", service.naoLidas(Profissional.doToken(jwt)));
    }
}
