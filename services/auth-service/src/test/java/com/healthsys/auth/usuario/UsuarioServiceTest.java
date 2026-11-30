package com.healthsys.auth.usuario;

import com.healthsys.auth.unidade.TipoUnidade;
import com.healthsys.auth.unidade.Unidade;
import com.healthsys.auth.unidade.UnidadeRepository;
import com.healthsys.auth.conta.ContaService;
import com.healthsys.auth.exception.DadosInvalidosException;
import com.healthsys.auth.exception.EmailJaCadastradoException;
import com.healthsys.auth.exception.RecursoNaoEncontradoException;
import com.healthsys.auth.exception.RegistroJaCadastradoException;
import com.healthsys.auth.usuario.dto.UsuarioCreateRequest;
import com.healthsys.auth.usuario.dto.UsuarioResponse;
import com.healthsys.auth.usuario.dto.UsuarioUpdateRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UsuarioServiceTest {

    private UsuarioRepository repository;
    private PasswordEncoder encoder;
    private ContaService conta;
    private UsuarioService service;
    private UnidadeRepository unidades;

    private static Unidade unidade(int id, String nome, boolean ativa) {
        Unidade u = new Unidade(nome, TipoUnidade.HOSPITAL, null);
        u.alterar(nome, TipoUnidade.HOSPITAL, null, ativa);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @BeforeEach
    void setUp() {
        repository = mock(UsuarioRepository.class);
        encoder = new BCryptPasswordEncoder();
        conta = mock(ContaService.class);
        unidades = mock(UnidadeRepository.class);
        service = new UsuarioService(repository, encoder, conta, unidades);
        when(unidades.findById(1)).thenReturn(Optional.of(unidade(1, "Hospital Central", true)));
        when(unidades.findById(2)).thenReturn(Optional.of(unidade(2, "UPA Norte", true)));
        when(unidades.findById(3)).thenReturn(Optional.of(unidade(3, "UBS Fechada", false)));
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void criarGravaHashDaSenhaENormalizaEmail() {
        var req = medico("  Dra. Ana  ", " Ana@Hospital.COM ");

        UsuarioResponse resp = service.criar(req);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(repository).save(captor.capture());
        Usuario salvo = captor.getValue();

        assertThat(salvo.getEmail()).isEqualTo("ana@hospital.com");
        assertThat(salvo.getNome()).isEqualTo("Dra. Ana");
        assertThat(salvo.getSenhaHash()).isNotEqualTo("senhaForte123");
        assertThat(encoder.matches("senhaForte123", salvo.getSenhaHash())).isTrue();
        assertThat(resp.perfil()).isEqualTo(Perfil.MEDICO);
        // Conta nova nasce pendente e recebe o link de confirmação.
        assertThat(salvo.isEmailVerificado()).isFalse();
        assertThat(resp.emailVerificado()).isFalse();
        verify(conta).enviarConfirmacao(salvo);
    }

    @Test
    void semUnidadeInformadaVaiParaAPadraoEUnidadeDesativadaERecusada() {
        UsuarioResponse padrao = service.criar(medico("Ana", "ana@hospital.com"));
        assertThat(padrao.unidadeId()).isEqualTo(1);
        assertThat(padrao.unidadeNome()).isEqualTo("Hospital Central");

        UsuarioResponse naUpa = service.criar(new UsuarioCreateRequest("Bia", "bia@hospital.com", "senhaForte123",
                Perfil.RECEPCIONISTA, null, null, null, null, 2));
        assertThat(naUpa.unidadeNome()).isEqualTo("UPA Norte");

        assertThatThrownBy(() -> service.criar(new UsuarioCreateRequest("Caio", "caio@hospital.com",
                "senhaForte123", Perfil.RECEPCIONISTA, null, null, null, null, 3)))
                .isInstanceOfSatisfying(DadosInvalidosException.class,
                        e -> assertThat(e.getErros()).containsKey("unidadeId"));
    }

    @Test
    void trocarEmailExigeNovaConfirmacao() {
        Usuario ana = new Usuario("Ana", Perfil.MEDICO, "ana@hospital.com", encoder.encode("senhaForte123"));
        ReflectionTestUtils.setField(ana, "id", 5);
        ana.setEmailVerificado(true);
        when(repository.findById(5)).thenReturn(Optional.of(ana));

        service.atualizar(5, edicaoMedico("Ana", "ana.souza@hospital.com"));

        assertThat(ana.isEmailVerificado()).isFalse();
        verify(conta).enviarConfirmacao(ana);
    }

    @Test
    void atualizarSemTrocarEmailMantemConfirmacao() {
        Usuario ana = new Usuario("Ana", Perfil.MEDICO, "ana@hospital.com", encoder.encode("senhaForte123"));
        ReflectionTestUtils.setField(ana, "id", 5);
        ana.setEmailVerificado(true);
        when(repository.findById(5)).thenReturn(Optional.of(ana));

        service.atualizar(5, edicaoMedico("Ana Souza", "ana@hospital.com"));

        assertThat(ana.isEmailVerificado()).isTrue();
        verify(conta, never()).enviarConfirmacao(any());
    }

    @Test
    void criarRejeitaEmailDuplicado() {
        when(repository.existsByEmail("ana@hospital.com")).thenReturn(true);
        var req = medico("Ana", "ana@hospital.com");

        assertThatThrownBy(() -> service.criar(req)).isInstanceOf(EmailJaCadastradoException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void medicoSemCrmUfEEspecialidadeEhRecusadoComErroPorCampo() {
        var req = new UsuarioCreateRequest("Ana", "ana@hospital.com", "senhaForte123", Perfil.MEDICO,
                " ", null, null, null, null);

        assertThatThrownBy(() -> service.criar(req))
                .isInstanceOfSatisfying(DadosInvalidosException.class, e -> assertThat(e.getErros())
                        .containsOnlyKeys("registroProfissional", "ufRegistro", "especialidade"));
        verify(repository, never()).save(any());
    }

    @Test
    void enfermeiroExigeCorenEUfMasNaoEspecialidade() {
        var ufErrada = new UsuarioCreateRequest("Bia", "bia@hospital.com", "senhaForte123", Perfil.ENFERMEIRO,
                "123456", "XX", null, null, null);
        assertThatThrownBy(() -> service.criar(ufErrada))
                .isInstanceOfSatisfying(DadosInvalidosException.class,
                        e -> assertThat(e.getErros()).containsOnlyKeys("ufRegistro"));

        UsuarioResponse ok = service.criar(new UsuarioCreateRequest("Bia", "bia@hospital.com", "senhaForte123",
                Perfil.ENFERMEIRO, "COREN 123.456-ENF", "ce", "  ", null, null));

        assertThat(ok.registroProfissional()).isEqualTo("123456-ENF");
        assertThat(ok.ufRegistro()).isEqualTo("CE");
        assertThat(ok.especialidade()).isNull();
    }

    @Test
    void outrosPerfisIgnoramOsDadosDeConselhoEGuardamOTelefone() {
        UsuarioResponse resp = service.criar(new UsuarioCreateRequest("Carla", "carla@hospital.com", "senhaForte123",
                Perfil.RECEPCIONISTA, "12345", "CE", "Cardiologia", " (85) 98888-0000 ", null));

        assertThat(resp.registroProfissional()).isNull();
        assertThat(resp.ufRegistro()).isNull();
        assertThat(resp.especialidade()).isNull();
        assertThat(resp.telefone()).isEqualTo("(85) 98888-0000");
        assertThat(resp.ativo()).isTrue();
    }

    @Test
    void registroRepetidoNoMesmoConselhoEUfEhRecusado() {
        when(repository.existsByPerfilAndUfRegistroAndRegistroProfissional(Perfil.MEDICO, "CE", "12345"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.criar(medico("Ana", "ana@hospital.com")))
                .isInstanceOf(RegistroJaCadastradoException.class)
                .hasMessageContaining("CRM-CE 12345");
        verify(repository, never()).save(any());
    }

    @Test
    void edicaoNaoAceitaRegistroDeOutroUsuario() {
        Usuario ana = new Usuario("Ana", Perfil.MEDICO, "ana@hospital.com", "hash");
        when(repository.findById(5)).thenReturn(Optional.of(ana));
        when(repository.existsByPerfilAndUfRegistroAndRegistroProfissionalAndIdNot(Perfil.MEDICO, "CE", "12345", 5))
                .thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(5, edicaoMedico("Ana", "ana@hospital.com")))
                .isInstanceOf(RegistroJaCadastradoException.class);
    }

    @Test
    void desativarEReativarConta() {
        Usuario ana = new Usuario("Ana", Perfil.MEDICO, "ana@hospital.com", "hash");
        when(repository.findById(5)).thenReturn(Optional.of(ana));

        assertThat(service.definirAtivo(5, false).ativo()).isFalse();
        assertThat(ana.isAtivo()).isFalse();
        assertThat(service.definirAtivo(5, true).ativo()).isTrue();
        verify(repository, never()).delete(any());
    }

    private static UsuarioCreateRequest medico(String nome, String email) {
        return new UsuarioCreateRequest(nome, email, "senhaForte123", Perfil.MEDICO,
                "12345", "CE", "Cardiologia", null, null);
    }

    private static UsuarioUpdateRequest edicaoMedico(String nome, String email) {
        return new UsuarioUpdateRequest(nome, email, null, Perfil.MEDICO, "12345", "CE", "Cardiologia", null, null);
    }

    @Test
    void buscarInexistenteLancaNaoEncontrado() {
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarPorId(99)).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
