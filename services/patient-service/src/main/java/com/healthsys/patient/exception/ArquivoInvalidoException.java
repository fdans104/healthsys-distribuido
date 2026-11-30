package com.healthsys.patient.exception;

/** Arquivo vazio, grande demais ou de um formato não aceito. */
public class ArquivoInvalidoException extends RuntimeException {
    public ArquivoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
