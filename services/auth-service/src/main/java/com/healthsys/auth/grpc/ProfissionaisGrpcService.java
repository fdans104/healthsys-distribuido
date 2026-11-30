package com.healthsys.auth.grpc;

import com.healthsys.auth.exception.RecursoNaoEncontradoException;
import com.healthsys.auth.profissional.ProfissionalResponse;
import com.healthsys.auth.profissional.ProfissionalService;
import com.healthsys.auth.unidade.Unidade;
import com.healthsys.grpc.profissionais.BuscarProfissionalRequest;
import com.healthsys.grpc.profissionais.ProfissionaisGrpc;
import com.healthsys.grpc.profissionais.ProfissionalReply;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Implementação do contrato gRPC "Profissionais" (src/main/proto/profissionais.proto).
 * Usa a mesma regra da rota REST GET /api/v1/profissionais/{id}: só profissionais de saúde
 * ativos e da unidade de quem pergunta (a unidade vem do token, não do pedido).
 */
@Component
public class ProfissionaisGrpcService extends ProfissionaisGrpc.ProfissionaisImplBase {

    private static final Logger log = LoggerFactory.getLogger(ProfissionaisGrpcService.class);

    private final ProfissionalService service;

    public ProfissionaisGrpcService(ProfissionalService service) {
        this.service = service;
    }

    @Override
    public void buscar(BuscarProfissionalRequest pedido, StreamObserver<ProfissionalReply> resposta) {
        try {
            ProfissionalResponse p = service.buscar(pedido.getId(), Unidade.doToken(AutenticacaoGrpc.TOKEN.get()));
            resposta.onNext(paraResposta(p));
            resposta.onCompleted();
        } catch (RecursoNaoEncontradoException e) {
            resposta.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (RuntimeException e) {
            log.error("Falha na chamada gRPC Profissionais/Buscar (id {})", pedido.getId(), e);
            resposta.onError(Status.INTERNAL.withDescription("Erro ao consultar o profissional").asRuntimeException());
        }
    }

    /** O protobuf não aceita nulo: campo ausente vira texto vazio. */
    static ProfissionalReply paraResposta(ProfissionalResponse p) {
        return ProfissionalReply.newBuilder()
                .setId(p.id())
                .setNome(texto(p.nome()))
                .setPerfil(p.perfil() == null ? "" : p.perfil().name())
                .setRegistro(texto(p.registro()))
                .setEspecialidade(texto(p.especialidade()))
                .build();
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor;
    }
}
