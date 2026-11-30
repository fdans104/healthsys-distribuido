package com.healthsys.auth.grpc;

import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

/**
 * Segurança das chamadas gRPC (RNF04: "os mecanismos de comunicação devem respeitar as regras de
 * autenticação e autorização"). O serviço que chama repassa o token JWT do usuário no metadado
 * "authorization"; aqui ele é validado como na API REST. Sem token válido: UNAUTHENTICATED.
 */
@Component
public class AutenticacaoGrpc implements ServerInterceptor {

    static final Metadata.Key<String> AUTORIZACAO =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    /** O token já validado, disponível para o serviço gRPC durante a chamada. */
    static final Context.Key<Jwt> TOKEN = Context.key("healthsys-jwt");

    private static final String PREFIXO = "Bearer ";

    private final JwtDecoder decoder;

    public AutenticacaoGrpc(JwtDecoder decoder) {
        this.decoder = decoder;
    }

    @Override
    public <Q, R> ServerCall.Listener<Q> interceptCall(ServerCall<Q, R> chamada, Metadata cabecalhos,
                                                       ServerCallHandler<Q, R> proximo) {
        String valor = cabecalhos.get(AUTORIZACAO);
        if (valor == null || !valor.startsWith(PREFIXO)) {
            return recusar(chamada, "Token ausente");
        }
        Jwt jwt;
        try {
            jwt = decoder.decode(valor.substring(PREFIXO.length()));
        } catch (JwtException e) {
            return recusar(chamada, "Token inválido ou expirado");
        }
        Context contexto = Context.current().withValue(TOKEN, jwt);
        return Contexts.interceptCall(contexto, chamada, cabecalhos, proximo);
    }

    private static <Q, R> ServerCall.Listener<Q> recusar(ServerCall<Q, R> chamada, String motivo) {
        chamada.close(Status.UNAUTHENTICATED.withDescription(motivo), new Metadata());
        return new ServerCall.Listener<Q>() {
        };
    }
}
