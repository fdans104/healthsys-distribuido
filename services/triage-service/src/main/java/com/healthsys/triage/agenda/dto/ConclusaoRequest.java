package com.healthsys.triage.agenda.dto;

import jakarta.validation.constraints.NotNull;

/** Corpo do PUT /api/v1/agenda/consultas/{id}/concluir. */
public record ConclusaoRequest(
        @NotNull(message = "versao é obrigatória")
        Long versao
) {
}
