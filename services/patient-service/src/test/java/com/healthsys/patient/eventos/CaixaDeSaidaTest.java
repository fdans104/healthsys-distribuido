package com.healthsys.patient.eventos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthsys.patient.clinico.Profissional;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Caixa de saída do patient-service: formato do evento e Kafka fora do ar. */
class CaixaDeSaidaTest {

    private final EventoPendenteRepository repository = mock(EventoPendenteRepository.class);
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final PublicadorDeEventos publicador =
            new PublicadorDeEventos(repository, kafka, new SimpleMeterRegistry(), 100);

    @Test
    void eventoDeCadastroVaiParaPacienteEventosNoFormatoCombinado() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        Clock relogio = Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneOffset.UTC);
        RegistroDeEventos registro = new RegistroDeEventos(repository, mapper, relogio);

        registro.registrar("PACIENTE_CRIADO", 1, "Maria Silva", new Profissional(5, "Carla", "RECEPCIONISTA"),
                Map.of("id", 1));

        ArgumentCaptor<EventoPendente> gravado = ArgumentCaptor.forClass(EventoPendente.class);
        verify(repository).save(gravado.capture());
        assertThat(gravado.getValue().getTopico()).isEqualTo("paciente.eventos");
        assertThat(gravado.getValue().getChave()).isEqualTo("1");

        JsonNode json = mapper.readTree(gravado.getValue().getPayload());
        assertThat(json.get("tipo").asText()).isEqualTo("PACIENTE_CRIADO");
        assertThat(json.get("origem").asText()).isEqualTo("patient-service");
        assertThat(json.get("pacienteNome").asText()).isEqualTo("Maria Silva");
        assertThat(json.get("autor").get("nome").asText()).isEqualTo("Carla");
    }

    @Test
    void comOKafkaForaDoArOEventoContinuaGuardado() {
        EventoPendente e = new EventoPendente("a", RegistroDeEventos.TOPICO, "1", "{}", Instant.now());
        when(repository.findTop50ByEnviadoEmIsNullOrderByIdAsc()).thenReturn(List.of(e));
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka fora do ar")));

        publicador.publicarPendentes();

        assertThat(e.getEnviadoEm()).isNull();
        assertThat(e.getTentativas()).isEqualTo(1);
    }
}
