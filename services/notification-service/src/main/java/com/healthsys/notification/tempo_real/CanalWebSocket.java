package com.healthsys.notification.tempo_real;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthsys.notification.notificacao.Profissional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Canal WebSocket das notificações e mensagens (RNF06), em /api/v1/notificacoes/ws.
 *
 * O navegador não consegue mandar o cabeçalho Authorization ao abrir um WebSocket, e colocar o token na URL
 * faria ele aparecer nos logs. Por isso a autenticação é a PRIMEIRA mensagem da conexão:
 *     { "tipo": "autenticar", "token": "<JWT>" }
 * O token é validado aqui (mesma regra da API REST). Sem token válido em 10 s, a conexão é encerrada
 * com o código 4401; a tela entende que a sessão expirou.
 *
 * Mensagens do servidor: { "tipo": "conectado" | "notificacao" | "mensagem" | "ping", "dados": {...} }.
 */
@Component
public class CanalWebSocket extends TextWebSocketHandler {

    /** Código de encerramento para "token ausente, inválido ou expirado" (faixa 4000-4999 é livre para a aplicação). */
    public static final CloseStatus TOKEN_RECUSADO = new CloseStatus(4401, "Token ausente, inválido ou expirado");

    private static final Duration PRAZO_PARA_AUTENTICAR = Duration.ofSeconds(10);
    private static final int LIMITE_ENVIO_MS = 5000;
    private static final int LIMITE_BUFFER_BYTES = 256 * 1024;

    private final JwtDecoder decoder;
    private final CanalTempoReal canal;
    private final ObjectMapper mapper;
    /** Conexões abertas que ainda não mandaram o token, com o horário em que abriram. */
    private final Map<String, Pendente> aguardandoToken = new ConcurrentHashMap<>();

    public CanalWebSocket(JwtDecoder decoder, CanalTempoReal canal, ObjectMapper mapper) {
        this.decoder = decoder;
        this.canal = canal;
        this.mapper = mapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession sessao) {
        // O decorador deixa várias threads enviarem com segurança (o Kafka e o agendador enviam ao mesmo tempo).
        WebSocketSession segura = new ConcurrentWebSocketSessionDecorator(sessao, LIMITE_ENVIO_MS, LIMITE_BUFFER_BYTES);
        aguardandoToken.put(sessao.getId(), new Pendente(segura, Instant.now()));
    }

    @Override
    protected void handleTextMessage(WebSocketSession sessao, TextMessage mensagem) throws IOException {
        JsonNode corpo;
        try {
            corpo = mapper.readTree(mensagem.getPayload());
        } catch (IOException e) {
            return; // mensagem fora do formato: ignora
        }
        String tipo = corpo == null ? null : corpo.path("tipo").asText(null);
        if ("autenticar".equals(tipo)) {
            autenticar(sessao, corpo.path("token").asText(""));
        }
        // "ping" do navegador e outras mensagens não precisam de resposta: o servidor já manda o próprio ping.
    }

    private void autenticar(WebSocketSession sessao, String token) throws IOException {
        Pendente pendente = aguardandoToken.remove(sessao.getId());
        if (pendente == null) {
            return; // já autenticada (ou fechada)
        }
        Jwt jwt;
        try {
            jwt = decoder.decode(token);
        } catch (JwtException | IllegalArgumentException e) {
            CanalTempoReal.fechar(sessao, TOKEN_RECUSADO);
            return;
        }
        Profissional quem = Profissional.doToken(jwt);
        canal.registrarWebSocket(pendente.sessao(), quem, jwt.getExpiresAt());
        pendente.sessao().sendMessage(new TextMessage(canal.comoJson("conectado", Map.of("canal", "websocket"))));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession sessao, CloseStatus status) {
        aguardandoToken.remove(sessao.getId());
        canal.removerWebSocket(sessao.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession sessao, Throwable erro) {
        aguardandoToken.remove(sessao.getId());
        canal.removerWebSocket(sessao.getId());
        CanalTempoReal.fechar(sessao, CloseStatus.SERVER_ERROR);
    }

    /** Fecha as conexões que abriram e não mandaram o token a tempo. */
    @Scheduled(fixedRate = 5000)
    public void encerrarSemToken() {
        Instant limite = Instant.now().minus(PRAZO_PARA_AUTENTICAR);
        aguardandoToken.forEach((id, p) -> {
            if (p.abertaEm().isBefore(limite)) {
                aguardandoToken.remove(id);
                CanalTempoReal.fechar(p.sessao(), TOKEN_RECUSADO);
            }
        });
    }

    private record Pendente(WebSocketSession sessao, Instant abertaEm) {
    }
}
