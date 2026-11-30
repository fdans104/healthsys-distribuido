package com.healthsys.patient.exception;

/** O perfil chega à rota, mas não pode fazer isso com este registro (ex.: recepção abrindo um laudo). */
public class AcaoNaoPermitidaException extends RuntimeException {
    public AcaoNaoPermitidaException(String mensagem) {
        super(mensagem);
    }
}
