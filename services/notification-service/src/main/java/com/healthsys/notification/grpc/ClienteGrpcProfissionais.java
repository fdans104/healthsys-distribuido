package com.healthsys.notification.grpc;

import com.healthsys.grpc.profissionais.BuscarProfissionalRequest;
import com.healthsys.grpc.profissionais.ProfissionaisGrpc;
import com.healthsys.grpc.profissionais.ProfissionalReply;
import com.healthsys.notification.exception.ServicoIndisponivelException;
import com.healthsys.notification.mensagem.ConsultaDeProfissionais;
import com.healthsys.notification.mensagem.Destinatario;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.micrometer.tagged.TaggedCircuitBreakerMetrics;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder;
import io.grpc.stub.MetadataUtils;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Cliente gRPC do auth-service (RNF04: comunicação interna síncrona entre serviços).
 * O contrato está em src/main/proto/profissionais.proto.
 *
 * Tolerância a falhas (RNF16):
 * - Prazo de 5 s por chamada (deadline): o usuário não fica esperando um serviço travado.
 * - Circuit breaker: com 50% de falhas nas últimas 10 chamadas (mínimo de 10), para de chamar por 10 s e
 *   responde 503 na hora.
 * - A conexão é aberta já na inicialização: a primeira mensagem não paga o custo de conectar.
 * - "Profissional não encontrado" (NOT_FOUND) não é falha do serviço: não abre o circuito.
 * O endereço é o nome do serviço ("auth-service:9091"), resolvido pelo DNS do Docker ou do Kubernetes.
 */
@Component
public class ClienteGrpcProfissionais implements ConsultaDeProfissionais, DisposableBean {

    private static final Metadata.Key<String> AUTORIZACAO =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final long PRAZO_MS = 5000;
    private static final Logger log = LoggerFactory.getLogger(ClienteGrpcProfissionais.class);

    private final ManagedChannel canal;
    private final ProfissionaisGrpc.ProfissionaisBlockingStub stub;
    private final CircuitBreaker circuito;

    public ClienteGrpcProfissionais(@Value("${healthsys.grpc.auth-endereco:localhost:9091}") String endereco,
                                    MeterRegistry metricas) {
        this.canal = NettyChannelBuilder.forTarget(endereco)
                .usePlaintext() // rede interna do cluster; em produção, TLS/mTLS (ex.: service mesh)
                .build();
        this.stub = ProfissionaisGrpc.newBlockingStub(canal);
        // Já começa a conectar agora (sem esperar a primeira mensagem); se o auth-service ainda não subiu,
        // o gRPC tenta de novo sozinho.
        canal.getState(true);

        CircuitBreakerRegistry registro = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(10)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(2)
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .recordException(ClienteGrpcProfissionais::falhaDeComunicacao)
                .build());
        this.circuito = registro.circuitBreaker("authGrpc");
        // Estado do circuito no Prometheus/Grafana (resilience4j_circuitbreaker_state{name="authGrpc"}).
        TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(registro).bindTo(metricas);
    }

    @Override
    public Optional<Destinatario> buscar(int profissionalId, String tokenDoUsuario) {
        Metadata cabecalhos = new Metadata();
        cabecalhos.put(AUTORIZACAO, "Bearer " + tokenDoUsuario);
        BuscarProfissionalRequest pedido = BuscarProfissionalRequest.newBuilder().setId(profissionalId).build();
        try {
            ProfissionalReply r = circuito.executeSupplier(() -> stub
                    .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(cabecalhos))
                    .withDeadlineAfter(PRAZO_MS, TimeUnit.MILLISECONDS)
                    .buscar(pedido));
            return Optional.of(new Destinatario(r.getId(), r.getNome(), r.getPerfil()));
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) {
                return Optional.empty();
            }
            log.warn("Chamada gRPC Profissionais/Buscar falhou: {} - {}", e.getStatus().getCode(),
                    e.getStatus().getDescription(), e);
            throw new ServicoIndisponivelException(
                    "Não foi possível conferir o destinatário: o serviço de usuários não respondeu. Tente novamente.");
        } catch (CallNotPermittedException e) {
            throw new ServicoIndisponivelException(
                    "O serviço de usuários está fora do ar e a proteção (circuit breaker) foi ativada. "
                            + "Tente novamente em alguns segundos.");
        }
    }

    /** Só falha de comunicação conta para abrir o circuito (não "não encontrado" nem token recusado). */
    static boolean falhaDeComunicacao(Throwable erro) {
        if (erro instanceof StatusRuntimeException e) {
            Status.Code codigo = e.getStatus().getCode();
            return codigo == Status.Code.UNAVAILABLE
                    || codigo == Status.Code.DEADLINE_EXCEEDED
                    || codigo == Status.Code.INTERNAL
                    || codigo == Status.Code.UNKNOWN;
        }
        return true;
    }

    @Override
    public void destroy() throws InterruptedException {
        canal.shutdown();
        if (!canal.awaitTermination(3, TimeUnit.SECONDS)) {
            canal.shutdownNow();
        }
    }
}
