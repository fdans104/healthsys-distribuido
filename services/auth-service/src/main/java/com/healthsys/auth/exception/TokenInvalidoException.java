package com.healthsys.auth.exception;

/** Link de e-mail inexistente, já usado, expirado ou de outro tipo. */
public class TokenInvalidoException extends RuntimeException {
    public TokenInvalidoException() {
        super("Este link é inválido, já foi usado ou expirou. Peça um novo.");
    }
}
