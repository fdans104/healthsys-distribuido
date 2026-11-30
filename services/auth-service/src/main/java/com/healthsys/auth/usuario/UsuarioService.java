package com.healthsys.auth.usuario;

import com.healthsys.auth.exception.DadosInvalidosException;
import com.healthsys.auth.unidade.Unidade;
import com.healthsys.auth.unidade.UnidadeRepository;
import java.util.Map;
import com.healthsys.auth.conta.ContaService;
import com.healthsys.auth.exception.EmailJaCadastradoException;
import com.healthsys.auth.exception.RecursoNaoEncontradoException;
import com.healthsys.auth.exception.RegistroJaCadastradoException;
import com.healthsys.auth.usuario.dto.UsuarioCreateRequest;
import com.healthsys.auth.usuario.dto.UsuarioResponse;
import com.healthsys.auth.usuario.dto.UsuarioUpdateRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/** Regras de negócio do cadastro de usuários. */
@Service
public class UsuarioService {

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final ContaService conta;

    private final UnidadeRepository unidades;

    public UsuarioService(UsuarioRepository repository, PasswordEncoder passwordEncoder, ContaService conta,
                          UnidadeRepository unidades) {
        this.unidades = unidades;
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.conta = conta;
    }

    @Transactional
    public UsuarioResponse criar(UsuarioCreateRequest req) {
        String email = normalizarEmail(req.email());
        if (repository.existsByEmail(email)) {
            throw new EmailJaCadastradoException(email);
        }
        DadosProfissionais profissional = DadosProfissionais.para(
                req.perfil(), req.registroProfissional(), req.ufRegistro(), req.especialidade());
        if (profissional.registro() != null && repository.existsByPerfilAndUfRegistroAndRegistroProfissional(
                req.perfil(), profissional.uf(), profissional.registro())) {
            throw new RegistroJaCadastradoException(req.perfil().conselho(), profissional.registro(), profissional.uf());
        }
        Usuario usuario = new Usuario(
                req.nome().trim(),
                req.perfil(),
                email,
                passwordEncoder.encode(req.senha())
        );
        usuario.definirDadosProfissionais(profissional);
        usuario.setTelefone(textoOuNulo(req.telefone()));
        usuario.definirUnidade(unidadeAtiva(req.unidadeId() == null ? Unidade.PADRAO : req.unidadeId()));
        Usuario salvo = repository.save(usuario);
        // A conta nasce pendente: a pessoa recebe um link e só entra depois de confirmar o e-mail.
        conta.enviarConfirmacao(salvo);
        return UsuarioResponse.de(salvo);
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {
        return repository.findAll().stream().map(UsuarioResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponse buscarPorId(Integer id) {
        return UsuarioResponse.de(buscarEntidade(id));
    }

    @Transactional
    public UsuarioResponse atualizar(Integer id, UsuarioUpdateRequest req) {
        Usuario usuario = buscarEntidade(id);
        String email = normalizarEmail(req.email());

        // Só é conflito se o e-mail pertencer a OUTRO usuário.
        if (!email.equals(usuario.getEmail()) && repository.existsByEmail(email)) {
            throw new EmailJaCadastradoException(email);
        }

        DadosProfissionais profissional = DadosProfissionais.para(
                req.perfil(), req.registroProfissional(), req.ufRegistro(), req.especialidade());
        if (profissional.registro() != null && repository.existsByPerfilAndUfRegistroAndRegistroProfissionalAndIdNot(
                req.perfil(), profissional.uf(), profissional.registro(), id)) {
            throw new RegistroJaCadastradoException(req.perfil().conselho(), profissional.registro(), profissional.uf());
        }

        boolean trocouEmail = !email.equals(usuario.getEmail());
        // A mudança de unidade passa a valer no próximo login (a unidade vai dentro do token).
        if (req.unidadeId() != null && !req.unidadeId().equals(usuario.getUnidadeId())) {
            usuario.definirUnidade(unidadeAtiva(req.unidadeId()));
        }

        usuario.setNome(req.nome().trim());
        usuario.setEmail(email);
        usuario.setPerfil(req.perfil());
        usuario.definirDadosProfissionais(profissional);
        usuario.setTelefone(textoOuNulo(req.telefone()));
        if (req.senha() != null) {
            usuario.setSenhaHash(passwordEncoder.encode(req.senha()));
        }
        if (trocouEmail) {
            // E-mail novo precisa ser confirmado de novo, como no cadastro.
            usuario.setEmailVerificado(false);
            conta.enviarConfirmacao(usuario);
        }
        // Sem chamar save(): a entidade está "gerenciada" pelo JPA dentro da
        // transação, e as alterações são gravadas automaticamente no commit.
        return UsuarioResponse.de(usuario);
    }

    /** Desativa (ou reativa) a conta, preservando quem assinou os registros antigos. */
    @Transactional
    public UsuarioResponse definirAtivo(Integer id, boolean ativo) {
        Usuario usuario = buscarEntidade(id);
        if (ativo) {
            unidadeAtiva(usuario.getUnidadeId()); // não reativa alguém em uma unidade desativada
        }
        usuario.setAtivo(ativo);
        return UsuarioResponse.de(usuario);
    }

    @Transactional
    public void remover(Integer id) {
        repository.delete(buscarEntidade(id));
    }

    private Usuario buscarEntidade(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário " + id + " não encontrado"));
    }

    private Unidade unidadeAtiva(Integer unidadeId) {
        return unidades.findById(unidadeId)
                .filter(Unidade::isAtivo)
                .orElseThrow(() -> new DadosInvalidosException(Map.of("unidadeId", "unidade inexistente ou desativada")));
    }

    private static String textoOuNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
