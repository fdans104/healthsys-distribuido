package com.healthsys.triage.agenda.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corpo do PUT /api/v1/agenda/consultas/checkin: o código do comprovante, digitado ou lido do QR. */
public record CheckinRequest(
        @NotBlank(message = "informe o código do comprovante")
        @Size(max = 20, message = "código inválido")
        String codigo
) {
}
