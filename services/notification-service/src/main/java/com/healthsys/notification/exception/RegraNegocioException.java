package com.healthsys.notification.exception;

/** 422: o pedido é válido no formato, mas fere uma regra do sistema. */
public class RegraNegocioException extends RuntimeException {
    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
