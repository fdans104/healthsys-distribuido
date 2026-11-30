package com.healthsys.auth.unidade;

import com.healthsys.auth.exception.OperacaoNaoPermitidaException;
import com.healthsys.auth.unidade.dto.UnidadeRequest;
import com.healthsys.auth.unidade.dto.UnidadeResponse;
import com.healthsys.auth.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnidadeServiceTest {

    private final UnidadeRepository repository = mock(UnidadeRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final UnidadeService service = new UnidadeService(repository, usuarios);

    @BeforeEach
    void setUp() {
        when(repository.save(any(Unidade.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Unidade naBase(int id) {
        Unidade u = new Unidade("Unidade " + id, TipoUnidade.UPA, "Fortaleza");
        ReflectionTestUtils.setField(u, "id", id);
        when(repository.findById(id)).thenReturn(Optional.of(u));
        return u;
    }

    private static UnidadeRequest pedido(String nome, Boolean ativo) {
        return new UnidadeRequest(nome, TipoUnidade.UPA, " ", ativo);
    }

    @Test
    void criaAtivaPadronizandoONome() {
        UnidadeResponse r = service.criar(pedido("  UPA   Sul ", null));

        assertThat(r.nome()).isEqualTo("UPA Sul");
        assertThat(r.cidade()).isNull();
        assertThat(r.ativo()).isTrue();
    }

    @Test
    void nomeNaoSeRepete() {
        when(repository.existsByNomeIgnoreCase("UPA Norte")).thenReturn(true);

        assertThatThrownBy(() -> service.criar(pedido("UPA Norte", null)))
                .isInstanceOf(OperacaoNaoPermitidaException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void unidadePadraoNaoEDesativadaNemExcluida() {
        naBase(1);

        assertThatThrownBy(() -> service.atualizar(1, pedido("Hospital Central", false)))
                .isInstanceOf(OperacaoNaoPermitidaException.class);
        assertThatThrownBy(() -> service.remover(1)).isInstanceOf(OperacaoNaoPermitidaException.class);
    }

    @Test
    void unidadeComUsuariosNaoEDesativadaNemExcluida() {
        Unidade upa = naBase(2);
        when(usuarios.existsByUnidadeIdAndAtivoTrue(2)).thenReturn(true);
        when(usuarios.existsByUnidadeId(2)).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(2, pedido("UPA Norte", false)))
                .isInstanceOf(OperacaoNaoPermitidaException.class);
        assertThatThrownBy(() -> service.remover(2)).isInstanceOf(OperacaoNaoPermitidaException.class);
        assertThat(upa.isAtivo()).isTrue();
        verify(repository, never()).delete(any());
    }
}
