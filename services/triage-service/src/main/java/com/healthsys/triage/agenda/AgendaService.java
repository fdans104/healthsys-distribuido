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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Agenda de consultas.
 * - Médico, sala e paciente não podem estar em dois lugares ao mesmo tempo: o serviço responde 409 dizendo
 *   o motivo, e o banco garante a regra (constraints de exclusão) mesmo com duas marcações simultâneas.
 * - Não se marca consulta no passado; a duração padrão é de 30 minutos.
 * - Check-in (presença): de 60 minutos antes até 15 minutos depois do horário, com o código do comprovante.
 * - Passada a tolerância sem check-in, a consulta vira FALTOU (ver MarcadorDeFaltas).
 * Eventos CONSULTA_AGENDADA, PACIENTE_CHECKIN e PACIENTE_FALTOU saem pela caixa de saída em "triagem.eventos".
 */
@Service
public class AgendaService {

    static final int DURACAO_PADRAO_MINUTOS = 30;
    static final Duration ANTECEDENCIA_CHECKIN = Duration.ofMinutes(60);
    static final Duration TOLERANCIA_ATRASO = Duration.ofMinutes(15);

    /** Sem I, O, 0 e 1, que se confundem quando o código é digitado a partir do papel. */
    private static final String LETRAS_DO_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Pattern SALA = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}_-]*");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA_E_HORA = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm");
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final AgendamentoRepository repository;
    private final PacienteClient pacientes;
    private final ProfissionalClient profissionais;
    private final RegistroDeEventos eventos;
    private final Clock relogio;

    @Autowired
    public AgendaService(AgendamentoRepository repository, PacienteClient pacientes, ProfissionalClient profissionais,
                         RegistroDeEventos eventos) {
        this(repository, pacientes, profissionais, eventos, Clock.systemDefaultZone());
    }

    /** Usado nos testes, para fixar o "agora". */
    AgendaService(AgendamentoRepository repository, PacienteClient pacientes, ProfissionalClient profissionais,
                  RegistroDeEventos eventos, Clock relogio) {
        this.repository = repository;
        this.pacientes = pacientes;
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

    public AgendamentoResponse agendar(AgendamentoRequest req, Profissional quem, String authorization) {
        LocalDateTime inicio = req.inicio().truncatedTo(ChronoUnit.MINUTES);
        if (inicio.isBefore(agora().truncatedTo(ChronoUnit.MINUTES))) {
            throw new DadosInvalidosException("inicio", "Não é possível marcar consulta em um horário que já passou.");
        }
        int duracao = req.duracaoMinutos() == null ? DURACAO_PADRAO_MINUTOS : req.duracaoMinutos();
        LocalDateTime fim = inicio.plusMinutes(duracao);
        String sala = normalizarSala(req.sala());

        // Fora da transação: enquanto espera os outros serviços, não segura conexão do banco.
        PacienteResumo paciente = pacientes.buscar(req.pacienteId(), authorization);
        ProfissionalResumo medico = profissionais.buscar(req.medicoId(), authorization);
        if (!"MEDICO".equals(medico.perfil())) {
            throw new DadosInvalidosException("medicoId", "A consulta precisa ser marcada com um médico.");
        }
        return transacao.execute(status -> {
            recusarConflito(quem.unidadeId(), medico, sala, paciente, inicio, fim);
            // saveAndFlush: se outra marcação passou na frente, a constraint do banco recusa já aqui.
            Agendamento consulta = repository.saveAndFlush(new Agendamento(paciente.id(), paciente.nome(), medico.id(),
                    medico.nome(), medico.especialidade(), sala, inicio, fim, novoCodigo(), quem, agora()));
            registrarEvento("CONSULTA_AGENDADA", consulta, quem);
            return AgendamentoResponse.de(consulta);
        });
    }

    /** Calendário. O médico vê só as próprias consultas, sem o código de check-in. */
    @Transactional(readOnly = true)
    public List<AgendamentoResponse> listar(LocalDateTime de, LocalDateTime ate, Integer medicoId, Profissional quem) {
        if (!ate.isAfter(de)) {
            throw new DadosInvalidosException("fim", "O fim do período precisa ser depois do início.");
        }
        if (Duration.between(de, ate).toDays() > 62) {
            throw new DadosInvalidosException("fim", "Consulte no máximo 62 dias por vez.");
        }
        boolean medico = "MEDICO".equals(quem.perfil());
        if (medico && quem.id() == null) {
            return List.of();
        }
        Integer filtro = medico ? quem.id() : medicoId;
        List<Agendamento> consultas = filtro == null
                ? repository.findByUnidadeIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(
                        quem.unidadeId(), ate, de)
                : repository.findByUnidadeIdAndMedicoIdAndInicioLessThanAndFimGreaterThanOrderByInicioAsc(
                        quem.unidadeId(), filtro, ate, de);
        return consultas.stream()
                .map(AgendamentoResponse::de)
                .map(c -> medico ? c.semCodigo() : c)
                .toList();
    }

    /** Presença do paciente: a recepção digita o código ou lê o QR do comprovante. */
    @Transactional
    public AgendamentoResponse fazerCheckin(String codigo, Profissional quem) {
        String limpo = codigo.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        Agendamento consulta = repository.findByCodigoCheckin(limpo)
                .filter(c -> c.getUnidadeId() == quem.unidadeId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Nenhuma consulta com este código nesta unidade."));
        String paciente = consulta.getPacienteNome();
        String horario = consulta.getInicio().format(DIA_E_HORA);
        switch (consulta.getStatus()) {
            case PRESENTE, CONCLUIDO -> throw new RegraNegocioException(
                    "O check-in de " + paciente + " (" + horario + ") já foi feito.");
            case CANCELADO -> throw new RegraNegocioException(
                    "A consulta de " + paciente + " em " + horario + " foi cancelada.");
            case FALTOU -> throw new RegraNegocioException(
                    "A consulta de " + paciente + " em " + horario + " já foi encerrada como falta. Marque um novo horário.");
            case AGENDADO -> {
                // segue para a conferência do horário
            }
        }
        LocalDateTime agora = agora();
        if (agora.isBefore(consulta.getInicio().minus(ANTECEDENCIA_CHECKIN))) {
            throw new RegraNegocioException("Cedo demais: a consulta de " + paciente + " é em " + horario
                    + " e o check-in abre 60 minutos antes.");
        }
        if (agora.isAfter(consulta.getInicio().plus(TOLERANCIA_ATRASO))) {
            throw new RegraNegocioException("Tolerância encerrada: a consulta de " + paciente + " era em " + horario
                    + " e o check-in vai até 15 minutos depois. Marque um novo horário.");
        }
        consulta.registrarChegada(quem, agora);
        Agendamento salva = repository.saveAndFlush(consulta);
        registrarEvento("PACIENTE_CHECKIN", salva, quem);
        return AgendamentoResponse.de(salva);
    }

    @Transactional
    public AgendamentoResponse cancelar(Integer id, CancelamentoRequest req, Profissional quem) {
        Agendamento consulta = buscar(id, quem.unidadeId());
        exigirVersaoAtual(consulta, req.versao());
        if (consulta.getStatus() != StatusAgendamento.AGENDADO && consulta.getStatus() != StatusAgendamento.PRESENTE) {
            throw new RegraNegocioException("Só é possível cancelar uma consulta agendada ou com o paciente presente.");
        }
        consulta.cancelar(req.motivo().trim(), quem, agora());
        return AgendamentoResponse.de(repository.saveAndFlush(consulta));
    }

    /** O médico encerra a própria consulta depois de atender quem fez check-in. */
    @Transactional
    public AgendamentoResponse concluir(Integer id, Long versao, Profissional quem) {
        Agendamento consulta = buscar(id, quem.unidadeId());
        if (quem.id() == null || !quem.id().equals(consulta.getMedicoId())) {
            throw new AcaoNaoPermitidaException("Só o médico da consulta pode concluí-la.");
        }
        exigirVersaoAtual(consulta, versao);
        if (consulta.getStatus() != StatusAgendamento.PRESENTE) {
            throw new RegraNegocioException("Só é possível concluir uma consulta depois do check-in do paciente.");
        }
        consulta.concluir(quem, agora());
        return AgendamentoResponse.de(repository.saveAndFlush(consulta)).semCodigo();
    }

    /** Consultas agendadas cujo paciente não chegou dentro da tolerância. */
    @Transactional(readOnly = true)
    public List<Integer> atrasadas() {
        return repository.idsComInicioAntesDe(StatusAgendamento.AGENDADO, agora().minus(TOLERANCIA_ATRASO));
    }

    /** Uma transação por consulta: um problema em uma não impede as outras. */
    @Transactional
    public boolean marcarFalta(Integer id) {
        Agendamento consulta = buscar(id);
        LocalDateTime agora = agora();
        // Confere de novo: o paciente pode ter feito check-in entre a busca e este momento.
        if (consulta.getStatus() != StatusAgendamento.AGENDADO
                || !consulta.getInicio().isBefore(agora.minus(TOLERANCIA_ATRASO))) {
            return false;
        }
        consulta.marcarFalta(agora);
        registrarEvento("PACIENTE_FALTOU", repository.saveAndFlush(consulta), null);
        return true;
    }

    /** Comparecimento por médico na unidade, com as datas inicial e final incluídas. */
    @Transactional(readOnly = true)
    public List<ComparecimentoResponse> comparecimento(LocalDate de, LocalDate ate, int unidadeId) {
        if (ate.isBefore(de)) {
            throw new DadosInvalidosException("fim", "A data final precisa ser igual ou posterior à inicial.");
        }
        if (ChronoUnit.DAYS.between(de, ate) > 366) {
            throw new DadosInvalidosException("fim", "Consulte no máximo um ano por vez.");
        }
        return repository
                .findByUnidadeIdAndInicioGreaterThanEqualAndInicioLessThan(unidadeId, de.atStartOfDay(),
                        ate.plusDays(1).atStartOfDay())
                .stream()
                .collect(Collectors.groupingBy(Agendamento::getMedicoId))
                .values().stream()
                .map(AgendaService::resumir)
                .sorted(Comparator.comparing(ComparecimentoResponse::medicoNome, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static ComparecimentoResponse resumir(List<Agendamento> doMedico) {
        int presentes = contar(doMedico, StatusAgendamento.PRESENTE) + contar(doMedico, StatusAgendamento.CONCLUIDO);
        int faltas = contar(doMedico, StatusAgendamento.FALTOU);
        int canceladas = contar(doMedico, StatusAgendamento.CANCELADO);
        int comResultado = presentes + faltas;
        double absenteismo = comResultado == 0 ? 0 : Math.round(faltas * 1000.0 / comResultado) / 10.0;
        Agendamento maisRecente = doMedico.stream().max(Comparator.comparing(Agendamento::getInicio)).orElseThrow();
        return new ComparecimentoResponse(maisRecente.getMedicoId(), maisRecente.getMedicoNome(),
                maisRecente.getEspecialidade(), doMedico.size() - canceladas, presentes, faltas, canceladas,
                absenteismo);
    }

    private static int contar(List<Agendamento> consultas, StatusAgendamento status) {
        return (int) consultas.stream().filter(c -> c.getStatus() == status).count();
    }

    private void recusarConflito(int unidadeId, ProfissionalResumo medico, String sala, PacienteResumo paciente,
                                 LocalDateTime inicio, LocalDateTime fim) {
        List<Agendamento> conflitos = repository.conflitos(unidadeId, medico.id(), sala, paciente.id(), inicio, fim,
                StatusAgendamento.OCUPAM_HORARIO);
        if (conflitos.isEmpty()) {
            return;
        }
        // Mostra o motivo mais útil primeiro: o médico, depois a sala, depois o paciente.
        for (Agendamento c : conflitos) {
            if (c.getMedicoId().equals(medico.id())) {
                throw new RegraNegocioException(medico.nome() + " já tem consulta " + intervalo(c) + ".");
            }
        }
        for (Agendamento c : conflitos) {
            if (c.getSala().equals(sala) && c.getUnidadeId() == unidadeId) {
                throw new RegraNegocioException("A sala " + sala + " está ocupada " + intervalo(c) + ".");
            }
        }
        throw new RegraNegocioException(paciente.nome() + " já tem consulta " + intervalo(conflitos.get(0)) + ".");
    }

    private static String intervalo(Agendamento c) {
        return "das " + c.getInicio().format(HORA) + " às " + c.getFim().format(HORA);
    }

    /** "cons 03" e "CONS-03" são a mesma sala: sem padronizar, o conflito passaria despercebido. */
    static String normalizarSala(String sala) {
        String padrao = sala.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "-");
        if (!SALA.matcher(padrao).matches()) {
            throw new DadosInvalidosException("sala", "Use letras, números e hífen, ex.: CONS-03.");
        }
        return padrao;
    }

    private String novoCodigo() {
        String codigo;
        do {
            StringBuilder s = new StringBuilder(8);
            for (int i = 0; i < 8; i++) {
                s.append(LETRAS_DO_CODIGO.charAt(ALEATORIO.nextInt(LETRAS_DO_CODIGO.length())));
            }
            codigo = s.toString();
        } while (repository.existsByCodigoCheckin(codigo));
        return codigo;
    }

    /** O código de check-in não vai no evento: só quem tem o comprovante deve conhecê-lo. */
    private void registrarEvento(String tipo, Agendamento c, Profissional quem) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("unidadeId", c.getUnidadeId());
        dados.put("consultaId", c.getId());
        dados.put("status", c.getStatus().name());
        dados.put("medicoId", c.getMedicoId());
        dados.put("medicoNome", c.getMedicoNome());
        dados.put("inicio", c.getInicio().toString());
        dados.put("sala", c.getSala());
        eventos.registrar(tipo, c.getPacienteId(), c.getPacienteNome(), quem, dados);
    }

    /** Consulta de outra unidade responde como se não existisse. */
    private Agendamento buscar(Integer id, int unidadeId) {
        Agendamento consulta = buscar(id);
        if (consulta.getUnidadeId() != unidadeId) {
            throw new RecursoNaoEncontradoException("Consulta " + id + " não encontrada");
        }
        return consulta;
    }

    private Agendamento buscar(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta " + id + " não encontrada"));
    }

    private static void exigirVersaoAtual(Agendamento consulta, Long versaoEnviada) {
        if (versaoEnviada == null || !versaoEnviada.equals(consulta.getVersao())) {
            throw new ConflitoEdicaoException(ConflitoEdicaoException.MENSAGEM_CONSULTA);
        }
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }
}
