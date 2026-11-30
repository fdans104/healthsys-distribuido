package com.healthsys.triage.agenda;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * A cada minuto, quem estava agendado há mais de 15 minutos e não fez check-in vira FALTOU,
 * o horário é liberado e a recepção é avisada.
 */
@Component
public class MarcadorDeFaltas {

    private static final Logger log = LoggerFactory.getLogger(MarcadorDeFaltas.class);

    private final AgendaService agenda;

    public MarcadorDeFaltas(AgendaService agenda) {
        this.agenda = agenda;
    }

    @Scheduled(fixedDelayString = "${agenda.faltas.intervalo-ms:60000}",
            initialDelayString = "${agenda.faltas.atraso-inicial-ms:20000}")
    public void executar() {
        for (Integer id : agenda.atrasadas()) {
            try {
                if (agenda.marcarFalta(id)) {
                    log.info("Consulta {} marcada como falta", id);
                }
            } catch (OptimisticLockingFailureException e) {
                // A recepção mexeu na consulta no mesmo instante (ou outra réplica marcou primeiro).
                log.info("Consulta {} mudou durante a marcação de falta; será conferida na próxima rodada", id);
            } catch (RuntimeException e) {
                log.warn("Não foi possível marcar a falta da consulta {}: {}", id, e.getMessage());
            }
        }
    }
}
