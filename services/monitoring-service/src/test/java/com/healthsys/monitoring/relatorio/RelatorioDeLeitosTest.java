package com.healthsys.monitoring.relatorio;

import com.healthsys.monitoring.exception.PeriodoInvalidoException;
import com.healthsys.monitoring.leito.Internacao;
import com.healthsys.monitoring.leito.InternacaoRepository;
import com.healthsys.monitoring.leito.Leito;
import com.healthsys.monitoring.leito.LeitoRepository;
import com.healthsys.monitoring.leito.Profissional;
import com.healthsys.monitoring.leito.Setor;
import com.healthsys.monitoring.sinais.AlertaRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RelatorioDeLeitosTest {

    private static final LocalDate DIA_1 = LocalDate.of(2026, 11, 1);
    /** "Agora" é o meio-dia do dia 2. */
    private static final Clock RELOGIO =
            Clock.fixed(LocalDateTime.of(2026, 11, 2, 12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    private final LeitoRepository leitos = mock(LeitoRepository.class);
    private final InternacaoRepository internacoes = mock(InternacaoRepository.class);
    private final AlertaRepository alertas = mock(AlertaRepository.class);
    private final RelatorioDeLeitos relatorio = new RelatorioDeLeitos(leitos, internacoes, alertas, RELOGIO);

    private static Internacao internacao(LocalDateTime inicio, LocalDateTime fim) {
        Leito leito = new Leito("UTI-01", Setor.UTI, new Profissional(1, "Admin", "ADMIN"), inicio);
        Internacao i = new Internacao(leito, 1, inicio);
        if (fim != null) {
            i.encerrar(fim);
        }
        return i;
    }

    @Test
    void ocupacaoContaSoOTempoQueJaPassouEPermanenciaSoDasAltas() {
        when(leitos.countByUnidadeIdAndSetor(1, Setor.UTI)).thenReturn(2L);
        when(internacoes.noPeriodo(eq(1), any(), any())).thenReturn(List.of(
                // 24 h no dia 1, já com alta
                internacao(DIA_1.atStartOfDay(), DIA_1.plusDays(1).atStartOfDay()),
                // ainda internado: do dia 2 à meia-noite até agora (12 h)
                internacao(DIA_1.plusDays(1).atStartOfDay(), null)));

        RelatorioLeitosResponse r = relatorio.gerar(DIA_1, DIA_1.plusDays(6), 1);

        // 36 h ocupadas de 72 h disponíveis (2 leitos x 36 h passadas).
        assertThat(r.ocupacaoMedia()).isEqualTo(50.0);
        assertThat(r.internacoes()).isEqualTo(2);
        assertThat(r.altas()).isEqualTo(1);
        assertThat(r.permanenciaMediaHoras()).isEqualTo(24.0);
        // Só os dias que já começaram.
        assertThat(r.porDia()).containsExactly(
                new RelatorioLeitosResponse.PorDia(DIA_1, 50.0),
                new RelatorioLeitosResponse.PorDia(DIA_1.plusDays(1), 50.0));
    }

    @Test
    void semLeitosOuSemInternacaoNaoHaDivisaoPorZero() {
        RelatorioLeitosResponse r = relatorio.gerar(DIA_1, DIA_1, 1);

        assertThat(r.ocupacaoMedia()).isZero();
        assertThat(r.permanenciaMediaHoras()).isNull();
        assertThatThrownBy(() -> relatorio.gerar(DIA_1, DIA_1.minusDays(1), 1))
                .isInstanceOf(PeriodoInvalidoException.class);
    }
}
