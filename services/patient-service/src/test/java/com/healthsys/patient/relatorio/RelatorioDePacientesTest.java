package com.healthsys.patient.relatorio;

import com.healthsys.patient.paciente.PacienteRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RelatorioDePacientesTest {

    private final PacienteRepository repository = mock(PacienteRepository.class);
    private final RelatorioDePacientes relatorio = new RelatorioDePacientes(repository,
            Clock.fixed(LocalDate.of(2026, 11, 30).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

    @Test
    void mostraDozeMesesETodasAsFaixasMesmoSemCadastro() {
        when(repository.count()).thenReturn(5L);
        when(repository.countByCriadoEmGreaterThanEqualAndCriadoEmLessThan(any(), any())).thenReturn(2L);
        when(repository.contarCadastrosPorMes(any(), any())).thenReturn(List.<Object[]>of(new Object[]{"2026-11", 2L}));
        when(repository.contarPorFaixaEtaria(any())).thenReturn(List.<Object[]>of(new Object[]{4, 3L}));

        RelatorioPacientesResponse r = relatorio.gerar(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        assertThat(r.total()).isEqualTo(5);
        assertThat(r.novosNoPeriodo()).isEqualTo(2);
        assertThat(r.porMes()).hasSize(12);
        assertThat(r.porMes().get(0).mes()).isEqualTo("2025-12");
        assertThat(r.porMes().get(11)).isEqualTo(new RelatorioPacientesResponse.PorMes("2026-11", 2));
        assertThat(r.porFaixaEtaria()).hasSize(5)
                .contains(new RelatorioPacientesResponse.PorFaixa("60 ou mais", 3));
    }
}
