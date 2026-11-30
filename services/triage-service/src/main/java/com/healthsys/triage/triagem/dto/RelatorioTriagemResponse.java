package com.healthsys.triage.triagem.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Relatório da triagem: só contagens, tempos e nomes de profissionais, nenhum paciente (LGPD).
 * Espera = da abertura da triagem até o médico chamar o paciente; nula quando ninguém foi chamado.
 */
public record RelatorioTriagemResponse(
        int total,
        Double esperaMediaMinutos,
        List<PorRisco> porRisco,
        List<PorDia> porDia,
        List<PorProfissional> porProfissional
) {
    /** risco: CRITICO, ALTO, MEDIO, BAIXO ou SEM_CLASSIFICACAO. */
    public record PorRisco(String risco, int quantidade, Double esperaMediaMinutos) {
    }

    public record PorDia(LocalDate dia, int quantidade, int critico, int alto, int medio, int baixo,
                         int semClassificacao, Double esperaMediaMinutos) {
    }

    /** Triagens avaliadas por profissional no período. */
    public record PorProfissional(Integer profissionalId, String nome, int avaliadas) {
    }
}
