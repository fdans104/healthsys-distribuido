package com.healthsys.notification.notificacao;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegrasDeNotificacaoTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Instant AGORA = Instant.parse("2026-11-22T10:00:00Z");

    private static JsonNode evento(String tipo, String dados) throws Exception {
        return MAPPER.readTree("""
                {"eventoId":"ev-1","tipo":"%s","origem":"teste","ocorridoEm":"2026-11-22T09:59:00Z",
                 "pacienteId":1,"pacienteNome":"Maria Silva",
                 "autor":{"id":7,"nome":"Dra. Ana","perfil":"MEDICO"},
                 "dados":%s}
                """.formatted(tipo, dados));
    }

    @Test
    void pacienteCadastradoAvisaARecepcao() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(evento("PACIENTE_CRIADO", "{\"id\":1}"), AGORA).orElseThrow();

        assertThat(n.getTitulo()).isEqualTo("Novo paciente cadastrado");
        assertThat(n.getPerfisDestino()).containsExactly("RECEPCIONISTA");
        assertThat(n.getMensagem()).contains("Maria Silva");
        assertThat(n.getSecao()).isEqualTo("pacientes");
    }

    @Test
    void edicaoEExclusaoDeCadastroNaoGeramAviso() throws Exception {
        assertThat(RegrasDeNotificacao.traduzir(evento("PACIENTE_ATUALIZADO", "{}"), AGORA)).isEmpty();
        assertThat(RegrasDeNotificacao.traduzir(evento("PACIENTE_REMOVIDO", "{}"), AGORA)).isEmpty();
    }

    @Test
    void pacienteNaTriagemAvisaAEnfermagem() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(
                evento("TRIAGEM_ABERTA", "{\"queixaPrincipal\":\"Febre\"}"), AGORA).orElseThrow();

        assertThat(n.getId()).isEqualTo("ev-1");
        assertThat(n.getPerfisDestino()).containsExactly("ENFERMEIRO");
        assertThat(n.getMensagem()).contains("Maria Silva").contains("Febre");
        assertThat(n.getGravidade()).isEqualTo(Gravidade.INFO);
        assertThat(n.getSecao()).isEqualTo("triagem");
        assertThat(n.getOcorridoEm()).isEqualTo(Instant.parse("2026-11-22T09:59:00Z"));
        assertThat(n.getCriadaEm()).isEqualTo(AGORA);
    }

    @Test
    void teletriagemAvisaAEnfermagemQueOPacienteAguardaContato() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(
                evento("TRIAGEM_ABERTA", "{\"queixaPrincipal\":\"Febre\",\"modalidade\":\"REMOTA\"}"), AGORA).orElseThrow();

        assertThat(n.getTitulo()).isEqualTo("Nova teletriagem");
        assertThat(n.getPerfisDestino()).containsExactly("ENFERMEIRO");
        assertThat(n.getMensagem()).contains("Maria Silva").contains("Febre").contains("telefone ou vídeo");
    }

    @Test
    void riscoCriticoAvisaMedicoEEnfermagemEmDestaque() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(
                evento("TRIAGEM_AVALIADA", "{\"classificacaoRisco\":\"CRITICO\"}"), AGORA).orElseThrow();

        assertThat(n.getGravidade()).isEqualTo(Gravidade.CRITICO);
        assertThat(n.getPerfisDestino()).containsExactlyInAnyOrder("MEDICO", "ENFERMEIRO");
        assertThat(n.destinadaA(99, "MEDICO", 1)).isTrue();
        assertThat(n.destinadaA(99, "RECEPCIONISTA", 1)).isFalse();
        assertThat(n.destinadaA(99, "ADMIN", 1)).isFalse();
    }

    @Test
    void riscoMedioAvisaSoOMedico() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(
                evento("TRIAGEM_AVALIADA", "{\"classificacaoRisco\":\"MEDIO\"}"), AGORA).orElseThrow();

        assertThat(n.getGravidade()).isEqualTo(Gravidade.INFO);
        assertThat(n.getPerfisDestino()).containsExactly("MEDICO");
        assertThat(n.getMensagem()).contains("médio");
    }

    @Test
    void pacienteChamadoAvisaARecepcao() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(
                evento("TRIAGEM_STATUS_ALTERADO", "{\"status\":\"EM_ATENDIMENTO\"}"), AGORA).orElseThrow();

        assertThat(n.getPerfisDestino()).containsExactly("RECEPCIONISTA");
        assertThat(n.getMensagem()).contains("Dra. Ana");
    }

    @Test
    void resultadoDeExameVaiSoParaOMedicoQuePediu() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(evento("EXAME_RESULTADO_REGISTRADO",
                "{\"nome\":\"Hemograma\",\"solicitadoPorId\":7}"), AGORA).orElseThrow();

        assertThat(n.getUsuarioDestinoId()).isEqualTo(7);
        assertThat(n.destinadaA(7, "MEDICO", 1)).isTrue();
        assertThat(n.destinadaA(8, "MEDICO", 1)).isFalse();
        assertThat(n.getGravidade()).isEqualTo(Gravidade.ATENCAO);
    }

    @Test
    void prescricaoAvisaAEnfermagemComDoseEFrequencia() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(evento("MEDICAMENTO_PRESCRITO",
                "{\"nome\":\"Dipirona\",\"dosagem\":\"500 mg\",\"frequencia\":\"de 6 em 6 horas\"}"), AGORA).orElseThrow();

        assertThat(n.getPerfisDestino()).containsExactly("ENFERMEIRO");
        assertThat(n.getMensagem()).isEqualTo("Dra. Ana prescreveu Dipirona 500 mg, de 6 em 6 horas para Maria Silva.");
    }

    @Test
    void alertaCriticoDoMonitorAvisaMedicoEEnfermagem() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(evento("ALERTA_SINAIS_VITAIS",
                "{\"leito\":\"UTI-01\",\"gravidade\":\"CRITICO\",\"mensagem\":\"saturação 84%\"}"), AGORA).orElseThrow();

        assertThat(n.getGravidade()).isEqualTo(Gravidade.CRITICO);
        assertThat(n.getTitulo()).contains("UTI-01");
        assertThat(n.getPerfisDestino()).containsExactlyInAnyOrder("MEDICO", "ENFERMEIRO");
        assertThat(n.getSecao()).isEqualTo("leitos");
    }

    private static final String DADOS_DA_CONSULTA =
            "{\"medicoId\":7,\"medicoNome\":\"Dra. Ana\",\"inicio\":\"2026-12-01T14:30\",\"sala\":\"CONS-03\"}";

    @Test
    void consultaAgendadaAvisaSoOMedicoDela() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(evento("CONSULTA_AGENDADA", DADOS_DA_CONSULTA), AGORA)
                .orElseThrow();

        assertThat(n.getUsuarioDestinoId()).isEqualTo(7);
        assertThat(n.destinadaA(7, "MEDICO", 1)).isTrue();
        assertThat(n.destinadaA(8, "MEDICO", 1)).isFalse();
        assertThat(n.getMensagem()).isEqualTo("Maria Silva foi agendado para 01/12 às 14:30 na sala CONS-03.");
        assertThat(n.getGravidade()).isEqualTo(Gravidade.INFO);
        assertThat(n.getSecao()).isEqualTo("agenda");
    }

    @Test
    void pacienteQueChegouAvisaOMedicoEmDestaque() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(evento("PACIENTE_CHECKIN", DADOS_DA_CONSULTA), AGORA)
                .orElseThrow();

        assertThat(n.getUsuarioDestinoId()).isEqualTo(7);
        assertThat(n.getMensagem()).isEqualTo("Maria Silva chegou para 14:30, sala CONS-03.");
        assertThat(n.getGravidade()).isEqualTo(Gravidade.ATENCAO);
    }

    @Test
    void pacienteQueFaltouAvisaARecepcao() throws Exception {
        Notificacao n = RegrasDeNotificacao.traduzir(evento("PACIENTE_FALTOU", DADOS_DA_CONSULTA), AGORA)
                .orElseThrow();

        assertThat(n.getPerfisDestino()).containsExactly("RECEPCIONISTA");
        assertThat(n.getUsuarioDestinoId()).isNull();
        assertThat(n.getMensagem()).isEqualTo("Maria Silva não compareceu à consulta de 01/12 às 14:30 com Dra. Ana.");
    }

    @Test
    void consultaRegistradaNaoGeraAviso() throws Exception {
        Optional<Notificacao> n = RegrasDeNotificacao.traduzir(evento("CONSULTA_REGISTRADA", "{}"), AGORA);
        assertThat(n).isEmpty();
    }

    @Test
    void semAutorNemNomeDoPacienteOTextoContinuaClaro() throws Exception {
        JsonNode e = MAPPER.readTree("""
                {"eventoId":"ev-2","tipo":"LEITO_LIBERADO","pacienteId":5,"dados":{"leito":"ENF-02"}}
                """);
        Notificacao n = RegrasDeNotificacao.traduzir(e, AGORA).orElseThrow();

        assertThat(n.getMensagem()).isEqualTo("O leito ENF-02 foi liberado por um profissional e precisa de higienização.");
        assertThat(n.getPacienteNome()).isNull();
    }

    @Test
    void eventoForaDoFormatoEhRecusado() throws Exception {
        assertThatThrownBy(() -> RegrasDeNotificacao.traduzir(MAPPER.readTree("{\"tipo\":\"X\"}"), AGORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void avisoDePerfilFicaNaUnidadeDoEvento() throws Exception {
        var evento = new com.fasterxml.jackson.databind.ObjectMapper().readTree("""
                {"eventoId":"ev-u","tipo":"TRIAGEM_ABERTA","unidadeId":2,"pacienteId":1,"pacienteNome":"Maria",
                 "dados":{"queixaPrincipal":"Febre"}}
                """);

        Notificacao n = RegrasDeNotificacao.traduzir(evento, java.time.Instant.EPOCH).orElseThrow();

        assertThat(n.getUnidadeId()).isEqualTo(2);
        assertThat(n.destinadaA(5, "ENFERMEIRO", 2)).isTrue();
        assertThat(n.destinadaA(5, "ENFERMEIRO", 1)).isFalse();
    }

    @Test
    void plantaoAvisaOEscaladoEAusenciaAvisaAEquipe() throws Exception {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        Notificacao atribuido = RegrasDeNotificacao.traduzir(mapper.readTree("""
                {"eventoId":"ev-p","tipo":"PLANTAO_ATRIBUIDO","unidadeId":1,
                 "dados":{"profissionalId":7,"setor":"UTI","inicio":"2026-12-01T07:00"}}
                """), java.time.Instant.EPOCH).orElseThrow();
        Notificacao ausente = RegrasDeNotificacao.traduzir(mapper.readTree("""
                {"eventoId":"ev-a","tipo":"PROFISSIONAL_AUSENTE","unidadeId":1,
                 "dados":{"profissionalNome":"Enf. Bia","setor":"EMERGENCIA","inicio":"2026-12-01T07:00"}}
                """), java.time.Instant.EPOCH).orElseThrow();

        assertThat(atribuido.getMensagem()).isEqualTo("Você foi escalado(a) para UTI em 01/12 às 07:00.");
        assertThat(atribuido.destinadaA(7, "MEDICO", 1)).isTrue();
        assertThat(atribuido.destinadaA(8, "MEDICO", 1)).isFalse();
        assertThat(ausente.getMensagem()).contains("Emergência", "Enf. Bia");
        assertThat(ausente.destinadaA(9, "ENFERMEIRO", 1)).isTrue();
        assertThat(ausente.destinadaA(9, "RECEPCIONISTA", 1)).isFalse();
    }
}
