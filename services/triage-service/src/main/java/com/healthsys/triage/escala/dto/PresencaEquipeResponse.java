package com.healthsys.triage.escala.dto;

/**
 * Plantões e presença de um profissional no período.
 * - horasEscaladas: soma dos plantões marcados;
 * - horasCumpridas: tempo entre entrada e saída, dentro do horário escalado;
 * - atrasos: entradas mais de 15 minutos depois do início;
 * - ausencias: plantões em que a entrada não foi registrada no prazo.
 */
public record PresencaEquipeResponse(
        Integer profissionalId,
        String profissionalNome,
        String perfil,
        int plantoes,
        double horasEscaladas,
        double horasCumpridas,
        int atrasos,
        int ausencias
) {
}
