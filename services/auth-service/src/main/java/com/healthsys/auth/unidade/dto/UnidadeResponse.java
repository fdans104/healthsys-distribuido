package com.healthsys.auth.unidade.dto;

import com.healthsys.auth.unidade.TipoUnidade;
import com.healthsys.auth.unidade.Unidade;

public record UnidadeResponse(Integer id, String nome, TipoUnidade tipo, String cidade, boolean ativo) {

    public static UnidadeResponse de(Unidade u) {
        return new UnidadeResponse(u.getId(), u.getNome(), u.getTipo(), u.getCidade(), u.isAtivo());
    }
}
