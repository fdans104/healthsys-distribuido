package com.healthsys.notification.tempo_real;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthsys.notification.notificacao.Notificacao;
import com.healthsys.notification.notificacao.NotificacaoResponse;
import com.healthsys.notification.notificacao.Profissional;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Entrega em tempo real (RNF06): cada tela logada mantém uma conexão aberta e recebe o aviso no mesmo
 * instante em que o evento chega do Kafka (ou em que uma mensagem é enviada), sem atualizar a página.
 *
 * - Canal principal: WebSocket (/api/v1/notificacoes/ws, ver CanalWebSocket).
 * - Plano B: Server-Sent Events (/api/v1/notificacoes/stream), para redes que bloqueiam WebSocket.
 * Cada aviso só vai para quem deve recebê-lo (perfil e unidade, ou a pessoa destinatária).
 */
@Component
public class CanalTempoReal {

    private static final Logger log = LoggerFactory.getLogger(CanalTempoReal.class);
    private static final long DURACAO_MAXIMA_MS = Duration.ofMinutes(30).toMillis();

    private final Map<String, Assinante> assinantes = new ConcurrentHashMap<>();
    private final Map<String, AssinanteWs> sessoesWs = new ConcurrentHashMap<>();
    private final ObjectMapper mapper;

    public CanalTempoReal(MeterRegistry metricas, ObjectMapper mapper) {
        this.mapper = mapper;
        Gauge.builder("healthsys.notificacoes.conexoes", this, CanalTempoReal::conexoesAbertas)
                .description("Telas conectadas recebendo notificações em tempo real (WebSocket + SSE)")
                .register(metricas);
    }

    // ---------- WebSocket ----------

    /** Chamado pelo CanalWebSocket depois que o token da conexão foi validado. */
    public void registrarWebSocket(WebSocketSession sessao, Profissional quem, Instant tokenExpiraEm) {
        sessoesWs.put(sessao.getId(), new AssinanteWs(quem, sessao, tokenExpiraEm));
    }

    public void removerWebSocket(String sessaoId) {
        sessoesWs.remove(sessaoId);
    }

    // ---------- SSE (plano B) ----------

    public SseEmitter assinar(Integer usuarioId, String perfil, int unidadeId) {
        SseEmitter emissor = new SseEmitter(DURACAO_MAXIMA_MS);
        String chave = UUID.randomUUID().toString();
        assinantes.put(chave, new Assinante(usuarioId, perfil, unidadeId, emissor));
        emissor.onCompletion(() -> assinantes.remove(chave));
        emissor.onTimeout(() -> {
            assinantes.remove(chave);
            emissor.complete();
        });
        emissor.onError(erro -> assinantes.remove(chave));
        enviarSse(chave, emissor, SseEmitter.event().name("conectado").data("ok"));
        return emissor;
    }

    // ---------- Entrega ----------

    /** Entrega a notificação a todas as telas abertas de quem deve recebê-la. */
    public void publicar(Notificacao notificacao) {
        sessoesWs.forEach((id, a) -> {
            if (notificacao.destinadaA(a.quem().id(), a.quem().perfil(), a.quem().unidadeId())) {
                enviarWs(a, "notificacao", NotificacaoResponse.de(notificacao, a.quem().id()));
            }
        });
        assinantes.forEach((chave, a) -> {
            if (notificacao.destinadaA(a.usuarioId(), a.perfil(), a.unidadeId())) {
                enviarSse(chave, a.emissor(), SseEmitter.event()
                        .name("notificacao")
                        .data(NotificacaoResponse.de(notificacao, a.usuarioId()), MediaType.APPLICATION_JSON));
            }
        });
    }

    /** Entrega um evento a todas as telas abertas de uma pessoa (ex.: nova mensagem recebida). */
    public void enviarParaUsuario(Integer usuarioId, String tipo, Object dados) {
        if (usuarioId == null) {
            return;
        }
        sessoesWs.values().stream()
                .filter(a -> usuarioId.equals(a.quem().id()))
                .forEach(a -> enviarWs(a, tipo, dados));
        assinantes.forEach((chave, a) -> {
            if (usuarioId.equals(a.usuarioId())) {
                enviarSse(chave, a.emissor(), SseEmitter.event().name(tipo).data(dados, MediaType.APPLICATION_JSON));
            }
        });
    }

    /**
     * A cada 20 s: manda um "sinal de vida" (proxies não fecham a conexão parada) e encerra as conexões
     * WebSocket cujo token expirou (a tela faz login de novo e reconecta).
     */
    @Scheduled(fixedRate = 20000)
    public void manterConexoesVivas() {
        Instant agora = Instant.now();
        sessoesWs.forEach((id, a) -> {
            if (a.tokenExpiraEm() != null && a.tokenExpiraEm().isBefore(agora)) {
                fechar(a.sessao(), CanalWebSocket.TOKEN_RECUSADO);
                sessoesWs.remove(id);
            } else {
                enviarWs(a, "ping", null);
            }
        });
        assinantes.forEach((chave, a) -> enviarSse(chave, a.emissor(), SseEmitter.event().comment("ping")));
    }

    int conexoesAbertas() {
        return assinantes.size() + sessoesWs.size();
    }

    /** Mensagem no formato { "tipo": "...", "dados": {...} }. */
    String comoJson(String tipo, Object dados) throws JsonProcessingException {
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("tipo", tipo);
        envelope.put("dados", dados);
        return mapper.writeValueAsString(envelope);
    }

    private void enviarWs(AssinanteWs a, String tipo, Object dados) {
        try {
            if (a.sessao().isOpen()) {
                a.sessao().sendMessage(new TextMessage(comoJson(tipo, dados)));
            } else {
                sessoesWs.remove(a.sessao().getId());
            }
        } catch (IOException | RuntimeException e) {
            // Tela fechada, conexão caída ou envio lento demais (limite do buffer): esquece essa conexão.
            log.debug("Conexão WebSocket {} descartada: {}", a.sessao().getId(), e.getMessage());
            sessoesWs.remove(a.sessao().getId());
            fechar(a.sessao(), CloseStatus.SESSION_NOT_RELIABLE);
        }
    }

    private void enviarSse(String chave, SseEmitter emissor, SseEmitter.SseEventBuilder evento) {
        try {
            emissor.send(evento);
        } catch (IOException | IllegalStateException e) {
            // A tela foi fechada ou a conexão caiu: esquece essa conexão.
            assinantes.remove(chave);
        }
    }

    static void fechar(WebSocketSession sessao, CloseStatus motivo) {
        try {
            if (sessao.isOpen()) {
                sessao.close(motivo);
            }
        } catch (IOException e) {
            // já estava fechando
        }
    }

    private record Assinante(Integer usuarioId, String perfil, int unidadeId, SseEmitter emissor) {
    }

    private record AssinanteWs(Profissional quem, WebSocketSession sessao, Instant tokenExpiraEm) {
    }
}
