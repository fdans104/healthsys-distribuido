package com.healthsys.patient.paciente;

import com.healthsys.patient.anexo.AnexoService;
import com.healthsys.patient.clinico.ClinicoService;
import com.healthsys.patient.clinico.Profissional;
import com.healthsys.patient.config.CacheConfig;
import com.healthsys.patient.eventos.RegistroDeEventos;
import com.healthsys.patient.exception.ConflitoEdicaoException;
import com.healthsys.patient.exception.CpfJaCadastradoException;
import com.healthsys.patient.exception.PacienteComRegistrosClinicosException;
import com.healthsys.patient.exception.RecursoNaoEncontradoException;
import com.healthsys.patient.paciente.dto.PacienteRequest;
import com.healthsys.patient.paciente.dto.PaginaResponse;
import com.healthsys.patient.paciente.dto.PacienteResponse;
import com.healthsys.patient.seguranca.CifraDeCpf;
import com.healthsys.patient.validacao.CpfUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Regras de negócio do cadastro de pacientes.
 * Cada mudança no cadastro gera um evento (PACIENTE_CRIADO, PACIENTE_ATUALIZADO, PACIENTE_REMOVIDO),
 * gravado na mesma transação e enviado depois ao Kafka (tópico "paciente.eventos").
 */
@Service
public class PacienteService {

    /** Busca composta só por dígitos e pontuação de CPF é tratada como busca por CPF. */
    private static final Pattern PARECE_CPF = Pattern.compile("[\\d.\\-\\s]+");

    static final int TAMANHO_MAXIMO = 100;
    private static final int TAMANHO_DO_LOTE = 500;
    private static final Set<String> ORDENAVEIS = Set.of("id", "nome", "dataNascimento", "criadoEm");

    private final PacienteRepository repository;
    private final ClinicoService clinico;

    private final AnexoService anexos;
    private final RegistroDeEventos eventos;
    private final CifraDeCpf cifraDeCpf;

    public PacienteService(PacienteRepository repository, ClinicoService clinico, AnexoService anexos,
                           RegistroDeEventos eventos, CifraDeCpf cifraDeCpf) {
        this.repository = repository;
        this.clinico = clinico;
        this.anexos = anexos;
        this.eventos = eventos;
        this.cifraDeCpf = cifraDeCpf;
    }

    @Transactional
    public PacienteResponse criar(PacienteRequest req, Profissional quem) {
        String cpf = CpfUtils.somenteDigitos(req.cpf());
        String indice = cifraDeCpf.indice(cpf);
        if (repository.existsByCpfIndice(indice)) {
            throw new CpfJaCadastradoException();
        }
        Paciente paciente = new Paciente(
                req.nome().trim(),
                cpf,
                indice,
                req.dataNascimento(),
                req.sexo(),
                textoOuNulo(req.telefone()),
                emailOuNulo(req.email()),
                textoOuNulo(req.endereco())
        );
        Paciente salvo = repository.save(paciente);
        publicar("PACIENTE_CRIADO", salvo, quem);
        return PacienteResponse.de(salvo);
    }

    /** Sem busca: todos, paginados. Com busca: por trecho do nome ou pelo CPF completo. */
    @Transactional(readOnly = true)
    public PaginaResponse<PacienteResponse> listar(String busca, Pageable pageable) {
        return PaginaResponse.de(buscarPagina(busca, paginaSegura(pageable)), PacienteResponse::de);
    }

    /** Um lote da exportação CSV: mesma busca da lista, em blocos maiores e sempre em ordem alfabética. */
    @Transactional(readOnly = true)
    public PaginaResponse<PacienteResponse> loteParaExportacao(String busca, int pagina) {
        Pageable lote = PageRequest.of(pagina, TAMANHO_DO_LOTE, Sort.by("nome", "id"));
        return PaginaResponse.de(buscarPagina(busca, lote), PacienteResponse::de);
    }

    private Page<Paciente> buscarPagina(String busca, Pageable pageable) {
        if (busca == null || busca.isBlank()) {
            return repository.findAll(pageable);
        }
        String termo = busca.trim();
        String digitos = CpfUtils.somenteDigitos(termo);
        if (!PARECE_CPF.matcher(termo).matches() || digitos.isEmpty()) {
            return repository.findByNomeContainingIgnoreCase(termo, pageable);
        }
        // O CPF é cifrado no banco (LGPD): só dá para achar pelo CPF completo, via índice.
        // Um pedaço de CPF não encontra ninguém (e não revela quais CPFs começam com aqueles dígitos).
        return digitos.length() == 11
                ? repository.findByCpfIndice(cifraDeCpf.indice(digitos), pageable)
                : new PageImpl<>(List.of(), pageable, 0);
    }

    /**
     * Protege o serviço do que vem na URL: no máximo 100 por página e ordenação só pelos campos previstos.
     * O id entra como desempate, para um paciente não se repetir (nem sumir) entre duas páginas.
     */
    private static Pageable paginaSegura(Pageable pedido) {
        List<Sort.Order> ordens = new ArrayList<>(pedido.getSort().stream()
                .filter(o -> ORDENAVEIS.contains(o.getProperty()))
                .toList());
        if (ordens.isEmpty()) {
            ordens.add(Sort.Order.asc("nome"));
        }
        if (ordens.stream().noneMatch(o -> o.getProperty().equals("id"))) {
            ordens.add(Sort.Order.asc("id"));
        }
        return PageRequest.of(pedido.getPageNumber(), Math.min(pedido.getPageSize(), TAMANHO_MAXIMO), Sort.by(ordens));
    }

    /**
     * Cache distribuído (Redis): os outros serviços consultam o paciente a cada registro clínico.
     * A 1ª leitura vem do PostgreSQL e as próximas do Redis, até alguém editar (ou passarem 10 minutos).
     */
    @Cacheable(cacheNames = CacheConfig.PACIENTES, key = "#p0")
    @Transactional(readOnly = true)
    public PacienteResponse buscarPorId(Integer id) {
        return PacienteResponse.de(buscarEntidade(id));
    }

    /** Ao editar, a cópia do cache é descartada (depois que a transação confirma). */
    @CacheEvict(cacheNames = CacheConfig.PACIENTES, key = "#p0")
    @Transactional
    public PacienteResponse atualizar(Integer id, PacienteRequest req, Profissional quem) {
        Paciente paciente = buscarEntidade(id);

        // RN54: só aceita a alteração de quem estava vendo a versão mais recente do registro.
        // Se outra pessoa salvou antes, o número de edição já subiu e não bate com o que a tela enviou.
        if (req.versao() == null || !req.versao().equals(paciente.getVersao())) {
            throw new ConflitoEdicaoException();
        }

        String cpf = CpfUtils.somenteDigitos(req.cpf());
        String indice = cifraDeCpf.indice(cpf);
        if (repository.existsByCpfIndiceAndIdNot(indice, id)) {
            throw new CpfJaCadastradoException();
        }

        paciente.setNome(req.nome().trim());
        paciente.setCpf(cpf, indice);
        paciente.setDataNascimento(req.dataNascimento());
        paciente.setSexo(req.sexo());
        paciente.setTelefone(textoOuNulo(req.telefone()));
        paciente.setEmail(emailOuNulo(req.email()));
        paciente.setEndereco(textoOuNulo(req.endereco()));
        // saveAndFlush dispara o @PreUpdate agora, para a resposta já sair com "atualizadoEm".
        Paciente salvo = repository.saveAndFlush(paciente);
        publicar("PACIENTE_ATUALIZADO", salvo, quem);
        return PacienteResponse.de(salvo);
    }

    /**
     * Só exclui um cadastro feito por engano: paciente com prontuário (registros clínicos ou laudos anexados)
     * não pode ser apagado.
     */
    @CacheEvict(cacheNames = CacheConfig.PACIENTES, key = "#p0")
    @Transactional
    public void remover(Integer id, Profissional quem) {
        Paciente paciente = buscarEntidade(id);
        if (clinico.possuiRegistrosClinicos(id) || anexos.possuiLaudo(id)) {
            throw new PacienteComRegistrosClinicosException();
        }
        // As linhas dos anexos saem junto (ON DELETE CASCADE); os arquivos, só se a exclusão for confirmada.
        anexos.apagarArquivosAoConfirmarExclusao(id);
        repository.delete(paciente);
        publicar("PACIENTE_REMOVIDO", paciente, quem);
    }

    /** LGPD (minimização): o evento leva só o necessário. Sem CPF, telefone, e-mail ou endereço. */
    private void publicar(String tipo, Paciente paciente, Profissional quem) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("id", paciente.getId());
        dados.put("nome", paciente.getNome());
        dados.put("dataNascimento",
                paciente.getDataNascimento() == null ? null : paciente.getDataNascimento().toString());
        dados.put("sexo", paciente.getSexo() == null ? null : paciente.getSexo().name());
        eventos.registrar(tipo, paciente.getId(), paciente.getNome(), quem, dados);
    }

    private Paciente buscarEntidade(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente " + id + " não encontrado"));
    }

    private static String textoOuNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static String emailOuNulo(String valor) {
        String email = textoOuNulo(valor);
        return email == null ? null : email.toLowerCase(Locale.ROOT);
    }
}