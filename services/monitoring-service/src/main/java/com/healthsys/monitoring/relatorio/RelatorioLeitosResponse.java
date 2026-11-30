package com.healthsys.monitoring.relatorio;

import com.healthsys.monitoring.leito.Setor;

import java.time.LocalDate;
import java.util.List;

/**
 * Relatório dos leitos: ocupação média (tempo ocupado sobre o tempo disponível), tempo médio de internação
 * (das altas do período) e alertas por gravidade. Só números, nenhum paciente (LGPD).
 */
public record RelatorioLeitosResponse(
        double ocupacaoMedia,
        int internacoes,
        int altas,
        Double permanenciaMediaHoras,
        List<PorSetor> porSetor,
        List<PorDia> porDia,
        long alertasCriticos,
        long alertasAtencao
) {
    public record PorSetor(Setor setor, long leitos, double ocupacaoMedia, int internacoes,
                           Double permanenciaMediaHoras) {
    }

    public record PorDia(LocalDate dia, double ocupacao) {
    }
}
