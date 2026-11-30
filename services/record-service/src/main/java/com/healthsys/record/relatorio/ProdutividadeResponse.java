package com.healthsys.record.relatorio;

/** Registros feitos por um profissional no período. Nenhum paciente (LGPD). */
public record ProdutividadeResponse(Integer profissionalId, String nome, String perfil,
                                    long consultas, long exames, long prescricoes) {
}
