package com.healthsys.auth.conta;

/** Para que serve o link enviado por e-mail. Gravado como texto na coluna tokens_usuario.tipo. */
public enum TipoToken {
    VERIFICACAO_EMAIL,
    RECUPERACAO_SENHA
}
