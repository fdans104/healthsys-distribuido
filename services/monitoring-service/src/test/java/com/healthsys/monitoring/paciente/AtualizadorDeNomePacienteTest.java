package com.healthsys.monitoring.paciente;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthsys.monitoring.leito.LeitoRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class AtualizadorDeNomePacienteTest {

    private final LeitoRepository leitos = mock(LeitoRepository.class);
    private final AtualizadorDeNomePaciente atualizador = new AtualizadorDeNomePaciente(leitos, new ObjectMapper());

    private static String evento(String tipo) {
        return """
                {"eventoId":"ev-1","tipo":"%s","origem":"patient-service","pacienteId":3,"pacienteNome":"Maria Souza","dados":{}}
                """.formatted(tipo);
    }

    @Test
    void edicaoDoCadastroCorrigeONomeCopiado() {
        atualizador.receber(evento("PACIENTE_ATUALIZADO"));

        verify(leitos).atualizarNomeDoPaciente(3, "Maria Souza");
    }

    @Test
    void eventoRepetidoApenasGravaOMesmoNome() {
        atualizador.receber(evento("PACIENTE_ATUALIZADO"));
        atualizador.receber(evento("PACIENTE_ATUALIZADO"));

        verify(leitos, times(2)).atualizarNomeDoPaciente(3, "Maria Souza");
    }

    @Test
    void cadastroNovoEExclusaoNaoMexemNoBanco() {
        atualizador.receber(evento("PACIENTE_CRIADO"));
        atualizador.receber(evento("PACIENTE_REMOVIDO"));

        verifyNoInteractions(leitos);
    }

    @Test
    void mensagemInvalidaLancaErroParaIrAoDlt() {
        assertThatThrownBy(() -> atualizador.receber("isto não é json"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> atualizador.receber("{\"tipo\":\"PACIENTE_ATUALIZADO\",\"pacienteId\":3}"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(leitos);
    }
}
