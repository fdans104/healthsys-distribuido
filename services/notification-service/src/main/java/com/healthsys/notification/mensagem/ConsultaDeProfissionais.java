package com.healthsys.notification.mensagem;

import java.util.Optional;

/**
 * Confere quem vai receber a mensagem. A implementação de produção usa gRPC com o auth-service
 * (ClienteGrpcProfissionais); nos testes, uma versão em memória.
 */
public interface ConsultaDeProfissionais {

    /**
     * O profissional de saúde ativo da unidade de quem pergunta, ou vazio se não existir.
     * Lança ServicoIndisponivelException se o auth-service não responder.
     */
    Optional<Destinatario> buscar(int profissionalId, String tokenDoUsuario);
}
