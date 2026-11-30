package com.healthsys.auth.conta.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo de POST /api/v1/auth/redefinir-senha. Mesma regra de tamanho do cadastro de usuários. */
public record RedefinirSenhaRequest(
        @NotBlank(message = "token é obrigatório")
        String token,

        @NotBlank(message = "nova senha é obrigatória")
        @Size(min = 8, max = 72, message = "senha deve ter entre 8 e 72 caracteres")
        String novaSenha
) {
}
