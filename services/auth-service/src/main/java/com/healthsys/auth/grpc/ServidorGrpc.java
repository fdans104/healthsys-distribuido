package com.healthsys.auth.grpc;

import io.grpc.Server;
import io.grpc.ServerInterceptors;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.TimeUnit;

/**
 * Servidor gRPC do auth-service (porta 9091), ao lado da API REST (porta 8081).
 * REST atende o navegador (via API Gateway); gRPC atende os outros microsserviços (RNF04).
 * Sobe e desce junto com a aplicação Spring.
 */
@Component
public class ServidorGrpc implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(ServidorGrpc.class);

    private final int porta;
    private final ProfissionaisGrpcService profissionais;
    private final AutenticacaoGrpc autenticacao;
    private volatile Server servidor;

    public ServidorGrpc(@Value("${healthsys.grpc.porta:9091}") int porta,
                        ProfissionaisGrpcService profissionais, AutenticacaoGrpc autenticacao) {
        this.porta = porta;
        this.profissionais = profissionais;
        this.autenticacao = autenticacao;
    }

    @Override
    public void start() {
        try {
            servidor = NettyServerBuilder.forPort(porta)
                    .addService(ServerInterceptors.intercept(profissionais, autenticacao))
                    .build()
                    .start();
            log.info("Servidor gRPC no ar na porta {}", porta);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível abrir a porta gRPC " + porta, e);
        }
    }

    @Override
    public void stop() {
        Server atual = servidor;
        if (atual == null) {
            return;
        }
        atual.shutdown();
        try {
            if (!atual.awaitTermination(5, TimeUnit.SECONDS)) {
                atual.shutdownNow();
            }
        } catch (InterruptedException e) {
            atual.shutdownNow();
            Thread.currentThread().interrupt();
        }
        servidor = null;
    }

    @Override
    public boolean isRunning() {
        Server atual = servidor;
        return atual != null && !atual.isShutdown();
    }
}
