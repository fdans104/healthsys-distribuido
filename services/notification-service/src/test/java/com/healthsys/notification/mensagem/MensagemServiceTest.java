package com.healthsys.notification.mensagem;

import com.healthsys.notification.exception.RecursoNaoEncontradoException;
import com.healthsys.notification.exception.RegraNegocioException;
import com.healthsys.notification.mensagem.dto.ConversaResponse;
import com.healthsys.notification.mensagem.dto.MensagemRequest;
import com.healthsys.notification.mensagem.dto.MensagemResponse;
import com.healthsys.notification.notificacao.Profissional;
import com.healthsys.notification.tempo_real.CanalTempoReal;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MensagemServiceTest {

    private static final Instant AGORA = Instant.parse("2026-11-30T12:00:00Z");
    private static final Profissional DRA_ANA = new Profissional(7, "Dra. Ana", "MEDICO");
    private static final Destinatario ENF_BRUNO = new Destinatario(8, "Enf. Bruno", "ENFERMEIRO");

    private final MensagemRepository repository = mock(MensagemRepository.class);
    private final CanalTempoReal tempoReal = mock(CanalTempoReal.class);
    /** Só o enfermeiro 8 existe na unidade (o que o auth-service responderia via gRPC). */
    private final ConsultaDeProfissionais profissionais =
            (id, token) -> id == 8 ? Optional.of(ENF_BRUNO) : Optional.empty();
    private final MensagemService service = new MensagemService(repository, mock(MongoTemplate.class), profissionais,
            tempoReal, new SimpleMeterRegistry(), Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void enviaComOsNomesConferidosEEntregaEmTempoReal() {
        when(repository.save(any(Mensagem.class))).thenAnswer(inv -> inv.getArgument(0));

        MensagemResponse r = service.enviar(
                new MensagemRequest(8, "  Paciente do leito UTI-02 com febre, pode avaliar?  ", 15, "Maria Silva"),
                DRA_ANA, "token");

        assertThat(r.remetenteNome()).isEqualTo("Dra. Ana");
        assertThat(r.destinatarioNome()).isEqualTo("Enf. Bruno");
        assertThat(r.destinatarioPerfil()).isEqualTo("ENFERMEIRO");
        assertThat(r.texto()).isEqualTo("Paciente do leito UTI-02 com febre, pode avaliar?");
        assertThat(r.pacienteNome()).isEqualTo("Maria Silva");
        assertThat(r.enviadaEm()).isEqualTo(AGORA);
        verify(tempoReal).enviarParaUsuario(eq(8), eq("mensagem"), any());
        verify(tempoReal).enviarParaUsuario(eq(7), eq("mensagem"), any());
    }

    @Test
    void naoEnviaParaQuemNaoEProfissionalDaUnidade() {
        assertThatThrownBy(() -> service.enviar(new MensagemRequest(99, "Oi", null, null), DRA_ANA, "token"))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void naoEnviaParaSiMesmo() {
        assertThatThrownBy(() -> service.enviar(new MensagemRequest(7, "Oi", null, null), DRA_ANA, "token"))
                .isInstanceOf(RegraNegocioException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void resumoDaConversaMostraOOutroParticipanteEAsNaoLidas() {
        Mensagem resposta = new Mensagem("2", 8, "Enf. Bruno", "ENFERMEIRO", 7, "Dra. Ana", "MEDICO", 1,
                null, null, "Já estou indo.", AGORA);
        Mensagem pergunta = new Mensagem("1", 7, "Dra. Ana", "MEDICO", 8, "Enf. Bruno", "ENFERMEIRO", 1,
                null, null, "Pode avaliar o leito 2?", AGORA.minusSeconds(60));

        ConversaResponse resumo = MensagemService.resumo(List.of(resposta, pergunta), 7);

        assertThat(resumo.usuarioId()).isEqualTo(8);
        assertThat(resumo.nome()).isEqualTo("Enf. Bruno");
        assertThat(resumo.ultimaMensagem()).isEqualTo("Já estou indo.");
        assertThat(resumo.ultimaEnviadaPorMim()).isFalse();
        assertThat(resumo.naoLidas()).isEqualTo(1);
    }

    @Test
    void aChaveDaConversaEAMesmaNosDoisSentidos() {
        assertThat(Mensagem.chaveDaConversa(7, 8)).isEqualTo(Mensagem.chaveDaConversa(8, 7));
    }
}
