package com.healthsys.triage.escala.dto;

import com.healthsys.triage.escala.Setor;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** Corpo do POST /api/v1/agenda/plantoes. Datas no horário do hospital, ex.: "2026-12-01T07:00". */
public record PlantaoRequest(
        @NotNull(message = "escolha o profissional")
        Integer profissionalId,

        @NotNull(message = "escolha o setor (UTI, ENFERMARIA, EMERGENCIA ou AMBULATORIO)")
        Setor setor,

        @NotNull(message = "informe o início do plantão")
        LocalDateTime inicio,

        @NotNull(message = "informe o fim do plantão")
        LocalDateTime fim
) {
}
