package com.healthsys.notification.mensagem;

/** Profissional de saúde que vai receber a mensagem, como o auth-service o conhece. */
public record Destinatario(Integer id, String nome, String perfil) {
}
