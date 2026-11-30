package com.healthsys.patient.paciente;

import com.healthsys.patient.anexo.AnexoService;
import com.healthsys.patient.clinico.ClinicoService;
import com.healthsys.patient.clinico.Profissional;
import com.healthsys.patient.eventos.RegistroDeEventos;
import com.healthsys.patient.exception.ConflitoEdicaoException;
import com.healthsys.patient.exception.CpfJaCadastradoException;
import com.healthsys.patient.exception.PacienteComRegistrosClinicosException;
import com.healthsys.patient.exception.RecursoNaoEncontradoException;
import com.healthsys.patient.paciente.dto.PacienteRequest;
import com.healthsys.patient.paciente.dto.PacienteResponse;
import com.healthsys.patient.paciente.dto.PaginaResponse;
import com.healthsys.patient.seguranca.CifraDeCpf;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PacienteServiceTest {

    private static final Profissional QUEM = new Profissional(5, "Carla", "RECEPCIONISTA");
    private static final CifraDeCpf CIFRA = new CifraDeCpf("segredo-de-teste-com-mais-de-32-caracteres");

    private PacienteRepository repository;
    private ClinicoService clinico;
    private AnexoService anexos;
    private RegistroDeEventos eventos;
    private PacienteService service;

    @BeforeEach
    void setUp() {
        repository = mock(PacienteRepository.class);
        clinico = mock(ClinicoService.class);
        anexos = mock(AnexoService.class);
        eventos = mock(RegistroDeEventos.class);
        service = new PacienteService(repository, clinico, anexos, eventos, CIFRA);
        when(repository.save(any(Paciente.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.saveAndFlush(any(Paciente.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static PacienteRequest requisicao(String cpf, String email) {
        return requisicao(cpf, email, null);
    }

    private static PacienteRequest requisicao(String cpf, String email, Long versao) {
        return new PacienteRequest("  Maria Silva  ", cpf, LocalDate.of(1990, 5, 15), Sexo.F,
                " (85) 98888-0001 ", email, "   ", versao);
    }

    /** Paciente já gravado, na versão informada (no sistema real quem preenche esse campo é o JPA). */
    private static Paciente pacienteNaVersao(String cpf, long versao) {
        Paciente p = new Paciente("Maria", cpf, CIFRA.indice(cpf), LocalDate.of(1990, 5, 15), Sexo.F, null, null, null);
        ReflectionTestUtils.setField(p, "versao", versao);
        return p;
    }

    @Test
    void criarNormalizaCpfEmailECamposVazios() {
        PacienteResponse resp = service.criar(requisicao("529.982.247-25", " Maria@Email.COM "), QUEM);

        ArgumentCaptor<Paciente> captor = ArgumentCaptor.forClass(Paciente.class);
        verify(repository).save(captor.capture());
        Paciente salvo = captor.getValue();

        assertThat(salvo.getNome()).isEqualTo("Maria Silva");
        assertThat(salvo.getCpf()).isEqualTo("52998224725");
        assertThat(salvo.getCpfIndice()).isEqualTo(CIFRA.indice("52998224725")).hasSize(64);
        assertThat(salvo.getEmail()).isEqualTo("maria@email.com");
        assertThat(salvo.getTelefone()).isEqualTo("(85) 98888-0001");
        assertThat(salvo.getEndereco()).isNull();
        assertThat(resp.idade()).isGreaterThanOrEqualTo(36);
    }

    @Test
    void criarRejeitaCpfDuplicado() {
        when(repository.existsByCpfIndice(CIFRA.indice("52998224725"))).thenReturn(true);

        assertThatThrownBy(() -> service.criar(requisicao("529.982.247-25", null), QUEM))
                .isInstanceOf(CpfJaCadastradoException.class);
        verify(repository, never()).save(any());
        verifyNoInteractions(eventos);
    }

    @Test
    @SuppressWarnings("unchecked")
    void criarPublicaEventoSemCpfNemContato() {
        service.criar(requisicao("529.982.247-25", "maria@email.com"), QUEM);

        ArgumentCaptor<Map<String, Object>> dados = ArgumentCaptor.forClass(Map.class);
        verify(eventos).registrar(eq("PACIENTE_CRIADO"), any(), eq("Maria Silva"), eq(QUEM), dados.capture());
        assertThat(dados.getValue()).containsOnlyKeys("id", "nome", "dataNascimento", "sexo");
    }

    @Test
    void atualizarRejeitaCpfDeOutroPaciente() {
        when(repository.findById(1)).thenReturn(Optional.of(pacienteNaVersao("11144477735", 3L)));
        when(repository.existsByCpfIndiceAndIdNot(CIFRA.indice("52998224725"), 1)).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(1, requisicao("52998224725", null, 3L), QUEM))
                .isInstanceOf(CpfJaCadastradoException.class);
    }

    @Test
    void atualizarComVersaoAtualSalvaAAlteracao() {
        when(repository.findById(1)).thenReturn(Optional.of(pacienteNaVersao("11144477735", 3L)));

        PacienteResponse resp = service.atualizar(1, requisicao("529.982.247-25", null, 3L), QUEM);

        verify(repository).saveAndFlush(any(Paciente.class));
        verify(eventos).registrar(eq("PACIENTE_ATUALIZADO"), any(), eq("Maria Silva"), eq(QUEM), any());
        assertThat(resp.cpf()).isEqualTo("52998224725");
    }

    @Test
    void atualizarComVersaoDesatualizadaNaoSobrescreve() {
        // No banco o paciente já está na versão 5 (alguém salvou); a tela ainda tinha a 4.
        when(repository.findById(1)).thenReturn(Optional.of(pacienteNaVersao("11144477735", 5L)));

        assertThatThrownBy(() -> service.atualizar(1, requisicao("52998224725", null, 4L), QUEM))
                .isInstanceOf(ConflitoEdicaoException.class);
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(eventos);
    }

    @Test
    void atualizarSemVersaoEhRecusado() {
        when(repository.findById(1)).thenReturn(Optional.of(pacienteNaVersao("11144477735", 3L)));

        assertThatThrownBy(() -> service.atualizar(1, requisicao("52998224725", null, null), QUEM))
                .isInstanceOf(ConflitoEdicaoException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void buscaPeloCpfCompletoUsaOIndiceEComTextoUsaNome() {
        when(repository.findByCpfIndice(anyString(), any())).thenReturn(new PageImpl<>(List.of()));
        when(repository.findByNomeContainingIgnoreCase(anyString(), any())).thenReturn(new PageImpl<>(List.of()));

        service.listar("529.982.247-25", PageRequest.of(0, 20));
        service.listar(" maria ", PageRequest.of(0, 20));

        verify(repository).findByCpfIndice(eq(CIFRA.indice("52998224725")), any());
        verify(repository).findByNomeContainingIgnoreCase(eq("maria"), any());
    }

    @Test
    void buscaPorPedacoDoCpfNaoEncontraNinguem() {
        // O CPF é cifrado: um pedaço não pode ser comparado (e não deve revelar quem começa com aqueles dígitos).
        PaginaResponse<PacienteResponse> pagina = service.listar("529.982", PageRequest.of(0, 20));

        assertThat(pagina.conteudo()).isEmpty();
        assertThat(pagina.totalElementos()).isZero();
        verify(repository, never()).findByCpfIndice(anyString(), any());
        verify(repository, never()).findByNomeContainingIgnoreCase(anyString(), any());
    }

    @Test
    void listarDevolveUmaPaginaComOsTotais() {
        when(repository.findAll(any(Pageable.class))).thenReturn(
                new PageImpl<>(List.of(pacienteNaVersao("11144477735", 0L)), PageRequest.of(1, 20), 41));

        PaginaResponse<PacienteResponse> pagina = service.listar(null, PageRequest.of(1, 20));

        assertThat(pagina.conteudo()).hasSize(1);
        assertThat(pagina.pagina()).isEqualTo(1);
        assertThat(pagina.tamanho()).isEqualTo(20);
        assertThat(pagina.totalElementos()).isEqualTo(41);
        assertThat(pagina.totalPaginas()).isEqualTo(3);
    }

    @Test
    void listarLimitaOTamanhoEIgnoraOrdenacaoNaoPrevista() {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.listar("", PageRequest.of(2, 5000, Sort.by(Sort.Order.desc("nome"), Sort.Order.asc("cpf"))));

        ArgumentCaptor<Pageable> usado = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(usado.capture());
        assertThat(usado.getValue().getPageSize()).isEqualTo(100);
        assertThat(usado.getValue().getPageNumber()).isEqualTo(2);
        assertThat(usado.getValue().getSort()).containsExactly(Sort.Order.desc("nome"), Sort.Order.asc("id"));
    }

    @Test
    void removerPacienteSemRegistrosClinicosApagaOCadastro() {
        Paciente paciente = pacienteNaVersao("11144477735", 0L);
        when(repository.findById(1)).thenReturn(Optional.of(paciente));
        when(clinico.possuiRegistrosClinicos(1)).thenReturn(false);

        service.remover(1, QUEM);

        verify(anexos).apagarArquivosAoConfirmarExclusao(1);
        verify(repository).delete(paciente);
        verify(eventos).registrar(eq("PACIENTE_REMOVIDO"), any(), eq("Maria"), eq(QUEM), any());
    }

    @Test
    void removerPacienteComProntuarioEhRecusado() {
        when(repository.findById(1)).thenReturn(Optional.of(pacienteNaVersao("11144477735", 0L)));
        when(clinico.possuiRegistrosClinicos(1)).thenReturn(true);

        assertThatThrownBy(() -> service.remover(1, QUEM))
                .isInstanceOf(PacienteComRegistrosClinicosException.class);
        verify(repository, never()).delete(any());
        verifyNoInteractions(eventos);
    }

    @Test
    void removerPacienteComLaudoAnexadoEhRecusado() {
        when(repository.findById(1)).thenReturn(Optional.of(pacienteNaVersao("11144477735", 0L)));
        when(anexos.possuiLaudo(1)).thenReturn(true);

        assertThatThrownBy(() -> service.remover(1, QUEM))
                .isInstanceOf(PacienteComRegistrosClinicosException.class);
        verify(anexos, never()).apagarArquivosAoConfirmarExclusao(any());
        verify(repository, never()).delete(any());
    }

    @Test
    void buscarInexistenteLancaNaoEncontrado() {
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarPorId(99)).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
