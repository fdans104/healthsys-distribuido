package com.healthsys.auth.unidade;

import com.healthsys.auth.exception.OperacaoNaoPermitidaException;
import com.healthsys.auth.exception.RecursoNaoEncontradoException;
import com.healthsys.auth.unidade.dto.UnidadeRequest;
import com.healthsys.auth.unidade.dto.UnidadeResponse;
import com.healthsys.auth.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Cadastro das unidades da rede.
 * - O nome não se repete.
 * - A unidade padrão não pode ser desativada nem excluída (é a dos dados antigos).
 * - Unidade com usuários ativos não é desativada; com qualquer usuário, não é excluída. Os outros serviços
 *   guardam o número da unidade nos registros, por isso desativar é o caminho normal.
 */
@Service
public class UnidadeService {

    private final UnidadeRepository repository;
    private final UsuarioRepository usuarios;

    public UnidadeService(UnidadeRepository repository, UsuarioRepository usuarios) {
        this.repository = repository;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<UnidadeResponse> listar() {
        return repository.findAllByOrderByIdAsc().stream().map(UnidadeResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public UnidadeResponse buscar(Integer id) {
        return UnidadeResponse.de(buscarEntidade(id));
    }

    @Transactional
    public UnidadeResponse criar(UnidadeRequest req) {
        String nome = nomeLimpo(req.nome());
        if (repository.existsByNomeIgnoreCase(nome)) {
            throw new OperacaoNaoPermitidaException("Já existe uma unidade chamada " + nome + ".");
        }
        Unidade unidade = new Unidade(nome, req.tipo(), textoOuNulo(req.cidade()));
        unidade.alterar(nome, req.tipo(), textoOuNulo(req.cidade()), req.ativo() == null || req.ativo());
        return UnidadeResponse.de(repository.save(unidade));
    }

    @Transactional
    public UnidadeResponse atualizar(Integer id, UnidadeRequest req) {
        Unidade unidade = buscarEntidade(id);
        String nome = nomeLimpo(req.nome());
        if (repository.existsByNomeIgnoreCaseAndIdNot(nome, id)) {
            throw new OperacaoNaoPermitidaException("Já existe uma unidade chamada " + nome + ".");
        }
        boolean ativo = req.ativo() == null || req.ativo();
        if (!ativo && unidade.isAtivo()) {
            if (id == Unidade.PADRAO) {
                throw new OperacaoNaoPermitidaException("A unidade padrão não pode ser desativada.");
            }
            if (usuarios.existsByUnidadeIdAndAtivoTrue(id)) {
                throw new OperacaoNaoPermitidaException(
                        "Há usuários ativos nesta unidade. Mude-os de unidade ou desative-os antes.");
            }
        }
        unidade.alterar(nome, req.tipo(), textoOuNulo(req.cidade()), ativo);
        return UnidadeResponse.de(unidade);
    }

    @Transactional
    public void remover(Integer id) {
        Unidade unidade = buscarEntidade(id);
        if (id == Unidade.PADRAO) {
            throw new OperacaoNaoPermitidaException("A unidade padrão não pode ser excluída.");
        }
        if (usuarios.existsByUnidadeId(id)) {
            throw new OperacaoNaoPermitidaException("Há usuários nesta unidade. Desative a unidade em vez de excluir.");
        }
        repository.delete(unidade);
    }

    private Unidade buscarEntidade(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Unidade " + id + " não encontrada"));
    }

    private static String nomeLimpo(String nome) {
        return nome.trim().replaceAll("\\s+", " ");
    }

    private static String textoOuNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
