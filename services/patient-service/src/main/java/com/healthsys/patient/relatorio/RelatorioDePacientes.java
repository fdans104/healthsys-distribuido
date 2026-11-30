package com.healthsys.patient.relatorio;

import com.healthsys.patient.paciente.PacienteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Cadastros por mês (12 meses até o fim do período) e por faixa etária, contados pelo próprio banco. */
@Service
public class RelatorioDePacientes {

    private static final List<String> FAIXAS = List.of("0 a 12", "13 a 17", "18 a 39", "40 a 59", "60 ou mais");

    private final PacienteRepository repository;
    private final Clock relogio;

    @Autowired
    public RelatorioDePacientes(PacienteRepository repository) {
        this(repository, Clock.systemDefaultZone());
    }

    RelatorioDePacientes(PacienteRepository repository, Clock relogio) {
        this.repository = repository;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public RelatorioPacientesResponse gerar(LocalDate inicio, LocalDate fim) {
        Periodo periodo = Periodo.entre(inicio, fim);
        YearMonth ultimo = YearMonth.from(fim);
        YearMonth primeiro = ultimo.minusMonths(11);

        Map<String, Long> porMes = repository
                .contarCadastrosPorMes(primeiro.atDay(1).atStartOfDay(), periodo.ate()).stream()
                .collect(Collectors.toMap(l -> (String) l[0], l -> ((Number) l[1]).longValue()));
        List<RelatorioPacientesResponse.PorMes> meses = new ArrayList<>();
        for (YearMonth mes = primeiro; !mes.isAfter(ultimo); mes = mes.plusMonths(1)) {
            meses.add(new RelatorioPacientesResponse.PorMes(mes.toString(), porMes.getOrDefault(mes.toString(), 0L)));
        }

        Map<Integer, Long> porFaixa = repository.contarPorFaixaEtaria(LocalDate.now(relogio)).stream()
                .collect(Collectors.toMap(l -> ((Number) l[0]).intValue(), l -> ((Number) l[1]).longValue()));
        List<RelatorioPacientesResponse.PorFaixa> faixas = new ArrayList<>();
        for (int i = 0; i < FAIXAS.size(); i++) {
            faixas.add(new RelatorioPacientesResponse.PorFaixa(FAIXAS.get(i), porFaixa.getOrDefault(i, 0L)));
        }

        return new RelatorioPacientesResponse(repository.count(),
                repository.countByCriadoEmGreaterThanEqualAndCriadoEmLessThan(periodo.de(), periodo.ate()),
                meses, faixas);
    }
}
