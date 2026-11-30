package com.healthsys.notification.mensagem;

import com.healthsys.notification.exception.RecursoNaoEncontradoException;
import com.healthsys.notification.exception.RegraNegocioException;
import com.healthsys.notification.mensagem.dto.ConversaResponse;
import com.healthsys.notification.mensagem.dto.MensagemRequest;
import com.healthsys.notification.mensagem.dto.MensagemResponse;
import com.healthsys.notification.notificacao.Profissional;
import com.healthsys.notification.tempo_real.CanalTempoReal;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RF17 - Comunicação entre profissionais.
 * RN42: só médicos e enfermeiros usam (regra no SecurityConfig).
 * RN43: o destinatário precisa ser um profissional de saúde ativo da mesma unidade (conferido no auth-service
 * via gRPC), então informação de paciente só é compartilhada com quem já tem acesso a dado clínico.
 * A mensagem chega na hora pelo canal em tempo real (WebSocket) e fica guardada para consulta.
 */
@Service
public class MensagemService {

    static final int LIMITE_DA_CONVERSA = 200;
    static final int LIMITE_PARA_CAIXA = 500;

    private final MensagemRepository repository;
    private final MongoTemplate mongo;
    private final ConsultaDeProfissionais profissionais;
    private final CanalTempoReal tempoReal;
    private final Counter enviadas;
    private final Clock relogio;

    @Autowired
    public MensagemService(MensagemRepository repository, MongoTemplate mongo, ConsultaDeProfissionais profissionais,
                           CanalTempoReal tempoReal, MeterRegistry metricas) {
        this(repository, mongo, profissionais, tempoReal, metricas, Clock.systemUTC());
    }

    MensagemService(MensagemRepository repository, MongoTemplate mongo, ConsultaDeProfissionais profissionais,
                    CanalTempoReal tempoReal, MeterRegistry metricas, Clock relogio) {
        this.repository = repository;
        this.mongo = mongo;
        this.profissionais = profissionais;
        this.tempoReal = tempoReal;
        this.relogio = relogio;
        this.enviadas = Counter.builder("healthsys.mensagens.enviadas")
                .description("Mensagens trocadas entre profissionais (RF17)")
                .register(metricas);
    }

    public MensagemResponse enviar(MensagemRequest req, Profissional remetente, String token) {
        if (remetente.id() == null) {
            throw new RegraNegocioException("Seu token não identifica o usuário. Faça login novamente.");
        }
        if (req.destinatarioId().equals(remetente.id())) {
            throw new RegraNegocioException("Não é possível enviar mensagem para você mesmo.");
        }
        Destinatario destinatario = profissionais.buscar(req.destinatarioId(), token)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Profissional " + req.destinatarioId() + " não encontrado, inativo ou de outra unidade. "
                                + "Mensagens só podem ser enviadas a médicos e enfermeiros da sua unidade."));

        Mensagem mensagem = new Mensagem(UUID.randomUUID().toString(),
                remetente.id(), remetente.nome(), remetente.perfil(),
                destinatario.id(), destinatario.nome(), destinatario.perfil(), remetente.unidadeId(),
                req.pacienteId(), req.pacienteId() == null ? null : textoOuNulo(req.pacienteNome()),
                req.texto().trim(), Instant.now(relogio));
        MensagemResponse salva = MensagemResponse.de(repository.save(mensagem));
        enviadas.increment();

        // "Deve informar o recebimento de novas mensagens": chega na hora em todas as telas abertas do
        // destinatário (e nas outras abas de quem enviou).
        tempoReal.enviarParaUsuario(destinatario.id(), "mensagem", salva);
        tempoReal.enviarParaUsuario(remetente.id(), "mensagem", salva);
        return salva;
    }

    /** Caixa de entrada: uma linha por pessoa, da conversa mais recente para a mais antiga. */
    public List<ConversaResponse> conversas(Profissional quem) {
        if (quem.id() == null) {
            return List.of();
        }
        Query consulta = Query.query(envolve(quem.id()))
                .with(Sort.by(Sort.Direction.DESC, "enviadaEm"))
                .limit(LIMITE_PARA_CAIXA);
        Map<String, List<Mensagem>> porConversa = new LinkedHashMap<>();
        for (Mensagem m : mongo.find(consulta, Mensagem.class)) {
            porConversa.computeIfAbsent(m.getConversa(), c -> new ArrayList<>()).add(m);
        }
        List<ConversaResponse> resultado = new ArrayList<>();
        porConversa.values().forEach(mensagens -> resultado.add(resumo(mensagens, quem.id())));
        resultado.sort(Comparator.comparing(ConversaResponse::ultimaEm,
                Comparator.nullsLast(Comparator.<Instant>reverseOrder())));
        return resultado;
    }

    /** As mensagens com uma pessoa, da mais antiga para a mais nova (as últimas 200). */
    public List<MensagemResponse> conversaCom(Integer outroId, Profissional quem) {
        if (quem.id() == null) {
            return List.of();
        }
        Query consulta = Query.query(Criteria.where("conversa").is(Mensagem.chaveDaConversa(quem.id(), outroId)))
                .with(Sort.by(Sort.Direction.DESC, "enviadaEm"))
                .limit(LIMITE_DA_CONVERSA);
        List<MensagemResponse> recentes = new ArrayList<>(
                mongo.find(consulta, Mensagem.class).stream().map(MensagemResponse::de).toList());
        recentes.sort(Comparator.comparing(MensagemResponse::enviadaEm,
                Comparator.nullsFirst(Comparator.<Instant>naturalOrder())));
        return recentes;
    }

    /** Marca como lidas as mensagens que a pessoa recebeu nessa conversa. */
    public long marcarLidas(Integer outroId, Profissional quem) {
        if (quem.id() == null) {
            return 0;
        }
        Query consulta = Query.query(new Criteria().andOperator(
                Criteria.where("conversa").is(Mensagem.chaveDaConversa(quem.id(), outroId)),
                Criteria.where("destinatarioId").is(quem.id()),
                Criteria.where("lidaEm").is(null)));
        return mongo.updateMulti(consulta, new Update().set("lidaEm", Instant.now(relogio)), Mensagem.class)
                .getModifiedCount();
    }

    public long naoLidas(Profissional quem) {
        if (quem.id() == null) {
            return 0;
        }
        return mongo.count(Query.query(new Criteria().andOperator(
                Criteria.where("destinatarioId").is(quem.id()),
                Criteria.where("lidaEm").is(null))), Mensagem.class);
    }

    /** mensagens: da mais nova para a mais antiga, todas da mesma conversa. */
    static ConversaResponse resumo(List<Mensagem> mensagens, Integer eu) {
        Mensagem ultima = mensagens.get(0);
        boolean minha = ultima.enviadaPor(eu);
        long naoLidas = mensagens.stream()
                .filter(m -> !m.enviadaPor(eu) && m.getLidaEm() == null)
                .count();
        return new ConversaResponse(
                minha ? ultima.getDestinatarioId() : ultima.getRemetenteId(),
                minha ? ultima.getDestinatarioNome() : ultima.getRemetenteNome(),
                minha ? ultima.getDestinatarioPerfil() : ultima.getRemetentePerfil(),
                ultima.getTexto(), ultima.getEnviadaEm(), minha, naoLidas);
    }

    private static Criteria envolve(Integer usuarioId) {
        return new Criteria().orOperator(
                Criteria.where("remetenteId").is(usuarioId),
                Criteria.where("destinatarioId").is(usuarioId));
    }

    private static String textoOuNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
