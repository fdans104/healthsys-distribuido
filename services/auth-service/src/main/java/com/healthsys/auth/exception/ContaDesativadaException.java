package com.healthsys.auth.exception;

public class ContaDesativadaException extends RuntimeException {
    public ContaDesativadaException() {
        super("Esta conta está desativada. Procure o administrador do sistema.");
    }
}
