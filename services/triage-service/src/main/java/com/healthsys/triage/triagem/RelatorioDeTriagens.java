package com.healthsys.triage.triagem;

import com.healthsys.triage.relatorio.Periodo;
import com.healthsys.triage.triagem.dto.RelatorioTriagemResponse;
import com.healthsys.triage.triagem.dto.RelatorioTriagemResponse.PorDia;
import com.healthsys.triage.triagem.dto.RelatorioTriagemResponse.PorProfissional;
import com.healthsys.triage.triagem.dto.RelatorioTriagemResponse.PorRisco;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Volume por risco, tempo médio de espera e volume por dia, da unidade, no período. */
@Service
public class RelatorioDeTriagens {

    static final String SEM_CLASSIFICACAO = "SEM_CLASSIFICACAO";

    private final TriagemRepository repository;

    public RelatorioDeTriagens(TriagemRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public RelatorioTriagemResponse gerar(LocalDate inicio, LocalDate fim, int unidadeId) {
        Periodo periodo = Periodo.entre(inicio, fim);
        List<Triagem> abertas = repository.findByUnidadeIdAndAbertaEmGreaterThanEqualAndAbertaEmLessThan(
                unidadeId, periodo.de(), periodo.ate());

        List<PorRisco> porRisco = new ArrayList<>();
        for (ClassificacaoRisco risco : List.of(ClassificacaoRisco.CRITICO, ClassificacaoRisco.ALTO,
                ClassificacaoRisco.MEDIO, ClassificacaoRisco.BAIXO)) {
            porRisco.add(doRisco(risco.name(), abertas));
        }
        porRisco.add(doRisco(SEM_CLASSIFICACAO, abertas));

        Map<LocalDate, List<Triagem>> dias = abertas.stream()
                .collect(Collectors.groupingBy(t -> t.getAbertaEm().toLocalDate()));
        // Todos os dias do período aparecem, mesmo sem movimento (o gráfico não "pula" datas).
        List<PorDia> porDia = inicio.datesUntil(fim.plusDays(1))
                .map(dia -> doDia(dia, dias.getOrDefault(dia, List.of())))
                .toList();

        List<PorProfissional> porProfissional = repository
                .findByUnidadeIdAndAvaliadaEmGreaterThanEqualAndAvaliadaEmLessThan(unidadeId, periodo.de(), periodo.ate())
                .stream()
                // Avaliações antigas não guardavam o id: agrupa pelo nome.
                .collect(Collectors.groupingBy(t -> Objects.toString(t.getAvaliadaPorNome(), "Não informado")))
                .entrySet().stream()
                .map(e -> new PorProfissional(
                        e.getValue().stream().map(Triagem::getAvaliadaPorId).filter(Objects::nonNull).findFirst().orElse(null),
                        e.getKey(), e.getValue().size()))
                .sorted(Comparator.comparingInt(PorProfissional::avaliadas).reversed()
                        .thenComparing(PorProfissional::nome))
                .toList();

        return new RelatorioTriagemResponse(abertas.size(), esperaMedia(abertas), porRisco, porDia, porProfissional);
    }

    private static String riscoDe(Triagem t) {
        return t.getClassificacaoRisco() == null ? SEM_CLASSIFICACAO : t.getClassificacaoRisco().name();
    }

    private static PorRisco doRisco(String risco, List<Triagem> triagens) {
        List<Triagem> doRisco = triagens.stream().filter(t -> riscoDe(t).equals(risco)).toList();
        return new PorRisco(risco, doRisco.size(), esperaMedia(doRisco));
    }

    private static PorDia doDia(LocalDate dia, List<Triagem> triagens) {
        Map<String, Long> riscos = triagens.stream()
                .collect(Collectors.groupingBy(RelatorioDeTriagens::riscoDe, Collectors.counting()));
        return new PorDia(dia, triagens.size(),
                riscos.getOrDefault("CRITICO", 0L).intValue(),
                riscos.getOrDefault("ALTO", 0L).intValue(),
                riscos.getOrDefault("MEDIO", 0L).intValue(),
                riscos.getOrDefault("BAIXO", 0L).intValue(),
                riscos.getOrDefault(SEM_CLASSIFICACAO, 0L).intValue(),
                esperaMedia(triagens));
    }

    /** Média em minutos, com uma casa, só de quem já foi chamado; nula se ninguém foi. */
    private static Double esperaMedia(List<Triagem> triagens) {
        var media = triagens.stream()
                .filter(t -> t.getAtendimentoIniciadoEm() != null)
                .mapToLong(t -> Duration.between(t.getAbertaEm(), t.getAtendimentoIniciadoEm()).toSeconds())
                .average();
        return media.isPresent() ? Math.round(media.getAsDouble() / 6.0) / 10.0 : null;
    }
}
