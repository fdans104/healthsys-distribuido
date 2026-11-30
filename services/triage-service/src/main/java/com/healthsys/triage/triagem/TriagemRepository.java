package com.healthsys.triage.triagem;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface TriagemRepository extends JpaRepository<Triagem, Integer> {

    List<Triagem> findByUnidadeId(Integer unidadeId);

    List<Triagem> findByUnidadeIdAndStatus(Integer unidadeId, StatusTriagem status);

    List<Triagem> findByUnidadeIdAndPacienteIdOrderByAbertaEmDesc(Integer unidadeId, Integer pacienteId);

    /** Usado para não abrir duas triagens ao mesmo tempo para o mesmo paciente na mesma unidade. */
    boolean existsByUnidadeIdAndPacienteIdAndStatusIn(Integer unidadeId, Integer pacienteId,
                                                      Collection<StatusTriagem> status);

    /** Relatório: triagens abertas (e avaliadas) na unidade no período [de, ate). */
    List<Triagem> findByUnidadeIdAndAbertaEmGreaterThanEqualAndAbertaEmLessThan(Integer unidadeId, LocalDateTime de,
                                                                                LocalDateTime ate);

    List<Triagem> findByUnidadeIdAndAvaliadaEmGreaterThanEqualAndAvaliadaEmLessThan(Integer unidadeId,
                                                                                    LocalDateTime de, LocalDateTime ate);

    /** Usados nas métricas da fila (Prometheus/Grafana). */
    long countByStatusInAndClassificacaoRisco(Collection<StatusTriagem> status, ClassificacaoRisco risco);

    long countByStatusInAndClassificacaoRiscoIsNull(Collection<StatusTriagem> status);

    /** Corrige a cópia do nome quando o cadastro muda no patient-service (evento PACIENTE_ATUALIZADO). */
    @Modifying
    @Transactional
    @Query(value = "UPDATE triagens SET paciente_nome = :nome WHERE id_paciente = :pacienteId "
            + "AND paciente_nome IS DISTINCT FROM :nome", nativeQuery = true)
    int atualizarNomeDoPaciente(@Param("pacienteId") Integer pacienteId, @Param("nome") String nome);
}
