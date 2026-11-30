package com.healthsys.monitoring.eventos;

import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Cria o tópico deste serviço no Kafka (3 partições), liga as tarefas agendadas (o publicador) e define
 * o que fazer quando um evento consumido falha: 5 novas tentativas, de 2 em 2 segundos, e depois o tópico
 * "<nome>.DLT" (dead letter topic), em vez de travar a fila ou perder a mensagem.
 */
@Configuration
@EnableScheduling
public class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    @Bean
    public DefaultErrorHandler tratamentoDeErros(KafkaTemplate<String, String> kafka) {
        DeadLetterPublishingRecoverer paraDlt = new DeadLetterPublishingRecoverer(kafka);
        DefaultErrorHandler tratamento = new DefaultErrorHandler(paraDlt, new FixedBackOff(2000L, 5L));
        tratamento.setRetryListeners((registro, erro, tentativa) ->
                log.warn("Falha ao processar evento do tópico {} (tentativa {}): {}",
                        registro.topic(), tentativa, erro.getMessage()));
        return tratamento;
    }

    @Bean
    public NewTopic topicoDeEventos() {
        return TopicBuilder.name(RegistroDeEventos.TOPICO).partitions(3).replicas(1).build();
    }
}
