package com.healthsys.auth.usuario.dto;

import jakarta.validation.constraints.NotNull;

/** Corpo do PUT /api/v1/usuarios/{id}/ativo. */
public record AtivoRequest(
        @NotNull(message = "informe ativo: true ou false")
        Boolean ativo
) {
}
