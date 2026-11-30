package com.healthsys.notification.exception;

/** 503: um serviço do qual esta operação depende não respondeu. */
public class ServicoIndisponivelException extends RuntimeException {
    public ServicoIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
