package com.healthsys.monitoring.exception;

/** Datas de um relatório fora de ordem ou longas demais (400). */
public class PeriodoInvalidoException extends RuntimeException {

    public PeriodoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
