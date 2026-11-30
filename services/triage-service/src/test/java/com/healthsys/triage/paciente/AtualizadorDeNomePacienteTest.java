package com.healthsys.triage.paciente;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthsys.triage.agenda.AgendamentoRepository;
import com.healthsys.triage.triagem.TriagemRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class AtualizadorDeNomePacienteTest {

    private final TriagemRepository triagens = mock(TriagemRepository.class);
    private final AgendamentoRepository agendamentos = mock(AgendamentoRepository.class);
    private final AtualizadorDeNomePaciente atualizador =
            new AtualizadorDeNomePaciente(triagens, agendamentos, new ObjectMapper());

    private static String evento(String tipo) {
        return """
                {"eventoId":"ev-1","tipo":"%s","origem":"patient-service","pacienteId":3,"pacienteNome":"Maria Souza","dados":{}}
                """.formatted(tipo);
    }

    @Test
    void edicaoDoCadastroCorrigeONomeCopiado() {
        atualizador.receber(evento("PACIENTE_ATUALIZADO"));

        verify(triagens).atualizarNomeDoPaciente(3, "Maria Souza");
        verify(agendamentos).atualizarNomeDoPaciente(3, "Maria Souza");
    }

    @Test
    void eventoRepetidoApenasGravaOMesmoNome() {
        atualizador.receber(evento("PACIENTE_ATUALIZADO"));
        atualizador.receber(evento("PACIENTE_ATUALIZADO"));

        verify(triagens, times(2)).atualizarNomeDoPaciente(3, "Maria Souza");
    }

    @Test
    void cadastroNovoEExclusaoNaoMexemNoBanco() {
        atualizador.receber(evento("PACIENTE_CRIADO"));
        atualizador.receber(evento("PACIENTE_REMOVIDO"));

        verifyNoInteractions(triagens, agendamentos);
    }

    @Test
    void mensagemInvalidaLancaErroParaIrAoDlt() {
        assertThatThrownBy(() -> atualizador.receber("isto não é json"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> atualizador.receber("{\"tipo\":\"PACIENTE_ATUALIZADO\",\"pacienteId\":3}"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(triagens, agendamentos);
    }
}
