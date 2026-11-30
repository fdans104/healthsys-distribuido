package com.healthsys.notification.exception;

/** 404: o recurso pedido não existe (ou não é visível para quem pediu). */
public class RecursoNaoEncontradoException extends RuntimeException {
    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
