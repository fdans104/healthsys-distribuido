package com.healthsys.notification.mensagem.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Corpo do POST /api/v1/mensagens. O paciente é opcional (assunto da conversa). */
public record MensagemRequest(
        @NotNull(message = "destinatarioId é obrigatório")
        @Positive(message = "destinatarioId inválido")
        Integer destinatarioId,

        @NotBlank(message = "texto é obrigatório")
        @Size(max = 2000, message = "texto deve ter no máximo 2000 caracteres")
        String texto,

        @Positive(message = "pacienteId inválido")
        Integer pacienteId,

        @Size(max = 150, message = "pacienteNome deve ter no máximo 150 caracteres")
        String pacienteNome
) {
}
