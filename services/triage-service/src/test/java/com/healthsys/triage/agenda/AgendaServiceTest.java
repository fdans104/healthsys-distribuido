package com.healthsys.triage.agenda;

import com.healthsys.triage.agenda.dto.AgendamentoRequest;
import com.healthsys.triage.agenda.dto.AgendamentoResponse;
import com.healthsys.triage.agenda.dto.CancelamentoRequest;
import com.healthsys.triage.agenda.dto.ComparecimentoResponse;
import com.healthsys.triage.eventos.RegistroDeEventos;
import com.healthsys.triage.exception.AcaoNaoPermitidaException;
import com.healthsys.triage.exception.ConflitoEdicaoException;
import com.healthsys.triage.exception.DadosInvalidosException;
import com.healthsys.triage.exception.RecursoNaoEncontradoException;
import com.healthsys.triage.exception.RegraNegocioException;
import com.healthsys.triage.paciente.PacienteClient;
import com.healthsys.triage.paciente.PacienteResumo;
import com.healthsys.triage.profissional.ProfissionalClient;
import com.healthsys.triage.profissional.ProfissionalResumo;
import com.healthsys.triage.triagem.Profissional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AgendaServiceTest {

    private static final String TOKEN = "Bearer abc";
    private static final Profissional RECEPCAO = new Profissional(5, "Carla", "RECEPCIONISTA");
    private static final Profissional MEDICA = new Profissional(7, "Dra. Ana", "MEDICO");
    private static final Profissional OUTRO_MEDICO = new Profissional(9, "Dr. Paulo", "MEDICO");
    /** "Agora" é 30/11/2026 às 13:00. */
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-30T13:00:00Z"), ZoneId.of("UTC"));
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 30, 13, 0);
    private static final LocalDateTime AS_14H = LocalDateTime.of(2026, 11, 30, 14, 0);

    private AgendamentoRepository repository;
    private PacienteClient pacientes;
    private ProfissionalClient profissionais;
    private RegistroDeEventos eventos;
    private AgendaService service;

    @BeforeEach
    void setUp() {
        repository = mock(AgendamentoRepository.class);
        pacientes = mock(PacienteClient.class);
        profissionais = mock(ProfissionalClient.class);
        eventos = mock(RegistroDeEventos.class);
        service = new AgendaService(repository, pacientes, profissionais, eventos, RELOGIO);
        when(pacientes.buscar(1, TOKEN)).thenReturn(new PacienteResumo(1, "Maria Silva"));
        when(profissionais.buscar(7, TOKEN)).thenReturn(new ProfissionalResumo(7, "Dra. Ana", "MEDICO", "Cardiologia"));
        when(repository.saveAndFlush(any(Agendamento.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static AgendamentoRequest pedido(LocalDateTime inicio) {
        return new AgendamentoRequest(1, 7, " cons 03 ", inicio, null);
    }

    private static Agendamento consulta(Integer medicoId, Integer pacienteId, String sala, LocalDateTime inicio,
                                        StatusAgendamento status) {
        Agendamento a = new Agendamento(pacienteId, "Paciente " + pacienteId, medicoId, "Médico " + medicoId,
                "Cardiologia", sala, inicio, inicio.plusMinutes(30), "7KQ2M9XA", RECEPCAO, AGORA);
        ReflectionTestUtils.setField(a, "id", 10);
        ReflectionTestUtils.setField(a, "status", status);
        ReflectionTestUtils.setField(a, "versao", 0L);
        return a;
    }

    private Agendamento naBase(LocalDateTime inicio, StatusAgendamento status) {
        Agendamento a = consulta(7, 1, "CONS-03", inicio, status);
        when(repository.findById(10)).thenReturn(Optional.of(a));
        when(repository.findByCodigoCheckin("7KQ2M9XA")).thenReturn(Optional.of(a));
        return a;
    }

    private void comConflito(Agendamento existente) {
        when(repository.conflitos(eq(1), eq(7), eq("CONS-03"), eq(1), eq(AS_14H), eq(AS_14H.plusMinutes(30)),
                anyCollection())).thenReturn(List.of(existente));
    }

    @Test
    @SuppressWarnings("unchecked")
    void agendaComDuracaoPadraoSalaPadronizadaCodigoEEvento() {
        AgendamentoResponse resp = service.agendar(pedido(AS_14H), RECEPCAO, TOKEN);

        assertThat(resp.status()).isEqualTo(StatusAgendamento.AGENDADO);
        assertThat(resp.sala()).isEqualTo("CONS-03");
        assertThat(resp.fim()).isEqualTo(AS_14H.plusMinutes(30));
        assertThat(resp.pacienteNome()).isEqualTo("Maria Silva");
        assertThat(resp.medicoNome()).isEqualTo("Dra. Ana");
        assertThat(resp.especialidade()).isEqualTo("Cardiologia");
        assertThat(resp.codigoCheckin()).matches("[A-HJ-NP-Z2-9]{8}");

        ArgumentCaptor<Map<String, Object>> dados = ArgumentCaptor.forClass(Map.class);
        verify(eventos).registrar(eq("CONSULTA_AGENDADA"), eq(1), eq("Maria Silva"), eq(RECEPCAO), dados.capture());
        assertThat(dados.getValue()).containsEntry("medicoId", 7).containsEntry("inicio", "2026-11-30T14:00")
                .doesNotContainValue(resp.codigoCheckin());
    }

    @Test
    void naoAgendaNoPassado() {
        assertThatThrownBy(() -> service.agendar(pedido(AGORA.minusMinutes(1)), RECEPCAO, TOKEN))
                .isInstanceOf(DadosInvalidosException.class);
        verifyNoInteractions(pacientes, profissionais);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void soMedicoRecebeConsulta() {
        when(profissionais.buscar(7, TOKEN)).thenReturn(new ProfissionalResumo(7, "Enf. Bia", "ENFERMEIRO", null));

        assertThatThrownBy(() -> service.agendar(pedido(AS_14H), RECEPCAO, TOKEN))
                .isInstanceOf(DadosInvalidosException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void conflitoDeMedicoTemMotivoLegivel() {
        comConflito(consulta(7, 2, "CONS-09", AS_14H, StatusAgendamento.AGENDADO));

        assertThatThrownBy(() -> service.agendar(pedido(AS_14H), RECEPCAO, TOKEN))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Dra. Ana já tem consulta das 14:00 às 14:30.");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void conflitoDeSalaTemMotivoLegivel() {
        comConflito(consulta(9, 2, "CONS-03", AS_14H, StatusAgendamento.AGENDADO));

        assertThatThrownBy(() -> service.agendar(pedido(AS_14H), RECEPCAO, TOKEN))
                .hasMessage("A sala CONS-03 está ocupada das 14:00 às 14:30.");
    }

    @Test
    void conflitoDePacienteTemMotivoLegivel() {
        comConflito(consulta(9, 1, "CONS-09", AS_14H, StatusAgendamento.PRESENTE));

        assertThatThrownBy(() -> service.agendar(pedido(AS_14H), RECEPCAO, TOKEN))
                .hasMessage("Maria Silva já tem consulta das 14:00 às 14:30.");
    }

    @Test
    void medicoVeSoAsPropriasConsultasSemOCodigo() {
        when(repository.findByUnidadeIdAndMedicoIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(eq(1), eq(7), any(), any()))
                .thenReturn(List.of(consulta(7, 1, "CONS-03", AS_14H, StatusAgendamento.AGENDADO)));

        List<AgendamentoResponse> lista = service.listar(AS_14H.minusDays(1), AS_14H.plusDays(1), 9, MEDICA);

        assertThat(lista).singleElement().satisfies(c -> assertThat(c.codigoCheckin()).isNull());
        verify(repository, never()).findByUnidadeIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(any(), any(), any());
    }

    @Test
    void checkinAceitaDe60MinutosAntesAte15Depois() {
        for (LocalDateTime inicio : List.of(AGORA.plusMinutes(60), AGORA.minusMinutes(15))) {
            Agendamento a = naBase(inicio, StatusAgendamento.AGENDADO);

            AgendamentoResponse resp = service.fazerCheckin(" 7kq2-m9xa ", RECEPCAO);

            assertThat(resp.status()).isEqualTo(StatusAgendamento.PRESENTE);
            assertThat(a.getCheckinEm()).isEqualTo(AGORA);
        }
        verify(eventos, org.mockito.Mockito.times(2))
                .registrar(eq("PACIENTE_CHECKIN"), eq(1), eq("Paciente 1"), eq(RECEPCAO), anyMap());
    }

    @Test
    void checkinForaDaJanelaEhRecusado() {
        naBase(AGORA.plusMinutes(61), StatusAgendamento.AGENDADO);
        assertThatThrownBy(() -> service.fazerCheckin("7KQ2M9XA", RECEPCAO))
                .isInstanceOf(RegraNegocioException.class).hasMessageStartingWith("Cedo demais");

        naBase(AGORA.minusMinutes(16), StatusAgendamento.AGENDADO);
        assertThatThrownBy(() -> service.fazerCheckin("7KQ2M9XA", RECEPCAO))
                .isInstanceOf(RegraNegocioException.class).hasMessageStartingWith("Tolerância encerrada");
        verifyNoInteractions(eventos);
    }

    @Test
    void checkinRepetidoCanceladoOuComFaltaEhRecusado() {
        for (StatusAgendamento status : List.of(StatusAgendamento.PRESENTE, StatusAgendamento.CONCLUIDO,
                StatusAgendamento.CANCELADO, StatusAgendamento.FALTOU)) {
            naBase(AGORA, status);
            assertThatThrownBy(() -> service.fazerCheckin("7KQ2M9XA", RECEPCAO))
                    .as(status.name()).isInstanceOf(RegraNegocioException.class);
        }
        assertThatThrownBy(() -> service.fazerCheckin("NAOEXIST", RECEPCAO))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verifyNoInteractions(eventos);
    }

    @Test
    void cancelamentoGuardaOMotivoEExigeVersaoAtual() {
        Agendamento a = naBase(AS_14H, StatusAgendamento.AGENDADO);

        assertThatThrownBy(() -> service.cancelar(10, new CancelamentoRequest("Médico em cirurgia", 5L), RECEPCAO))
                .isInstanceOf(ConflitoEdicaoException.class);

        service.cancelar(10, new CancelamentoRequest(" Médico em cirurgia ", 0L), RECEPCAO);

        assertThat(a.getStatus()).isEqualTo(StatusAgendamento.CANCELADO);
        assertThat(a.getMotivoCancelamento()).isEqualTo("Médico em cirurgia");
        assertThatThrownBy(() -> service.cancelar(10, new CancelamentoRequest("De novo", 0L), RECEPCAO))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void soOProprioMedicoConcluiEDepoisDoCheckin() {
        Agendamento a = naBase(AGORA, StatusAgendamento.AGENDADO);
        assertThatThrownBy(() -> service.concluir(10, 0L, OUTRO_MEDICO)).isInstanceOf(AcaoNaoPermitidaException.class);
        assertThatThrownBy(() -> service.concluir(10, 0L, MEDICA)).isInstanceOf(RegraNegocioException.class);

        ReflectionTestUtils.setField(a, "status", StatusAgendamento.PRESENTE);
        AgendamentoResponse resp = service.concluir(10, 0L, MEDICA);

        assertThat(resp.status()).isEqualTo(StatusAgendamento.CONCLUIDO);
        assertThat(resp.codigoCheckin()).isNull();
    }

    @Test
    void depoisDaToleranciaViraFaltaEAvisa() {
        when(repository.idsComInicioAntesDe(StatusAgendamento.AGENDADO, AGORA.minusMinutes(15)))
                .thenReturn(List.of(10));
        Agendamento a = naBase(AGORA.minusMinutes(16), StatusAgendamento.AGENDADO);

        assertThat(service.atrasadas()).containsExactly(10);
        assertThat(service.marcarFalta(10)).isTrue();

        assertThat(a.getStatus()).isEqualTo(StatusAgendamento.FALTOU);
        verify(eventos).registrar(eq("PACIENTE_FALTOU"), eq(1), eq("Paciente 1"), isNull(), anyMap());
    }

    @Test
    void naoMarcaFaltaDeQuemChegouOuAindaEstaNaTolerancia() {
        naBase(AGORA.minusMinutes(16), StatusAgendamento.PRESENTE);
        assertThat(service.marcarFalta(10)).isFalse();

        naBase(AGORA.minusMinutes(15), StatusAgendamento.AGENDADO);
        assertThat(service.marcarFalta(10)).isFalse();
        verifyNoInteractions(eventos);
    }

    @Test
    void comparecimentoPorMedicoCalculaOAbsenteismo() {
        when(repository.findByUnidadeIdAndInicioGreaterThanEqualAndInicioLessThan(
                1, LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0)))
                .thenReturn(List.of(
                        consulta(7, 1, "A", AS_14H, StatusAgendamento.PRESENTE),
                        consulta(7, 2, "A", AS_14H.plusHours(1), StatusAgendamento.CONCLUIDO),
                        consulta(7, 3, "A", AS_14H.plusHours(2), StatusAgendamento.FALTOU),
                        consulta(7, 4, "A", AS_14H.plusHours(3), StatusAgendamento.AGENDADO),
                        consulta(7, 5, "A", AS_14H.plusHours(4), StatusAgendamento.CANCELADO)));

        List<ComparecimentoResponse> relatorio =
                service.comparecimento(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 1);

        // 4 agendadas (a cancelada não conta); 1 falta em 3 com resultado = 33,3%.
        assertThat(relatorio).containsExactly(
                new ComparecimentoResponse(7, "Médico 7", "Cardiologia", 4, 2, 1, 1, 33.3));
        assertThat(ComparecimentoCsv.gerar(relatorio))
                .startsWith("﻿Médico;Especialidade;")
                .contains("\r\nMédico 7;Cardiologia;4;2;1;1;33,3\r\n");
    }
}
