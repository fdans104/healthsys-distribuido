package com.healthsys.auth.conta.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Corpo de POST /api/v1/auth/esqueci-senha e /api/v1/auth/reenviar-verificacao. */
public record EmailRequest(
        @NotBlank(message = "email é obrigatório")
        @Email(message = "email inválido")
        String email
) {
}
