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
import com.healthsys.triage.relatorio.Periodo;
import com.healthsys.triage.triagem.Profissional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Escala de plantão e presença da equipe.
 * - O administrador escala médicos e enfermeiros da própria unidade; ninguém fica em dois plantões ao mesmo tempo
 *   (o serviço explica o motivo e o banco garante com uma constraint de exclusão).
 * - Só o próprio profissional registra a entrada (de 60 minutos antes até o fim do plantão) e a saída.
 * - Passados 15 minutos sem entrada, o plantão vira AUSENTE e médicos e enfermagem são avisados.
 * Eventos PLANTAO_ATRIBUIDO e PROFISSIONAL_AUSENTE saem pela caixa de saída em "triagem.eventos".
 */
@Service
public class EscalaService {

    static final Duration ANTECEDENCIA_ENTRADA = Duration.ofMinutes(60);
    static final Duration TOLERANCIA_ATRASO = Duration.ofMinutes(15);
    static final Duration DURACAO_MAXIMA = Duration.ofHours(24);

    private static final DateTimeFormatter DIA_E_HORA = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm");

    private final PlantaoRepository repository;
    private final ProfissionalClient profissionais;
    private final RegistroDeEventos eventos;
    private final Clock relogio;

    @Autowired
    public EscalaService(PlantaoRepository repository, ProfissionalClient profissionais, RegistroDeEventos eventos) {
        this(repository, profissionais, eventos, Clock.systemDefaultZone());
    }

    /** Usado nos testes, para fixar o "agora". */
    EscalaService(PlantaoRepository repository, ProfissionalClient profissionais, RegistroDeEventos eventos,
                  Clock relogio) {
        this.repository = repository;
        this.profissionais = profissionais;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /**
     * Transação feita à mão onde há chamada a outro serviço: a chamada fica FORA da transação.
     * Nos testes (sem Spring) não há gerenciador, e o código roda sem transação.
     */
    private TransactionOperations transacao = TransactionOperations.withoutTransaction();

    @Autowired
    void usarGerenciadorDeTransacoes(PlatformTransactionManager gerenciador) {
        this.transacao = new TransactionTemplate(gerenciador);
    }

    public PlantaoResponse escalar(PlantaoRequest req, Profissional quem, String authorization) {
        LocalDateTime inicio = req.inicio().truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime fim = req.fim().truncatedTo(ChronoUnit.MINUTES);
        if (inicio.isBefore(agora().truncatedTo(ChronoUnit.MINUTES))) {
            throw new DadosInvalidosException("inicio", "Não é possível escalar um plantão que já começou.");
        }
        if (!fim.isAfter(inicio)) {
            throw new DadosInvalidosException("fim", "O fim do plantão precisa ser depois do início.");
        }
        if (Duration.between(inicio, fim).compareTo(DURACAO_MAXIMA) > 0) {
            throw new DadosInvalidosException("fim", "Um plantão dura no máximo 24 horas.");
        }
        // O auth-service só devolve profissionais ativos da unidade de quem pergunta.
        // Fora da transação: enquanto espera o auth-service, não segura conexão do banco.
        ProfissionalResumo profissional = profissionais.buscar(req.profissionalId(), authorization);
        return transacao.execute(status -> {
            repository.findByProfissionalIdAndInicioLessThanAndFimGreaterThan(profissional.id(), fim, inicio).stream()
                    .findFirst()
                    .ifPresent(outro -> {
                        throw new RegraNegocioException(profissional.nome() + " já está escalado(a) de "
                                + outro.getInicio().format(DIA_E_HORA) + " até " + outro.getFim().format(DIA_E_HORA)
                                + ".");
                    });
            Plantao plantao = repository.saveAndFlush(new Plantao(profissional.id(), profissional.nome(),
                    profissional.perfil(), req.setor(), inicio, fim, quem, agora()));
            registrarEvento("PLANTAO_ATRIBUIDO", plantao, quem);
            return PlantaoResponse.de(plantao);
        });
    }

    /** Escala para o calendário. Filtros opcionais por setor e profissional. */
    @Transactional(readOnly = true)
    public List<PlantaoResponse> listar(LocalDateTime de, LocalDateTime ate, Setor setor, Integer profissionalId,
                                        int unidadeId) {
        if (!ate.isAfter(de)) {
            throw new DadosInvalidosException("fim", "O fim do período precisa ser depois do início.");
        }
        if (Duration.between(de, ate).toDays() > 62) {
            throw new DadosInvalidosException("fim", "Consulte no máximo 62 dias por vez.");
        }
        return repository.findByUnidadeIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(unidadeId, ate, de).stream()
                .filter(p -> setor == null || p.getSetor() == setor)
                .filter(p -> profissionalId == null || p.getProfissionalId().equals(profissionalId))
                .map(PlantaoResponse::de)
                .toList();
    }

    /** Só plantão que ainda não teve presença nem falta: o que aconteceu fica no histórico. */
    @Transactional
    public void remover(Integer id, Profissional quem) {
        Plantao plantao = buscar(id, quem.unidadeId());
        if (plantao.getStatus() != StatusPlantao.PREVISTO) {
            throw new RegraNegocioException("Só é possível remover um plantão que ainda não começou.");
        }
        repository.delete(plantao);
    }

    @Transactional
    public PlantaoResponse registrarEntrada(Integer id, Profissional quem) {
        Plantao plantao = doProprio(id, quem);
        if (plantao.getStatus() == StatusPlantao.PRESENTE || plantao.getStatus() == StatusPlantao.CONCLUIDO) {
            throw new RegraNegocioException("A entrada deste plantão já foi registrada.");
        }
        LocalDateTime agora = agora();
        if (agora.isBefore(plantao.getInicio().minus(ANTECEDENCIA_ENTRADA))) {
            throw new RegraNegocioException("Cedo demais: a entrada abre 60 minutos antes do plantão de "
                    + plantao.getInicio().format(DIA_E_HORA) + ".");
        }
        if (!agora.isBefore(plantao.getFim())) {
            throw new RegraNegocioException("Este plantão já terminou.");
        }
        plantao.registrarEntrada(agora);
        return PlantaoResponse.de(repository.saveAndFlush(plantao));
    }

    @Transactional
    public PlantaoResponse registrarSaida(Integer id, Profissional quem) {
        Plantao plantao = doProprio(id, quem);
        if (plantao.getStatus() != StatusPlantao.PRESENTE) {
            throw new RegraNegocioException("Só é possível registrar a saída depois da entrada.");
        }
        plantao.registrarSaida(agora());
        return PlantaoResponse.de(repository.saveAndFlush(plantao));
    }

    /** Plantões previstos que passaram da tolerância sem entrada. */
    @Transactional(readOnly = true)
    public List<Integer> atrasados() {
        return repository.idsComInicioAntesDe(StatusPlantao.PREVISTO, agora().minus(TOLERANCIA_ATRASO));
    }

    /** Uma transação por plantão: um problema em um não impede os outros. */
    @Transactional
    public boolean marcarAusencia(Integer id) {
        Plantao plantao = repository.findById(id).orElse(null);
        // Confere de novo: a entrada pode ter sido registrada entre a busca e este momento.
        if (plantao == null || plantao.getStatus() != StatusPlantao.PREVISTO
                || !plantao.getInicio().isBefore(agora().minus(TOLERANCIA_ATRASO))) {
            return false;
        }
        plantao.marcarAusente();
        registrarEvento("PROFISSIONAL_AUSENTE", repository.saveAndFlush(plantao), null);
        return true;
    }

    /** Relatório de plantões e presença da equipe (datas inicial e final incluídas). */
    @Transactional(readOnly = true)
    public List<PresencaEquipeResponse> presencaDaEquipe(LocalDate de, LocalDate ate, int unidadeId) {
        Periodo periodo = Periodo.entre(de, ate);
        return repository
                .findByUnidadeIdAndInicioGreaterThanEqualAndInicioLessThan(unidadeId, periodo.de(), periodo.ate())
                .stream()
                .collect(Collectors.groupingBy(Plantao::getProfissionalId))
                .values().stream()
                .map(EscalaService::resumir)
                .sorted(Comparator.comparing(PresencaEquipeResponse::profissionalNome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static PresencaEquipeResponse resumir(List<Plantao> doProfissional) {
        long minutosEscalados = 0;
        long minutosCumpridos = 0;
        int atrasos = 0;
        int ausencias = 0;
        for (Plantao p : doProfissional) {
            minutosEscalados += Duration.between(p.getInicio(), p.getFim()).toMinutes();
            if (p.getEntradaEm() != null) {
                if (p.getEntradaEm().isAfter(p.getInicio().plus(TOLERANCIA_ATRASO))) {
                    atrasos++;
                }
                if (p.getSaidaEm() != null) {
                    // Conta o tempo dentro do horário escalado (chegar cedo ou esquecer de sair não infla).
                    LocalDateTime de = p.getEntradaEm().isAfter(p.getInicio()) ? p.getEntradaEm() : p.getInicio();
                    LocalDateTime ate = p.getSaidaEm().isBefore(p.getFim()) ? p.getSaidaEm() : p.getFim();
                    minutosCumpridos += Math.max(0, Duration.between(de, ate).toMinutes());
                }
            }
            if (p.getStatus() == StatusPlantao.AUSENTE) {
                ausencias++;
            }
        }
        Plantao ultimo = doProfissional.stream().max(Comparator.comparing(Plantao::getInicio)).orElseThrow();
        return new PresencaEquipeResponse(ultimo.getProfissionalId(), ultimo.getProfissionalNome(), ultimo.getPerfil(),
                doProfissional.size(), horas(minutosEscalados), horas(minutosCumpridos), atrasos, ausencias);
    }

    private static double horas(long minutos) {
        return Math.round(minutos / 6.0) / 10.0;
    }

    private Plantao doProprio(Integer id, Profissional quem) {
        Plantao plantao = buscar(id, quem.unidadeId());
        if (quem.id() == null || !quem.id().equals(plantao.getProfissionalId())) {
            throw new AcaoNaoPermitidaException("Só o próprio profissional registra a presença no plantão.");
        }
        return plantao;
    }

    private Plantao buscar(Integer id, int unidadeId) {
        return repository.findById(id)
                .filter(p -> p.getUnidadeId() == unidadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Plantão " + id + " não encontrado"));
    }

    private void registrarEvento(String tipo, Plantao p, Profissional quem) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("unidadeId", p.getUnidadeId());
        dados.put("plantaoId", p.getId());
        dados.put("profissionalId", p.getProfissionalId());
        dados.put("profissionalNome", p.getProfissionalNome());
        dados.put("setor", p.getSetor().name());
        dados.put("inicio", p.getInicio().toString());
        dados.put("fim", p.getFim().toString());
        eventos.registrar(tipo, null, null, quem, dados);
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }
}
