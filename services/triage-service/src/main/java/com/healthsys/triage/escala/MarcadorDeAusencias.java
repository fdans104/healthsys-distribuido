package com.healthsys.triage.escala;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** A cada minuto, plantão previsto há mais de 15 minutos sem entrada vira AUSENTE e a equipe é avisada. */
@Component
public class MarcadorDeAusencias {

    private static final Logger log = LoggerFactory.getLogger(MarcadorDeAusencias.class);

    private final EscalaService escala;

    public MarcadorDeAusencias(EscalaService escala) {
        this.escala = escala;
    }

    @Scheduled(fixedDelayString = "${agenda.faltas.intervalo-ms:60000}",
            initialDelayString = "${agenda.faltas.atraso-inicial-ms:20000}")
    public void executar() {
        for (Integer id : escala.atrasados()) {
            try {
                if (escala.marcarAusencia(id)) {
                    log.info("Plantão {} marcado como ausência", id);
                }
            } catch (OptimisticLockingFailureException e) {
                // Outra réplica marcou primeiro, ou a entrada foi registrada no mesmo instante.
                log.info("Plantão {} mudou durante a marcação de ausência", id);
            } catch (RuntimeException e) {
                log.warn("Não foi possível marcar a ausência do plantão {}: {}", id, e.getMessage());
            }
        }
    }
}
