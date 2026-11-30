package com.healthsys.triage.escala;

import com.healthsys.triage.escala.dto.PlantaoRequest;
import com.healthsys.triage.escala.dto.PlantaoResponse;
import com.healthsys.triage.escala.dto.PresencaEquipeResponse;
import com.healthsys.triage.eventos.RegistroDeEventos;
import com.healthsys.triage.exception.AcaoNaoPermitidaException;
import com.healthsys.triage.exception.DadosInvalidosException;
import com.healthsys.triage.exception.RecursoNaoEncontradoException;
import com.healthsys.triage.exception.RegraNegocioException;
import com.healthsys.triage.profissional.ProfissionalClient;
import com.healthsys.triage.profissional.ProfissionalResumo;
import com.healthsys.triage.triagem.Profissional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EscalaServiceTest {

    private static final String TOKEN = "Bearer abc";
    private static final Profissional ADMIN = new Profissional(1, "Administrador", "ADMIN");
    private static final Profissional ENFERMEIRA = new Profissional(8, "Enf. Bia", "ENFERMEIRO");
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 30, 10, 0);
    private static final Clock RELOGIO = Clock.fixed(AGORA.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    private PlantaoRepository repository;
    private ProfissionalClient profissionais;
    private RegistroDeEventos eventos;
    private EscalaService service;

    @BeforeEach
    void setUp() {
        repository = mock(PlantaoRepository.class);
        profissionais = mock(ProfissionalClient.class);
        eventos = mock(RegistroDeEventos.class);
        service = new EscalaService(repository, profissionais, eventos, RELOGIO);
        when(profissionais.buscar(8, TOKEN)).thenReturn(new ProfissionalResumo(8, "Enf. Bia", "ENFERMEIRO", null));
        when(repository.saveAndFlush(any(Plantao.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static Plantao plantao(LocalDateTime inicio, LocalDateTime fim, StatusPlantao status) {
        Plantao p = new Plantao(8, "Enf. Bia", "ENFERMEIRO", Setor.UTI, inicio, fim, ADMIN, AGORA);
        ReflectionTestUtils.setField(p, "id", 10);
        ReflectionTestUtils.setField(p, "status", status);
        return p;
    }

    private Plantao naBase(LocalDateTime inicio, StatusPlantao status) {
        Plantao p = plantao(inicio, inicio.plusHours(12), status);
        when(repository.findById(10)).thenReturn(Optional.of(p));
        return p;
    }

    private static PlantaoRequest pedido(LocalDateTime inicio, LocalDateTime fim) {
        return new PlantaoRequest(8, Setor.UTI, inicio, fim);
    }

    @Test
    void escalaOProfissionalEAvisaPorEvento() {
        PlantaoResponse r = service.escalar(pedido(AGORA.plusHours(1), AGORA.plusHours(13)), ADMIN, TOKEN);

        assertThat(r.status()).isEqualTo(StatusPlantao.PREVISTO);
        assertThat(r.profissionalNome()).isEqualTo("Enf. Bia");
        verify(eventos).registrar(eq("PLANTAO_ATRIBUIDO"), isNull(), isNull(), eq(ADMIN), anyMap());
    }

    @Test
    void recusaPlantaoNoPassadoInvertidoOuLongoDemais() {
        assertThatThrownBy(() -> service.escalar(pedido(AGORA.minusHours(1), AGORA.plusHours(5)), ADMIN, TOKEN))
                .isInstanceOf(DadosInvalidosException.class);
        assertThatThrownBy(() -> service.escalar(pedido(AGORA.plusHours(2), AGORA.plusHours(1)), ADMIN, TOKEN))
                .isInstanceOf(DadosInvalidosException.class);
        assertThatThrownBy(() -> service.escalar(pedido(AGORA.plusHours(1), AGORA.plusHours(26)), ADMIN, TOKEN))
                .isInstanceOf(DadosInvalidosException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void sobreposicaoTemMotivoLegivel() {
        when(repository.findByProfissionalIdAndInicioLessThanAndFimGreaterThan(eq(8), any(), any()))
                .thenReturn(List.of(plantao(AGORA.plusHours(2), AGORA.plusHours(8), StatusPlantao.PREVISTO)));

        assertThatThrownBy(() -> service.escalar(pedido(AGORA.plusHours(1), AGORA.plusHours(13)), ADMIN, TOKEN))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Enf. Bia já está escalado(a) de 30/11 às 12:00 até 30/11 às 18:00.");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void soOProprioProfissionalRegistraAPresenca() {
        naBase(AGORA, StatusPlantao.PREVISTO);

        assertThatThrownBy(() -> service.registrarEntrada(10, new Profissional(9, "Enf. Caio", "ENFERMEIRO")))
                .isInstanceOf(AcaoNaoPermitidaException.class);
    }

    @Test
    void entradaAbre60MinutosAntesEValeAteOFim() {
        naBase(AGORA.plusMinutes(61), StatusPlantao.PREVISTO);
        assertThatThrownBy(() -> service.registrarEntrada(10, ENFERMEIRA)).hasMessageContaining("Cedo demais");

        naBase(AGORA.minusHours(12), StatusPlantao.AUSENTE);
        assertThatThrownBy(() -> service.registrarEntrada(10, ENFERMEIRA)).hasMessageContaining("terminou");

        naBase(AGORA.plusMinutes(60), StatusPlantao.PREVISTO);
        assertThat(service.registrarEntrada(10, ENFERMEIRA).status()).isEqualTo(StatusPlantao.PRESENTE);
    }

    @Test
    void quemChegaAtrasadoAindaRegistraAEntradaEDepoisASaida() {
        naBase(AGORA.minusHours(1), StatusPlantao.AUSENTE);

        assertThat(service.registrarEntrada(10, ENFERMEIRA).entradaEm()).isEqualTo(AGORA);
        assertThat(service.registrarSaida(10, ENFERMEIRA).status()).isEqualTo(StatusPlantao.CONCLUIDO);
    }

    @Test
    void marcaAusenciaSoDepoisDaToleranciaEAvisa() {
        naBase(AGORA.minusMinutes(15), StatusPlantao.PREVISTO);
        assertThat(service.marcarAusencia(10)).isFalse();
        verifyNoInteractions(eventos);

        naBase(AGORA.minusMinutes(16), StatusPlantao.PREVISTO);
        assertThat(service.marcarAusencia(10)).isTrue();
        verify(eventos).registrar(eq("PROFISSIONAL_AUSENTE"), isNull(), isNull(), isNull(), anyMap());
    }

    @Test
    void naoRemovePlantaoComPresencaNemDeOutraUnidade() {
        naBase(AGORA, StatusPlantao.PRESENTE);
        assertThatThrownBy(() -> service.remover(10, ADMIN)).isInstanceOf(RegraNegocioException.class);

        assertThatThrownBy(() -> service.remover(10, new Profissional(2, "Admin UPA", "ADMIN", 2)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(repository, never()).delete(any());
    }

    @Test
    void relatorioSomaHorasContaAtrasosEAusencias() {
        LocalDateTime dia = LocalDateTime.of(2026, 11, 2, 7, 0);
        Plantao pontual = plantao(dia, dia.plusHours(6), StatusPlantao.CONCLUIDO);
        ReflectionTestUtils.setField(pontual, "entradaEm", dia.minusMinutes(30)); // chegar cedo não conta
        ReflectionTestUtils.setField(pontual, "saidaEm", dia.plusHours(6));
        Plantao atrasado = plantao(dia.plusDays(1), dia.plusDays(1).plusHours(6), StatusPlantao.CONCLUIDO);
        ReflectionTestUtils.setField(atrasado, "entradaEm", dia.plusDays(1).plusMinutes(30));
        ReflectionTestUtils.setField(atrasado, "saidaEm", dia.plusDays(1).plusHours(8)); // sair depois não conta
        Plantao faltou = plantao(dia.plusDays(2), dia.plusDays(2).plusHours(6), StatusPlantao.AUSENTE);
        when(repository.findByUnidadeIdAndInicioGreaterThanEqualAndInicioLessThan(1,
                LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0)))
                .thenReturn(List.of(pontual, atrasado, faltou));

        List<PresencaEquipeResponse> relatorio =
                service.presencaDaEquipe(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 1);

        assertThat(relatorio).containsExactly(
                new PresencaEquipeResponse(8, "Enf. Bia", "ENFERMEIRO", 3, 18.0, 11.5, 1, 1));
    }
}
