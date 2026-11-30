package com.healthsys.auth.conta.dto;

import jakarta.validation.constraints.NotBlank;

/** Corpo de POST /api/v1/auth/verificar-email: o token que veio no link do e-mail. */
public record TokenRequest(
        @NotBlank(message = "token é obrigatório")
        String token
) {
}
