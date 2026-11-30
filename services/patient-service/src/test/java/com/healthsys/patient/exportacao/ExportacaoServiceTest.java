package com.healthsys.patient.exportacao;

import com.healthsys.patient.clinico.ClinicoService;
import com.healthsys.patient.clinico.Profissional;
import com.healthsys.patient.paciente.PacienteService;
import com.healthsys.patient.paciente.Sexo;
import com.healthsys.patient.paciente.dto.PacienteResponse;
import com.healthsys.patient.paciente.dto.PaginaResponse;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ExportacaoServiceTest {

    private final PacienteService pacientes = mock(PacienteService.class);
    private final ClinicoService clinico = mock(ClinicoService.class);
    private final ExportacaoService service = new ExportacaoService(pacientes, clinico);

    private static PacienteResponse paciente(int id, String nome) {
        return new PacienteResponse(id, nome, "52998224725", LocalDate.of(1990, 5, 15), 36, Sexo.F,
                null, null, null, null, null, 0L);
    }

    @Test
    void csvPercorreTodosOsLotes() throws IOException {
        when(pacientes.loteParaExportacao(null, 0))
                .thenReturn(new PaginaResponse<>(List.of(paciente(1, "Ana")), 0, 500, 501, 2));
        when(pacientes.loteParaExportacao(null, 1))
                .thenReturn(new PaginaResponse<>(List.of(paciente(2, "Bia")), 1, 500, 501, 2));
        ByteArrayOutputStream saida = new ByteArrayOutputStream();

        service.escreverCsv(null, saida);

        String csv = saida.toString(StandardCharsets.UTF_8);
        assertThat(csv).contains("1;Ana;").contains("2;Bia;").doesNotContain("52998224725");
        assertThat(csv.split("\r\n")).hasSize(3);
    }

    @Test
    void fichaDaRecepcaoNaoConsultaDadoClinico() {
        when(pacientes.buscarPorId(1)).thenReturn(paciente(1, "Ana"));

        byte[] pdf = service.fichaPdf(1, new Profissional(5, "Carla", "RECEPCIONISTA"));

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        verifyNoInteractions(clinico);
    }

    @Test
    void fichaDoMedicoIncluiAlergiasVacinasEAtendimentos() {
        when(pacientes.buscarPorId(1)).thenReturn(paciente(1, "Ana"));

        byte[] pdf = service.fichaPdf(1, new Profissional(8, "Dra. Ana", "MEDICO"));

        assertThat(pdf).isNotEmpty();
        verify(clinico).listarAlergias(1);
        verify(clinico).listarVacinas(1);
        verify(clinico).listarAtendimentos(1);
    }
}
