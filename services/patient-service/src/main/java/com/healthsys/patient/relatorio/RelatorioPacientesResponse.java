package com.healthsys.patient.relatorio;

import java.util.List;

/**
 * Cadastros de pacientes. O paciente é único na rede (como o Cartão SUS), então os números são da rede inteira.
 * Só contagens (LGPD).
 */
public record RelatorioPacientesResponse(
        long total,
        long novosNoPeriodo,
        List<PorMes> porMes,
        List<PorFaixa> porFaixaEtaria
) {
    /** mes no formato "2026-11". */
    public record PorMes(String mes, long quantidade) {
    }

    public record PorFaixa(String faixa, long quantidade) {
    }
}
