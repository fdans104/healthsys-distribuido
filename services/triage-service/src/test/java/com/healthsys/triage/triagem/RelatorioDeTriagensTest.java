package com.healthsys.triage.triagem;

import com.healthsys.triage.exception.DadosInvalidosException;
import com.healthsys.triage.triagem.dto.RelatorioTriagemResponse;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RelatorioDeTriagensTest {

    private static final Profissional RECEPCAO = new Profissional(5, "Carla", "RECEPCIONISTA");
    private static final LocalDate DIA_1 = LocalDate.of(2026, 11, 1);

    private final TriagemRepository repository = mock(TriagemRepository.class);
    private final RelatorioDeTriagens relatorio = new RelatorioDeTriagens(repository);

    private static Triagem triagem(LocalDateTime aberta, ClassificacaoRisco risco, Integer esperaMinutos) {
        Triagem t = new Triagem(1, "Maria Silva", "Dor", RECEPCAO, aberta);
        ReflectionTestUtils.setField(t, "classificacaoRisco", risco);
        if (esperaMinutos != null) {
            ReflectionTestUtils.setField(t, "atendimentoIniciadoEm", aberta.plusMinutes(esperaMinutos));
        }
        return t;
    }

    @Test
    void contaPorRiscoEDiaEFazAMediaSoDeQuemFoiChamado() {
        LocalDateTime as8 = DIA_1.atTime(8, 0);
        Triagem avaliada = triagem(as8, ClassificacaoRisco.ALTO, 10);
        ReflectionTestUtils.setField(avaliada, "avaliadaPorNome", "Enf. Bia");
        ReflectionTestUtils.setField(avaliada, "avaliadaPorId", 8);
        when(repository.findByUnidadeIdAndAbertaEmGreaterThanEqualAndAbertaEmLessThan(
                1, DIA_1.atStartOfDay(), DIA_1.plusDays(3).atStartOfDay()))
                .thenReturn(List.of(avaliada, triagem(as8, ClassificacaoRisco.ALTO, 25),
                        triagem(as8.plusDays(2), null, null)));
        when(repository.findByUnidadeIdAndAvaliadaEmGreaterThanEqualAndAvaliadaEmLessThan(
                1, DIA_1.atStartOfDay(), DIA_1.plusDays(3).atStartOfDay())).thenReturn(List.of(avaliada));

        RelatorioTriagemResponse r = relatorio.gerar(DIA_1, DIA_1.plusDays(2), 1);

        assertThat(r.total()).isEqualTo(3);
        assertThat(r.esperaMediaMinutos()).isEqualTo(17.5);
        assertThat(r.porRisco()).contains(new RelatorioTriagemResponse.PorRisco("ALTO", 2, 17.5),
                new RelatorioTriagemResponse.PorRisco("SEM_CLASSIFICACAO", 1, null));
        assertThat(r.porDia()).extracting(RelatorioTriagemResponse.PorDia::quantidade).containsExactly(2, 0, 1);
        assertThat(r.porProfissional()).containsExactly(new RelatorioTriagemResponse.PorProfissional(8, "Enf. Bia", 1));
    }

    @Test
    void periodoInvertidoERecusado() {
        assertThatThrownBy(() -> relatorio.gerar(DIA_1, DIA_1.minusDays(1), 1))
                .isInstanceOf(DadosInvalidosException.class);
    }
}
