package com.healthsys.auth.exception;

/** Senha certa, mas a conta ainda não confirmou o e-mail. */
public class EmailNaoVerificadoException extends RuntimeException {
    public EmailNaoVerificadoException() {
        super("Confirme o seu e-mail antes de entrar. Enviamos um link para a sua caixa de entrada.");
    }
}
