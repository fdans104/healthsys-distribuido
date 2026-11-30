package com.healthsys.notification.notificacao;

import org.springframework.security.oauth2.jwt.Jwt;

/** Quem está logado, lido do token JWT: define quais notificações a pessoa recebe. */
public record Profissional(Integer id, String nome, String perfil, int unidadeId) {

    /** Unidade de quem não tem a informação no token (emitido antes da multiunidade). */
    public static final int UNIDADE_PADRAO = 1;

    public Profissional(Integer id, String nome, String perfil) {
        this(id, nome, perfil, UNIDADE_PADRAO);
    }

    public static Profissional doToken(Jwt jwt) {
        Integer id = null;
        try {
            id = Integer.valueOf(jwt.getSubject());
        } catch (NumberFormatException | NullPointerException e) {
            // token sem id numérico: recebe só as notificações do perfil
        }
        Object unidade = jwt.getClaim("unidadeId");
        return new Profissional(id, jwt.getClaimAsString("nome"), jwt.getClaimAsString("perfil"),
                unidade instanceof Number numero ? numero.intValue() : UNIDADE_PADRAO);
    }
}
