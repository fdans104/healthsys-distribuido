package com.healthsys.auth.unidade.dto;

import com.healthsys.auth.unidade.TipoUnidade;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corpo do POST e do PUT /api/v1/unidades. "ativo" ausente significa ativa. */
public record UnidadeRequest(
        @NotBlank(message = "nome é obrigatório")
        @Size(max = 100, message = "nome deve ter no máximo 100 caracteres")
        String nome,

        @NotNull(message = "tipo é obrigatório (HOSPITAL, UPA ou UBS)")
        TipoUnidade tipo,

        @Size(max = 80, message = "cidade deve ter no máximo 80 caracteres")
        String cidade,

        Boolean ativo
) {
}
