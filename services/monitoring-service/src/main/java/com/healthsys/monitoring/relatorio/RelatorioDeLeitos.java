package com.healthsys.monitoring.relatorio;

import com.healthsys.monitoring.leito.Internacao;
import com.healthsys.monitoring.leito.InternacaoRepository;
import com.healthsys.monitoring.leito.LeitoRepository;
import com.healthsys.monitoring.leito.Setor;
import com.healthsys.monitoring.sinais.Alerta;
import com.healthsys.monitoring.sinais.AlertaRepository;
import com.healthsys.monitoring.sinais.GravidadeAlerta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Monta o relatório a partir do histórico de internações.
 * Ocupação = minutos de leito ocupado / (número atual de leitos x minutos do período). O que ainda não
 * aconteceu não conta: um período que termina hoje vai só até agora.
 */
@Service
public class RelatorioDeLeitos {

    private final LeitoRepository leitos;
    private final InternacaoRepository internacoes;
    private final AlertaRepository alertas;
    private final Clock relogio;

    @Autowired
    public RelatorioDeLeitos(LeitoRepository leitos, InternacaoRepository internacoes, AlertaRepository alertas) {
        this(leitos, internacoes, alertas, Clock.systemDefaultZone());
    }

    RelatorioDeLeitos(LeitoRepository leitos, InternacaoRepository internacoes, AlertaRepository alertas,
                      Clock relogio) {
        this.leitos = leitos;
        this.internacoes = internacoes;
        this.alertas = alertas;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public RelatorioLeitosResponse gerar(LocalDate inicio, LocalDate fim, int unidadeId) {
        Periodo periodo = Periodo.entre(inicio, fim);
        LocalDateTime agora = LocalDateTime.now(relogio);
        LocalDateTime ate = periodo.ate().isBefore(agora) ? periodo.ate() : agora;
        List<Internacao> doPeriodo = internacoes.noPeriodo(unidadeId, periodo.de(), periodo.ate());

        long totalLeitos = 0;
        List<RelatorioLeitosResponse.PorSetor> porSetor = new ArrayList<>();
        for (Setor setor : Setor.values()) {
            long quantidade = leitos.countByUnidadeIdAndSetor(unidadeId, setor);
            totalLeitos += quantidade;
            List<Internacao> doSetor = doPeriodo.stream().filter(i -> i.getSetor() == setor).toList();
            porSetor.add(new RelatorioLeitosResponse.PorSetor(setor, quantidade,
                    ocupacao(doSetor, quantidade, periodo.de(), ate),
                    (int) doSetor.stream().filter(i -> comecouEm(i, periodo)).count(),
                    permanenciaMedia(doSetor, periodo)));
        }

        List<RelatorioLeitosResponse.PorDia> porDia = new ArrayList<>();
        for (LocalDate dia = inicio; !dia.isAfter(fim) && dia.atStartOfDay().isBefore(agora); dia = dia.plusDays(1)) {
            LocalDateTime fimDoDia = dia.plusDays(1).atStartOfDay();
            porDia.add(new RelatorioLeitosResponse.PorDia(dia, ocupacao(doPeriodo, totalLeitos, dia.atStartOfDay(),
                    fimDoDia.isBefore(agora) ? fimDoDia : agora)));
        }

        List<Alerta> gerados = alertas.findByUnidadeIdAndCriadoEmGreaterThanEqualAndCriadoEmLessThan(
                unidadeId, periodo.de(), periodo.ate());

        return new RelatorioLeitosResponse(
                ocupacao(doPeriodo, totalLeitos, periodo.de(), ate),
                (int) doPeriodo.stream().filter(i -> comecouEm(i, periodo)).count(),
                (int) doPeriodo.stream().filter(i -> terminouEm(i, periodo)).count(),
                permanenciaMedia(doPeriodo, periodo),
                porSetor,
                porDia,
                gerados.stream().filter(a -> a.getGravidade() == GravidadeAlerta.CRITICO).count(),
                gerados.stream().filter(a -> a.getGravidade() == GravidadeAlerta.ATENCAO).count());
    }

    private static boolean comecouEm(Internacao i, Periodo p) {
        return !i.getInicio().isBefore(p.de()) && i.getInicio().isBefore(p.ate());
    }

    private static boolean terminouEm(Internacao i, Periodo p) {
        return i.getFim() != null && !i.getFim().isBefore(p.de()) && i.getFim().isBefore(p.ate());
    }

    /** Percentual de 0 a 100, com uma casa. */
    private static double ocupacao(List<Internacao> internacoes, long leitos, LocalDateTime de, LocalDateTime ate) {
        if (leitos == 0 || !ate.isAfter(de)) {
            return 0;
        }
        long ocupados = 0;
        for (Internacao i : internacoes) {
            LocalDateTime comeco = i.getInicio().isAfter(de) ? i.getInicio() : de;
            LocalDateTime termino = i.getFim() != null && i.getFim().isBefore(ate) ? i.getFim() : ate;
            if (termino.isAfter(comeco)) {
                ocupados += Duration.between(comeco, termino).toSeconds();
            }
        }
        double percentual = ocupados * 100.0 / (leitos * Duration.between(de, ate).toSeconds());
        // Leitos removidos depois de usados podem passar de 100%.
        return Math.min(100, Math.round(percentual * 10) / 10.0);
    }

    private static Double permanenciaMedia(List<Internacao> internacoes, Periodo periodo) {
        var media = internacoes.stream()
                .filter(i -> terminouEm(i, periodo))
                .mapToLong(i -> Duration.between(i.getInicio(), i.getFim()).toMinutes())
                .average();
        return media.isPresent() ? Math.round(media.getAsDouble() / 6.0) / 10.0 : null;
    }
}
