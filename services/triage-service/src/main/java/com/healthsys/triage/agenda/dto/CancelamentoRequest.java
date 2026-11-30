package com.healthsys.triage.agenda.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corpo do PUT /api/v1/agenda/consultas/{id}/cancelar. */
public record CancelamentoRequest(
        @NotBlank(message = "informe o motivo do cancelamento")
        @Size(max = 255, message = "motivo deve ter no máximo 255 caracteres")
        String motivo,

        @NotNull(message = "versao é obrigatória")
        Long versao
) {
}
