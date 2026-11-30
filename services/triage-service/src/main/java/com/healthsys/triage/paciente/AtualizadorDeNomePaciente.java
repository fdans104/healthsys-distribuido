package com.healthsys.triage.paciente;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthsys.triage.agenda.AgendamentoRepository;
import com.healthsys.triage.triagem.TriagemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consistência eventual entre microsserviços: este serviço guarda uma cópia do nome do paciente nas triagens e consultas
 * (não lê o banco de pacientes, RNF09). Quando a recepção corrige o nome, o patient-service publica
 * PACIENTE_ATUALIZADO em "paciente.eventos" e a cópia daqui é atualizada.
 * - Repetir o mesmo evento não muda nada (idempotente). Eventos do mesmo paciente chegam em ordem,
 *   porque a chave da mensagem é o id do paciente.
 * - Mensagem inválida é tentada de novo e depois vai para "paciente.eventos.DLT" (ver KafkaConfig).
 */
@Component
public class AtualizadorDeNomePaciente {

    public static final String TOPICO = "paciente.eventos";

    private static final Logger log = LoggerFactory.getLogger(AtualizadorDeNomePaciente.class);

    private final TriagemRepository triagens;
    private final AgendamentoRepository agendamentos;
    private final ObjectMapper mapper;

    public AtualizadorDeNomePaciente(TriagemRepository triagens, AgendamentoRepository agendamentos,
                                     ObjectMapper mapper) {
        this.triagens = triagens;
        this.agendamentos = agendamentos;
        this.mapper = mapper;
    }

    @KafkaListener(topics = TOPICO, groupId = "${spring.kafka.consumer.group-id:triage-service}")
    public void receber(String mensagem) {
        JsonNode evento = ler(mensagem);
        if (!"PACIENTE_ATUALIZADO".equals(evento.path("tipo").asText())) {
            return; // cadastro novo ou exclusão: não há cópia de nome para corrigir
        }
        JsonNode id = evento.path("pacienteId");
        JsonNode nome = evento.path("pacienteNome");
        if (!id.isInt() || !nome.isTextual() || nome.asText().isBlank()) {
            throw new IllegalArgumentException("PACIENTE_ATUALIZADO sem pacienteId ou pacienteNome");
        }
        int alterados = triagens.atualizarNomeDoPaciente(id.intValue(), nome.asText())
                + agendamentos.atualizarNomeDoPaciente(id.intValue(), nome.asText());
        if (alterados > 0) {
            log.info("Nome do paciente {} atualizado em {} registro(s)", id.intValue(), alterados);
        }
    }

    private JsonNode ler(String mensagem) {
        try {
            JsonNode evento = mapper.readTree(mensagem);
            if (evento == null || !evento.isObject()) {
                throw new IllegalArgumentException("Evento vazio ou fora do formato combinado");
            }
            return evento;
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Evento com JSON inválido", e);
        }
    }
}
