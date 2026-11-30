package com.healthsys.auth.profissional;

import com.healthsys.auth.exception.RecursoNaoEncontradoException;
import com.healthsys.auth.usuario.DadosProfissionais;
import com.healthsys.auth.usuario.Perfil;
import com.healthsys.auth.usuario.Usuario;
import com.healthsys.auth.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProfissionalServiceTest {

    private final UsuarioRepository repository = mock(UsuarioRepository.class);
    private final ProfissionalService service = new ProfissionalService(repository);

    private static Usuario medico(int id, String nome, String especialidade) {
        Usuario u = new Usuario(nome, Perfil.MEDICO, nome + "@hospital.com", "hash");
        u.definirDadosProfissionais(DadosProfissionais.para(Perfil.MEDICO, "12345", "CE", especialidade));
        u.setTelefone("(85) 90000-0000");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    @Test
    void listaComRegistroFormatadoEFiltraPorEspecialidade() {
        when(repository.findByAtivoTrueAndPerfilInOrderByNomeAsc(EnumSet.of(Perfil.MEDICO)))
                .thenReturn(List.of(medico(1, "Ana", "Cardiologia"), medico(2, "Bruno", "Pediatria")));

        List<ProfissionalResponse> lista = service.listar(Perfil.MEDICO, "cardiologia");

        assertThat(lista).containsExactly(
                new ProfissionalResponse(1, "Ana", Perfil.MEDICO, "CRM-CE 12345", "Cardiologia"));
    }

    @Test
    void recepcaoEAdminNaoSaoProfissionais() {
        assertThat(service.listar(Perfil.ADMIN, null)).isEmpty();
        verifyNoInteractions(repository);
    }

    @Test
    void profissionalDesativadoNaoEhEncontrado() {
        Usuario inativo = medico(3, "Caio", "Pediatria");
        inativo.setAtivo(false);
        when(repository.findById(3)).thenReturn(Optional.of(inativo));

        assertThatThrownBy(() -> service.buscar(3)).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
