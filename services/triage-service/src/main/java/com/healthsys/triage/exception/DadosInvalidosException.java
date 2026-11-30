package com.healthsys.triage.exception;

/** Valor que passa no formato, mas não faz sentido (ex.: consulta no passado). Vira 400 apontando o campo. */
public class DadosInvalidosException extends RuntimeException {

    private final String campo;

    public DadosInvalidosException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
