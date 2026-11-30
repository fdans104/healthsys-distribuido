package com.healthsys.auth.exception;

import java.util.Map;

/** Regra de preenchimento que depende de outros campos (ex.: médico sem CRM). Vira 400 com o erro de cada campo. */
public class DadosInvalidosException extends RuntimeException {

    private final transient Map<String, String> erros;

    public DadosInvalidosException(Map<String, String> erros) {
        super("Dados inválidos");
        this.erros = Map.copyOf(erros);
    }

    public Map<String, String> getErros() {
        return erros;
    }
}
