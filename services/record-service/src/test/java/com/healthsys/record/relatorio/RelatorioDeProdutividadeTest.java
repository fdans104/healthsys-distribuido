package com.healthsys.record.relatorio;

import com.healthsys.record.relatorio.RelatorioDeProdutividade.Contagem;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RelatorioDeProdutividadeTest {

    @Test
    void juntaAsTresContagensPorProfissionalOrdenandoPeloTotal() {
        Contagem anaConsultas = new Contagem(7, "Dra. Ana", "MEDICO", 2);
        Contagem anaExames = new Contagem(7, "Dra. Ana", "MEDICO", 1);
        Contagem brunoPrescricoes = new Contagem(9, "Dr. Bruno", "MEDICO", 5);

        List<ProdutividadeResponse> r = RelatorioDeProdutividade.juntar(
                List.of(anaConsultas), List.of(anaExames), List.of(brunoPrescricoes));

        assertThat(r).containsExactly(
                new ProdutividadeResponse(9, "Dr. Bruno", "MEDICO", 0, 0, 5),
                new ProdutividadeResponse(7, "Dra. Ana", "MEDICO", 2, 1, 0));
    }
}
