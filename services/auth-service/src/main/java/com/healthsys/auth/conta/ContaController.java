package com.healthsys.auth.conta;

import com.healthsys.auth.conta.dto.EmailRequest;
import com.healthsys.auth.conta.dto.RedefinirSenhaRequest;
import com.healthsys.auth.conta.dto.TokenRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Rotas públicas (sem token) de confirmação de e-mail e recuperação de senha.
 * As respostas de "esqueci a senha" e "reenviar" são sempre iguais, exista ou não o e-mail,
 * para que ninguém descubra quais e-mails têm conta no sistema.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class ContaController {

    private static final Map<String, String> PEDIDO_RECEBIDO = Map.of("mensagem",
            "Se houver uma conta com esse e-mail, enviamos um link para ele. Confira a sua caixa de entrada.");

    private final ContaService service;

    public ContaController(ContaService service) {
        this.service = service;
    }

    @PostMapping("/esqueci-senha")
    public ResponseEntity<Map<String, String>> esqueciSenha(@Valid @RequestBody EmailRequest req) {
        service.solicitarRecuperacao(req.email());
        return ResponseEntity.accepted().body(PEDIDO_RECEBIDO); // 202
    }

    @PostMapping("/redefinir-senha")
    public ResponseEntity<Void> redefinirSenha(@Valid @RequestBody RedefinirSenhaRequest req) {
        service.redefinirSenha(req.token(), req.novaSenha());
        return ResponseEntity.noContent().build(); // 204
    }

    @PostMapping("/verificar-email")
    public ResponseEntity<Void> verificarEmail(@Valid @RequestBody TokenRequest req) {
        service.confirmarEmail(req.token());
        return ResponseEntity.noContent().build(); // 204
    }

    @PostMapping("/reenviar-verificacao")
    public ResponseEntity<Map<String, String>> reenviarVerificacao(@Valid @RequestBody EmailRequest req) {
        service.reenviarConfirmacao(req.email());
        return ResponseEntity.accepted().body(PEDIDO_RECEBIDO); // 202
    }
}
