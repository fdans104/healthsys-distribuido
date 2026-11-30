package com.healthsys.auth.exception;

public class RegistroJaCadastradoException extends RuntimeException {
    public RegistroJaCadastradoException(String conselho, String registro, String uf) {
        super("Já existe um cadastro com o " + conselho + "-" + uf + " " + registro);
    }
}
