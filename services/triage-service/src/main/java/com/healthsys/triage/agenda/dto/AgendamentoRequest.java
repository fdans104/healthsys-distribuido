package com.healthsys.triage.agenda.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** Corpo do POST /api/v1/agenda/consultas. Datas no horário do hospital, ex.: "2026-12-01T14:00". */
public record AgendamentoRequest(
        @NotNull(message = "escolha o paciente")
        Integer pacienteId,

        @NotNull(message = "escolha o médico")
        Integer medicoId,

        @NotBlank(message = "informe a sala")
        @Size(max = 20, message = "sala deve ter no máximo 20 caracteres")
        String sala,

        @NotNull(message = "informe o dia e o horário")
        LocalDateTime inicio,

        /* Opcional: sem valor, a consulta dura 30 minutos. */
        @Min(value = 10, message = "a consulta dura pelo menos 10 minutos")
        @Max(value = 240, message = "a consulta dura no máximo 4 horas")
        Integer duracaoMinutos
) {
}
