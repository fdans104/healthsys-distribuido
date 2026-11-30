package com.healthsys.triage.relatorio;

import com.healthsys.triage.exception.DadosInvalidosException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Período de um relatório: [de, ate), a partir das datas inicial e final escolhidas (ambas incluídas). */
public record Periodo(LocalDateTime de, LocalDateTime ate) {

    public static Periodo entre(LocalDate inicio, LocalDate fim) {
        if (fim.isBefore(inicio)) {
            throw new DadosInvalidosException("fim", "A data final precisa ser igual ou posterior à inicial.");
        }
        if (ChronoUnit.DAYS.between(inicio, fim) > 366) {
            throw new DadosInvalidosException("fim", "Consulte no máximo um ano por vez.");
        }
        return new Periodo(inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay());
    }
}
